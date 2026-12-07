package fm.corus.android.ui.screens.live

import android.app.Application
import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.auth.FirebaseUser
import fm.corus.android.data.model.MusicService
import fm.corus.android.data.repository.AuthRepository
import fm.corus.android.data.repository.SubscriptionRepository
import fm.corus.android.domain.MusicServicePreference
import fm.corus.android.domain.NowPlayingManager
import fm.corus.android.domain.SaveChangedEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiveRecoveredHostPlaybackTest {
    private fun repository() = mock<LiveRepository> {
        on { songSavesChanged } doReturn SongSaveChanges().events
        on { observeRecordingSaveChanges(org.mockito.kotlin.any()) } doReturn kotlinx.coroutines.flow.emptyFlow()
        on { discovery(any()) } doReturn emptyFlow()
    }

    private fun viewModel(repository: LiveRepository, auth: AuthRepository, player: NowPlayingManager = mock()): LiveViewModel {
        val music = mock<MusicServicePreference> { on { current } doReturn MutableStateFlow(MusicService.SPOTIFY) }
        val subscriptions = mock<SubscriptionRepository> { on { hasFullAccessFlow } doReturn MutableStateFlow(false) }
        return LiveViewModel(ApplicationProvider.getApplicationContext(), repository, auth, mock(), mock(), player,
            music, mock(), mock(), subscriptions, SaveChangedEvent(), spotifySaveAutoAdd = mock(), appleMusicSaveAutoAdd = mock())
    }

    @Test
    fun startupLookupRetriesAndShowsTheHostedRoomWithoutMountingIt() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = repository()
        val user = mock<FirebaseUser> { on { uid } doReturn "host" }
        val auth = mock<AuthRepository> {
            on { currentUser } doReturn MutableStateFlow<FirebaseUser?>(user)
            on { currentUserId } doReturn "host"
        }
        val room = LiveRoom("room", mapOf("hostId" to user.uid, "status" to "waiting"))
        whenever(repository.hostedRoom("host")).thenThrow(IllegalStateException("Offline")).thenReturn(room, null)
        val vm = viewModel(repository, auth)
        try {
            val lookup = async { vm.refreshRoomPreview("host") }
            runCurrent()
            assertNull(vm.state.value.miniPlayerRoom)
            advanceTimeBy(10_001)
            assertEquals(room, vm.state.value.miniPlayerRoom)
            assertNull(vm.state.value.room)
            advanceTimeBy(10_001)
            assertNull(vm.state.value.miniPlayerRoom)
            lookup.await()
        } finally {
            vm.viewModelScope.cancel()
            LiveViewModel::class.java.getDeclaredMethod("onCleared").apply { isAccessible = true }.invoke(vm)
            Dispatchers.resetMain()
        }
    }

    @Test
    fun startupRestoresTheGuestDJMiniPlayerUntilMembershipEnds() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("corus_live_last_joined_room", Context.MODE_PRIVATE)
        prefs.edit().putString("guest", "room").commit()
        val repository = repository()
        val user = mock<FirebaseUser> { on { uid } doReturn "guest" }
        val auth = mock<AuthRepository> {
            on { currentUser } doReturn MutableStateFlow<FirebaseUser?>(user)
            on { currentUserId } doReturn "guest"
        }
        val room = LiveRoom("room", mapOf("hostId" to "host", "status" to "waiting",
            "djs" to listOf(mapOf("uid" to "guest"))))
        whenever(repository.hostedRoom("guest")).thenReturn(null)
        whenever(repository.recoverableGuestDJRoom("room", "guest")).thenReturn(room, null)
        val vm = viewModel(repository, auth)
        try {
            runCurrent()
            val lookup = async { vm.refreshRoomPreview("guest") }
            runCurrent()
            assertEquals(room, vm.state.value.miniPlayerRoom)
            assertNull(vm.state.value.room)
            assertTrue(prefs.contains("guest"))

            advanceTimeBy(10_001)
            assertNull(vm.state.value.miniPlayerRoom)
            assertFalse(prefs.contains("guest"))
            lookup.await()
        } finally {
            prefs.edit().clear().commit()
            vm.viewModelScope.cancel()
            LiveViewModel::class.java.getDeclaredMethod("onCleared").apply { isAccessible = true }.invoke(vm)
            Dispatchers.resetMain()
        }
    }

    @Test
    fun recoveredHostMustConfirmBeforePlayback() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = repository()
        val player = mock<NowPlayingManager>()
        val user = mock<FirebaseUser> { on { uid } doReturn "host" }
        val users = MutableStateFlow<FirebaseUser?>(null)
        val auth = mock<AuthRepository> {
            on { currentUser } doReturn users
            on { currentUserId } doReturn "host"
        }
        val vm = viewModel(repository, auth, player)
        try {
            runCurrent()
            val room = LiveRoom("room", mapOf("hostId" to user.uid, "status" to "waiting"))
            // Seed the state delivered by the startup lookup, without opening the room.
            val field = LiveViewModel::class.java.getDeclaredField("_state").apply { isAccessible = true }
            @Suppress("UNCHECKED_CAST")
            val state = field.get(vm) as MutableStateFlow<LiveUiState>
            users.value = user
            runCurrent()
            state.value = state.value.copy(recoverableHostRoom = room)
            assertEquals(room, vm.state.value.miniPlayerRoom)
            whenever(repository.call("end", room.id, emptyMap())).thenReturn(emptyMap())
            val callback = argumentCaptor<suspend () -> Boolean>()
            verify(player).livePlaybackExit = callback.capture()

            val cancelled = async { callback.firstValue() }
            runCurrent()
            assertFalse("Playback must wait for confirmation", cancelled.isCompleted)
            vm.confirmPlaybackExit(false)
            assertFalse(cancelled.await())
            assertEquals(room, vm.state.value.miniPlayerRoom)

            val confirmed = async { callback.firstValue() }
            runCurrent()
            vm.confirmPlaybackExit(true)
            assertTrue(confirmed.await())
            verify(repository).call("end", room.id, emptyMap())
            assertNull(vm.state.value.miniPlayerRoom)
        } finally {
            vm.viewModelScope.cancel()
            LiveViewModel::class.java.getDeclaredMethod("onCleared").apply { isAccessible = true }.invoke(vm)
            Dispatchers.resetMain()
        }
    }
}

package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.functions.FirebaseFunctionsException
import fm.corus.android.data.repository.AuthRepository
import fm.corus.android.domain.SaveChangedEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiveSongRequestTest {
    private class Fixture {
        val pending = CompletableDeferred<LiveFields>()
        val lookup = CompletableDeferred<Boolean>()
        val repository = mock<LiveRepository> {
            on { songSavesChanged } doReturn SongSaveChanges().events
            on { observeRecordingSaveChanges(org.mockito.kotlin.any()) } doReturn kotlinx.coroutines.flow.emptyFlow()
            onBlocking { queueTrackUnavailableOnSpotify(any()) } doSuspendableAnswer { lookup.await() }
            on { discovery(any()) } doReturn emptyFlow()
            on { invites(any()) } doReturn emptyFlow()
            onBlocking { call(any(), any(), any()) } doSuspendableAnswer { pending.await() }
        }
        val auth = mock<AuthRepository> {
            on { currentUser } doReturn MutableStateFlow(null)
            on { currentUserId } doReturn "outgoing"
        }
        val music = mock<fm.corus.android.domain.MusicServicePreference> {
            on { current } doReturn MutableStateFlow(fm.corus.android.data.model.MusicService.SPOTIFY)
        }
        val subscriptions = mock<fm.corus.android.data.repository.SubscriptionRepository> {
            on { hasFullAccessFlow } doReturn MutableStateFlow(false)
        }
        val vm = LiveViewModel(ApplicationProvider.getApplicationContext(), repository, auth, mock(),
            mock(), mock(), music, mock(), mock(), subscriptions, SaveChangedEvent(),
            spotifySaveAutoAdd = mock(), appleMusicSaveAutoAdd = mock())
        @Suppress("UNCHECKED_CAST")
        val state = LiveViewModel::class.java.getDeclaredField("_state").apply { isAccessible = true }
            .get(vm) as MutableStateFlow<LiveUiState>
        val original = LiveRoom("room", mapOf("hostId" to "outgoing", "status" to "waiting"))
        fun seed(room: LiveRoom) {
            state.value = state.value.copy(uid = "outgoing", room = room)
        }
        fun deny() = pending.completeExceptionally(mock<FirebaseFunctionsException> {
            on { code } doReturn FirebaseFunctionsException.Code.PERMISSION_DENIED
        })
        fun close() {
            vm.viewModelScope.cancel()
            LiveViewModel::class.java.getDeclaredMethod("onCleared").apply { isAccessible = true }.invoke(vm)
            Dispatchers.resetMain()
        }
    }

    private val song = LiveTrack.parse(mapOf("id" to "am:123", "source" to "applemusic", "title" to "Song", "durationMs" to 180_000))!!

    @Test fun sendsBeforeAvailabilityResolvesAndPublishesTheWarningAfterSendSuccess() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val f = Fixture()
        try {
            runCurrent(); f.seed(f.original)
            f.vm.requestSong(song); runCurrent()
            verify(f.repository).call(eq("requestSong"), eq("room"), any())
            assertFalse(mockingDetails(f.repository).invocations.any { it.method.name == "queueTrackUnavailableOnSpotify" })
            assertTrue(f.vm.state.value.requestBusy)
            f.pending.complete(emptyMap()); runCurrent()
            assertFalse(f.vm.state.value.requestBusy)
            assertNull(f.vm.state.value.spotifySongRequestWarning)
            f.lookup.complete(true); runCurrent()
            assertEquals(song, f.vm.state.value.spotifySongRequestWarning)
            assertEquals("room", f.vm.state.value.spotifySongRequestWarningRoomID)
            f.vm.dismissSongRequestSpotifyWarning()
            assertNull(f.vm.state.value.spotifySongRequestWarning)
            verify(f.repository, never()).call(eq("cancelSongRequest"), any(), any())
        } finally { f.close() }
    }

    @Test fun failedSendShowsAnErrorWithoutCheckingAvailability() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val f = Fixture()
        try {
            runCurrent(); f.seed(f.original)
            f.vm.requestSong(song); runCurrent()
            f.deny(); runCurrent()
            assertFalse(f.vm.state.value.requestBusy)
            assertNotNull(f.vm.state.value.error)
            assertNull(f.vm.state.value.spotifySongRequestWarning)
            assertFalse(mockingDetails(f.repository).invocations.any { it.method.name == "queueTrackUnavailableOnSpotify" })
        } finally { f.close() }
    }

    @Test fun delayedWarningDoesNotAppearInAnotherRoom() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val f = Fixture()
        try {
            runCurrent(); f.seed(f.original)
            f.vm.requestSong(song); runCurrent()
            f.pending.complete(emptyMap()); runCurrent()
            f.seed(LiveRoom("other", mapOf("hostId" to "host")))
            f.lookup.complete(true); runCurrent()
            assertNull(f.vm.state.value.spotifySongRequestWarning)
        } finally { f.close() }
    }
}

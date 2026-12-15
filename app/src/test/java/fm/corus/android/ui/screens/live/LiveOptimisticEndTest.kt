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
class LiveOptimisticEndTest {
    private class Fixture {
        val pending = CompletableDeferred<LiveFields>()
        val repository = mock<LiveRepository> {
            on { songSavesChanged } doReturn SongSaveChanges().events
            on { observeRecordingSaveChanges(org.mockito.kotlin.any()) } doReturn kotlinx.coroutines.flow.emptyFlow()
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
        fun seed(room: LiveRoom, participationMs: Long = 0) {
            state.value = state.value.copy(uid = "outgoing", room = room)
            LiveViewModel::class.java.getDeclaredField("roomParticipationStartedAt")
                .apply { isAccessible = true }.set(vm, vm.serverTime() - participationMs)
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

    @Test fun closesBeforeTheEndRequestFinishesAndRecoversFailureWithoutClosingANewerRoom() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val f = Fixture()
        try {
            runCurrent()
            f.seed(f.original)
            val tap = launch { f.vm.endHostRoomForExit("room") }
            runCurrent()
            assertNull("Ending must close locally before the server responds", f.vm.state.value.room)
            assertEquals(f.original, f.vm.state.value.ended)
            val newer = LiveRoom("new-room", mapOf("hostId" to "outgoing", "status" to "waiting"))
            f.seed(newer)
            f.deny()
            runCurrent()
            assertEquals(newer, f.vm.state.value.room)
            assertNull(f.vm.state.value.ended)
            assertNotNull(f.vm.state.value.error)
            tap.join()
        } finally { f.close() }
    }
    @Test fun failedEndRestoresTheHostPreviewAndClearsTheEndedSheet() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val f = Fixture()
        try {
            runCurrent(); f.seed(f.original, participationMs = 8 * 60_000L)
            f.vm.endHostRoomForExit("room")
            val confirmation = checkNotNull(f.vm.pendingRoomEnd("room"))
            runCurrent()
            assertEquals("outgoing", f.vm.state.value.endedReviewUserId)
            assertFalse(confirmation.isCompleted)
            f.deny(); runCurrent()
            assertFalse(confirmation.await())
            assertNull(f.vm.state.value.endedReviewUserId)
            assertEquals(f.original, f.vm.state.value.recoverableHostRoom)
            assertNull(f.vm.state.value.ended)
            assertNotNull(f.vm.state.value.error)
        } finally { f.close() }
    }

    @Test fun successfulEndSurvivesSheetDismissalAndDoesNotChangeANewerRoom() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val f = Fixture()
        try {
            runCurrent(); f.seed(f.original, participationMs = 7 * 60_000L)
            f.vm.endHostRoomForExit("room")
            val confirmation = checkNotNull(f.vm.pendingRoomEnd("room"))
            f.vm.endHostRoomForExit("room")
            runCurrent()
            assertNull(f.vm.state.value.endedReviewUserId)
            verify(f.repository, times(1)).call(eq("end"), eq("room"), any())
            val newer = LiveRoom("new-room", mapOf("hostId" to "outgoing"))
            f.seed(newer)
            f.pending.complete(emptyMap()); runCurrent()
            assertTrue(confirmation.await())
            assertEquals(newer, f.vm.state.value.room)
            assertNull(f.vm.state.value.error)
        } finally { f.close() }
    }

    @Test fun failedEndDoesNotRestoreThePreviousAccountsRoom() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val f = Fixture()
        try {
            runCurrent(); f.seed(f.original)
            f.vm.endHostRoomForExit("room"); runCurrent()
            f.state.value = LiveUiState(uid = "another-user")
            f.deny(); runCurrent()
            assertNull(f.vm.state.value.room)
            assertNull(f.vm.state.value.recoverableHostRoom)
            assertNull(f.vm.state.value.error)
        } finally { f.close() }
    }

    @Test fun alreadyMissingRoomIsSuccessfulAndClearsRecoverableHosting() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val f = Fixture()
        try {
            runCurrent(); f.seed(f.original)
            f.state.value = f.state.value.copy(recoverableHostRoom = f.original)
            f.vm.endHostRoomForExit("room"); runCurrent()
            f.pending.completeExceptionally(mock<FirebaseFunctionsException> {
                on { code } doReturn FirebaseFunctionsException.Code.NOT_FOUND
            })
            runCurrent()
            assertNull(f.vm.state.value.error)
            assertNull(f.vm.state.value.recoverableHostRoom)
            assertEquals(f.original, f.vm.state.value.ended)
        } finally { f.close() }
    }

}

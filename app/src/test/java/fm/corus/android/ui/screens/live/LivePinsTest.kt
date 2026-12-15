package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import fm.corus.android.data.repository.AuthRepository
import fm.corus.android.domain.SaveChangedEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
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
class LivePinsTest {
    @Test fun olderRoomsAndEndedRoomsHaveNoPins() {
        assertTrue(LiveRoom("legacy", emptyMap()).pinnedMessageIds.isEmpty())
        assertTrue(LiveRoom("ended", mapOf("status" to "ended", "pinnedMessageIds" to listOf("a"))).pinnedMessageIds.isEmpty())
    }

    @Test fun preservesFirstPinAndIgnoresInvalidIds() {
        val room = LiveRoom("room", mapOf("pinnedMessageIds" to listOf("third", "second", "", "second", "first")))
        assertEquals(listOf("first", "second", "third"), room.pinnedMessageIds)
    }

    @Test fun hostPinRequiresAcknowledgmentAndReportsLimitWithoutSending() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val pending = CompletableDeferred<LiveFields>()
        val repository = mock<LiveRepository> {
            on { songSavesChanged } doReturn SongSaveChanges().events
            on { observeRecordingSaveChanges(any()) } doReturn emptyFlow()
            on { discovery(any()) } doReturn emptyFlow()
            on { invites(any()) } doReturn emptyFlow()
            onBlocking { call(any(), any(), any()) } doSuspendableAnswer { pending.await() }
        }
        val auth = mock<AuthRepository> { on { currentUser } doReturn MutableStateFlow(null) }
        val music = mock<fm.corus.android.domain.MusicServicePreference> {
            on { current } doReturn MutableStateFlow(fm.corus.android.data.model.MusicService.SPOTIFY)
        }
        val subscriptions = mock<fm.corus.android.data.repository.SubscriptionRepository> {
            on { hasFullAccessFlow } doReturn MutableStateFlow(false)
        }
        val analytics = mock<fm.corus.android.service.AnalyticsService>()
        val vm = LiveViewModel(ApplicationProvider.getApplicationContext(), repository, auth, mock(),
            mock(), mock(), music, mock(), analytics, subscriptions, SaveChangedEvent(),
            spotifySaveAutoAdd = mock(), appleMusicSaveAutoAdd = mock())
        try {
            runCurrent()
            @Suppress("UNCHECKED_CAST")
            val state = LiveViewModel::class.java.getDeclaredField("_state").apply { isAccessible = true }
                .get(vm) as MutableStateFlow<LiveUiState>
            fun seed(uid: String, ids: List<String>) {
                state.value = state.value.copy(uid = uid, room = LiveRoom("room",
                    mapOf("hostId" to "host", "status" to "playing", "pinnedMessageIds" to ids)))
            }
            seed("listener", emptyList())
            vm.changePin("a", true, "chat_menu")
            seed("host", listOf("a", "b", "c"))
            vm.changePin("d", true, "chat_menu")
            runCurrent()
            verify(repository, never()).call(any(), any(), any())
            val params = mapOf("source" to "chat_menu", "role" to "host", "room_id" to "room")
            verify(analytics).logEvent("live_pin_failed", params + ("outcome" to "limit"))
            seed("host", emptyList())
            repeat(2) { vm.changePin("a", true, "chat_menu") }
            runCurrent()
            verify(repository).call("pinMessage", "room", mapOf("messageId" to "a"))
            verify(analytics, never()).logEvent("live_comment_pinned", params)
            pending.complete(emptyMap())
            runCurrent()
            verify(analytics).logEvent("live_comment_pinned", params)
            seed("host", listOf("a"))
            vm.changePin("a", false, "pins_sheet")
            runCurrent()
            verify(analytics).logEvent("live_comment_unpinned", params + ("source" to "pins_sheet"))
        } finally {
            vm.viewModelScope.cancel()
            LiveViewModel::class.java.getDeclaredMethod("onCleared").apply { isAccessible = true }.invoke(vm)
            Dispatchers.resetMain()
        }
    }
}

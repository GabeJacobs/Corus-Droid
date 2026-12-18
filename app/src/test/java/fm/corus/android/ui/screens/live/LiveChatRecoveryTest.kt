package fm.corus.android.ui.screens.live

import android.app.Application
import com.google.firebase.firestore.DocumentSnapshot
import fm.corus.android.data.model.MusicService
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import fm.corus.android.data.repository.AuthRepository
import fm.corus.android.domain.SaveChangedEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiveChatRecoveryTest {
    @Test fun failedChatWatchResubscribesAndKeepsExistingComments() = runTest {
        var attempts = 0
        val firstResponse = CompletableDeferred<Unit>()
        val recoveredResponse = CompletableDeferred<Unit>()
        val emptyResponse = CompletableDeferred<Unit>()
        val original = LiveMessage("original", mapOf("uid" to "author", "text" to "Hello", "createdAt" to 1L))
        val recovered = LiveMessage("recovered", mapOf("uid" to "author", "text" to "Back", "createdAt" to 2L))
        withChat(flow {
            attempts++
            if (attempts == 1) {
                emit(LiveChatSnapshot(emptyList(), fromCache = true))
                firstResponse.await()
                emit(LiveChatSnapshot(listOf(original), fromCache = false))
                error("Read failed")
            }
            emit(LiveChatSnapshot(emptyList(), fromCache = true))
            recoveredResponse.await()
            emit(LiveChatSnapshot(listOf(recovered), fromCache = false))
            emptyResponse.await()
            emit(LiveChatSnapshot(emptyList(), fromCache = false))
            awaitCancellation()
        }) { _, _, state ->
            assertTrue(state.value.messages.isEmpty())
            assertFalse("Empty cache cannot confirm an empty room", state.value.hasLoadedMessages)
            firstResponse.complete(Unit)
            runCurrent()
            assertEquals(listOf("original"), state.value.messages.map { it.id })
            advanceTimeBy(2_001)
            runCurrent()
            assertEquals("Failed listener must subscribe again", 2, attempts)
            assertEquals("Empty retry cache must preserve comments", listOf("original"), state.value.messages.map { it.id })
            assertFalse(state.value.hasLoadedMessages)
            recoveredResponse.complete(Unit)
            runCurrent()
            assertEquals(listOf("recovered"), state.value.messages.map { it.id })
            assertTrue(state.value.hasLoadedMessages)
            assertNull("Passive recovery must not show a room error", state.value.error)
            emptyResponse.complete(Unit)
            runCurrent()
            assertTrue("Server-confirmed empty chat must clear old rows", state.value.messages.isEmpty())
            assertTrue(state.value.hasLoadedMessages)
        }
    }

    @Test fun pagingDuringArrivalsKeepsBothSidesOfTheBoundary() = runTest {
        fun row(n: Int) = LiveMessage("m$n", mapOf("uid" to "a", "createdAt" to n.toLong(), "text" to "Message $n"))
        val cursor = mock<DocumentSnapshot>()
        val initial = LiveChatSnapshot((51..100).map(::row), false, cursor)
        val head = MutableStateFlow(initial)
        val history = MutableStateFlow(LiveChatSnapshot(emptyList(), true))
        withChat(MutableStateFlow(initial)) { vm, repository, state ->
            whenever(repository.chatPage("room", cursor, true)).thenReturn(head)
            whenever(repository.chatPage("room", cursor, false)).thenReturn(history)
            vm.loadOlderChat()
            vm.loadOlderChat()
            runCurrent()
            head.value = LiveChatSnapshot((51..102).map(::row), false)
            runCurrent()
            assertTrue(state.value.loadingChatHistory)
            history.value = LiveChatSnapshot((1..50).map(::row), false)
            runCurrent()
            assertFalse(state.value.loadingChatHistory)
            assertEquals((1..102).map { "m$it" }, state.value.messages.map { it.id })
            vm.loadOlderChat()
            runCurrent()
            verify(repository, times(1)).chatPage("room", cursor, false)
        }
    }

    private suspend fun TestScope.withChat(
        messages: kotlinx.coroutines.flow.Flow<LiveChatSnapshot>,
        check: suspend (LiveViewModel, LiveRepository, MutableStateFlow<LiveUiState>) -> Unit,
    ) {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = mock<LiveRepository> {
            on { songSavesChanged } doReturn SongSaveChanges().events
            on { observeRecordingSaveChanges(org.mockito.kotlin.any()) } doReturn kotlinx.coroutines.flow.emptyFlow()
            on { messages("room") } doReturn messages
            on { observeRoom(any()) } doReturn emptyFlow()
            on { discovery(true) } doReturn emptyFlow()
            on { membership(any(), any()) } doReturn emptyFlow()
            on { ownRequest(any(), any(), any()) } doReturn emptyFlow()
            onBlocking { call(any(), any(), any()) } doReturn emptyMap()
            onBlocking { chatAuthors(any()) } doReturn emptyMap()
        }
        val auth = mock<AuthRepository> { on { currentUser } doReturn MutableStateFlow(null) }
        val subscriptions = mock<fm.corus.android.data.repository.SubscriptionRepository> {
            on { hasFullAccessFlow } doReturn MutableStateFlow(false)
        }
        val vm = LiveViewModel(ApplicationProvider.getApplicationContext(), repository, auth, mock(),
            mock(), mock(), mock { on { current } doReturn MutableStateFlow(MusicService.SPOTIFY) },
            mock(), mock(), subscriptions, SaveChangedEvent(), spotifySaveAutoAdd = mock(), appleMusicSaveAutoAdd = mock())
        try {
            runCurrent()
            @Suppress("UNCHECKED_CAST")
            val state = LiveViewModel::class.java.getDeclaredField("_state").apply { isAccessible = true }
                .get(vm) as MutableStateFlow<LiveUiState>
            state.value = state.value.copy(uid = "listener", room = LiveRoom("room", mapOf(
                "hostId" to "host", "status" to "waiting", "leaseUntil" to Long.MAX_VALUE,
                "deadline" to Long.MAX_VALUE,
            )))
            LiveViewModel::class.java.getDeclaredMethod("observe", String::class.java)
                .apply { isAccessible = true }.invoke(vm, "room")
            runCurrent()
            check(vm, repository, state)
        } finally {
            vm.viewModelScope.cancel()
            LiveViewModel::class.java.getDeclaredMethod("onCleared").apply { isAccessible = true }.invoke(vm)
            Dispatchers.resetMain()
        }
    }
}

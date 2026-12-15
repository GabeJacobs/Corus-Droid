package fm.corus.android.data.repository

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Test

class ConversationMuteQueueTest {
    @Test fun quickUndoStaysVisibleUntilBothWritesFinish() = runBlocking {
        val queue = ConversationMuteQueue(this)
        val gate = CompletableDeferred<Unit>()
        val writes = mutableListOf<String>()
        val key = "me" to "dm"
        queue.submit("me", "dm", true, { throw it }) { gate.await(); writes.add("mute") }
        assertEquals(true, queue.pending.value[key])
        queue.submit("me", "dm", false, { throw it }) { writes.add("undo") }
        queue.submit("me", "group", true, { throw it }) { writes.add("group") }
        yield()
        assertEquals(listOf("group"), writes)
        assertEquals(false, queue.pending.value[key])
        gate.complete(Unit)
        while (queue.pending.value.isNotEmpty()) yield()
        assertEquals(listOf("group", "mute", "undo"), writes)
    }

    @Test fun onlyLatestFailureIsReportedAndPendingStateClears() = runBlocking {
        val queue = ConversationMuteQueue(this)
        val failures = mutableListOf<String?>()
        queue.submit("me", "group", true, { failures.add(it.message) }) { error("first") }
        queue.submit("me", "group", false, { failures.add(it.message) }) { error("last") }
        while (queue.pending.value.isNotEmpty()) yield()
        assertEquals(listOf("last"), failures)
    }
}

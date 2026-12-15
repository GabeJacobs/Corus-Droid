package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiveQueueReorderTest {
    @get:Rule
    val compose = createComposeRule()

    private fun room(current: String, queue: List<String>): LiveRoom {
        fun song(id: String) = mapOf("id" to id, "title" to id, "durationMs" to 180_000)
        return LiveRoom("local", mapOf(
            "hostId" to "host", "status" to "playing",
            "current" to song(current), "queue" to queue.map(::song),
        ))
    }

    private val playback = mutableStateOf(room("intro", listOf("A", "B", "C", "D")))
    private val preview = mutableStateOf<LiveQueueDrag?>(null)
    private val drops = mutableListOf<Pair<String, Int>>()

    private fun startDrag(row: Int) {
        compose.setContent {
            val queue = playback.value.queue
            val keys = liveQueueRowKeys(queue)
            val list = rememberLiveQueueScroll(keys)
            LazyColumn(Modifier.height(300.dp).testTag("queue"), state = list) {
                items(queue.size, key = { keys[it] }) { index ->
                    LiveQueueReorderRow(
                        index, queue.size, 60.dp,
                        move = { drops.add(queue[index].id to it) },
                        modifier = Modifier.animateItem(),
                        dragPreview = preview, scrollState = list,
                    ) { handle ->
                        Row(Modifier.height(60.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(queue[index].id, Modifier.weight(1f))
                            handle()
                        }
                    }
                }
            }
        }
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("queue").performTouchInput {
            val start = Offset(width - 20.dp.toPx(), (30 + row * 60).dp.toPx())
            down(start)
            moveTo(start + Offset(0f, 70.dp.toPx()))
        }
        compose.mainClock.advanceTimeBy(64)
        compose.runOnIdle { assertEquals(LiveQueueDrag(row, row + 1), preview.value) }
    }

    private fun lift() = compose.onNodeWithTag("queue").performTouchInput { up() }

    private fun changeQueue(queue: List<String>, current: String = "A") {
        compose.runOnIdle { playback.value = room(current, queue) }
        compose.mainClock.advanceTimeBy(350)
        compose.onNodeWithText(queue.first()).assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(current, playback.value.current?.id)
            assertEquals(queue.first(), playback.value.nextTrack?.id)
        }
    }

    @Test
    fun playingDraggedSongCancelsWithoutMovingItsSuccessor() {
        startDrag(0)
        changeQueue(listOf("B", "C", "D"))
        compose.runOnIdle { assertNull(preview.value) }
        lift()
        compose.mainClock.advanceTimeBy(300)
        compose.runOnIdle { assertEquals(0, drops.size) }
    }

    @Test
    fun playingSongDuringDropAnimationCancelsMove() {
        startDrag(0)
        lift()
        compose.mainClock.advanceTimeBy(48)
        changeQueue(listOf("B", "C", "D"))
        compose.runOnIdle {
            assertNull(preview.value)
            assertEquals(0, drops.size)
        }
    }

    @Test
    fun advanceWhileDraggingAnotherSongKeepsSameSongAndUpdatesIndices() {
        startDrag(1)
        changeQueue(listOf("B", "C", "D"))
        compose.runOnIdle { assertEquals(LiveQueueDrag(0, 1), preview.value) }
        lift()
        compose.mainClock.advanceTimeBy(300)
        compose.runOnIdle { assertEquals(listOf("B" to 1), drops) }
    }

    @Test
    fun playingFirstCopyDoesNotTransferDragToAnotherCopy() {
        playback.value = room("intro", listOf("A", "B", "A", "C"))
        startDrag(0)
        changeQueue(listOf("B", "A", "C"))
        lift()
        compose.mainClock.advanceTimeBy(300)
        compose.runOnIdle {
            assertNull(preview.value)
            assertEquals(0, drops.size)
        }
    }

    @Test
    fun appendingDuringDragKeepsTheDrop() {
        startDrag(1)
        changeQueue(listOf("A", "B", "C", "D", "E"), current = "intro")
        lift()
        compose.mainClock.advanceTimeBy(300)
        compose.runOnIdle { assertEquals(listOf("B" to 2), drops) }
    }

    @Test
    fun advanceDuringSettleUsesUpdatedDestination() {
        startDrag(1)
        lift()
        compose.mainClock.advanceTimeBy(48)
        changeQueue(listOf("B", "C", "D"))
        compose.runOnIdle { assertEquals(listOf("B" to 1), drops) }
    }

    @Test
    fun draggingAtTopEdgeReachesTheFirstSlotFromFarDownTheQueue() {
        var drop: Pair<Int, Int>? = null
        compose.setContent {
            val list = rememberLazyListState(initialFirstVisibleItemIndex = 13)
            val preview = remember { mutableStateOf<LiveQueueDrag?>(null) }
            LazyColumn(Modifier.height(180.dp).testTag("queue"), state = list) {
                items(20, key = { it }) { index ->
                    LiveQueueReorderRow(
                        index, 20, 60.dp,
                        move = { drop = index to it },
                        dragPreview = preview,
                        scrollState = list,
                    ) { handle ->
                        Row(
                            Modifier.height(60.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Song $index", Modifier.weight(1f))
                            handle()
                        }
                    }
                }
            }
        }

        val queue = compose.onNodeWithTag("queue")
        compose.onNodeWithText("Song 15").assertIsDisplayed()
        compose.mainClock.autoAdvance = false
        queue.performTouchInput {
            val x = width - 20.dp.toPx()
            down(Offset(x, 150.dp.toPx()))
            moveTo(Offset(x, 5.dp.toPx()))
        }
        compose.mainClock.advanceTimeBy(2_500)
        compose.onNodeWithText("Song 0").assertIsDisplayed()
        compose.onNodeWithText("Song 15").assertIsDisplayed()
        queue.performTouchInput { up() }
        compose.mainClock.advanceTimeBy(300)
        compose.runOnIdle { assertEquals(15 to 0, drop) }
    }
}

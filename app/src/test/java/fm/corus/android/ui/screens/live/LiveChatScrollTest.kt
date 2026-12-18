package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiveChatScrollTest {
    @get:Rule val compose = createComposeRule()

    @Test fun scrollbarTracksReversedChatAndHidesWhenEverythingFits() {
        val list = LazyListState()
        val count = mutableStateOf(1)
        compose.setContent {
            LazyColumn(Modifier.height(320.dp), state = list, reverseLayout = true) {
                items(count.value) { index ->
                    Box(Modifier.fillMaxWidth().height(if (index % 2 == 0) 40.dp else 80.dp))
                }
            }
        }
        compose.runOnIdle {
            org.junit.Assert.assertNull(list.chatScrollThumb(320f, 24f))
            count.value = 50
        }
        val bottom = compose.runOnIdle { list.chatScrollThumb(320f, 24f)!! }
        assertEquals(320f, bottom.top + bottom.height, .01f)
        val chat = compose.onNode(hasScrollToIndexAction())
        chat.performScrollToIndex(25)
        val middle = compose.runOnIdle { list.chatScrollThumb(320f, 24f)!! }
        org.junit.Assert.assertTrue(middle.top > 0 && middle.top < bottom.top)
        chat.performScrollToIndex(49)
        compose.runOnIdle {
            assertEquals(0f, list.chatScrollThumb(320f, 24f)!!.top, .01f)
            count.value = 1000
        }
        compose.runOnIdle { assertEquals(24f, list.chatScrollThumb(320f, 24f)!!.height, .01f) }
    }

    @Test fun incomingRowsPreserveReadingPositionAndButtonResumesFollowing() {
        fun row(i: Int) = LiveMessage("row-$i", mapOf(
            "uid" to "other", "displayName" to "listener", "kind" to "roomTitleChanged", "roomTitle" to "Room $i",
        ))
        val rows = mutableStateOf((0..35).map(::row))
        val state = LiveUiState(uid = "me", room = LiveRoom("room", emptyMap()))
        val vm = mock<LiveViewModel> {
            on { blockedAuthors } doReturn MutableStateFlow(emptySet())
            on { blockedAuthorsReady } doReturn MutableStateFlow(true)
        }
        compose.setContent { RoomChat(rows.value, state, vm, 0, {}, { _, _ -> }, Modifier.height(320.dp)) }
        val list = compose.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(15)
        val before = compose.onNodeWithText("Room 20", substring = true).fetchSemanticsNode().boundsInRoot.top
        compose.runOnIdle { rows.value = (-50..-1).map(::row) + rows.value }
        compose.onNodeWithText("New messages").assertDoesNotExist()
        assertEquals(before, compose.onNodeWithText("Room 20", substring = true).fetchSemanticsNode().boundsInRoot.top, .01f)
        compose.runOnIdle { rows.value = rows.value + row(36) }
        val after = compose.onNodeWithText("Room 20", substring = true).fetchSemanticsNode().boundsInRoot.top
        assertEquals("The same message must stay at the same screen position", before, after, .01f)
        compose.onNodeWithText("New messages").assertIsDisplayed().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("New messages").assertDoesNotExist()
        assertEquals(0f, list.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange].value(), .01f)
    }

    @Test fun swipingToOldestRowRequestsHistoryAndKeepsThatRowFixed() {
        fun row(i: Int) = LiveMessage("row-$i", mapOf(
            "uid" to "other", "displayName" to "listener", "kind" to "roomTitleChanged", "roomTitle" to "Entry #$i.",
        ))
        val rows = mutableStateOf((0..49).map(::row))
        val loading = mutableStateOf(false)
        val state = LiveUiState(uid = "me", room = LiveRoom("room", emptyMap()))
        val vm = mock<LiveViewModel> {
            on { blockedAuthors } doReturn MutableStateFlow(emptySet())
            on { blockedAuthorsReady } doReturn MutableStateFlow(true)
        }
        compose.setContent { RoomChat(rows.value, state.copy(hasOlderChat = rows.value.size == 50, loadingChatHistory = loading.value), vm, 0, {}, { _, _ -> }, Modifier.height(320.dp)) }
        val list = compose.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(34)
        list.performTouchInput { swipeDown() }
        compose.waitForIdle()
        org.mockito.kotlin.verify(vm, org.mockito.kotlin.atLeastOnce()).loadOlderChat()
        val anchor = compose.onNodeWithText("Entry #0.", substring = true)
        val before = anchor.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
        val spinner = compose.onNode(SemanticsMatcher.expectValue(
            androidx.compose.ui.semantics.SemanticsProperties.ProgressBarRangeInfo,
            androidx.compose.ui.semantics.ProgressBarRangeInfo.Indeterminate,
        ))
        compose.runOnIdle { loading.value = true }
        val indicator = spinner.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val viewport = list.fetchSemanticsNode().boundsInRoot
        assertEquals(viewport.center.x, indicator.center.x, 1f)
        org.junit.Assert.assertTrue(indicator.bottom <= before)
        org.junit.Assert.assertTrue(indicator.center.y < viewport.top + viewport.height / 6)
        assertEquals(before, anchor.fetchSemanticsNode().boundsInRoot.top, .01f)
        compose.runOnIdle {
            loading.value = false
            rows.value = (-50..-1).map(::row) + rows.value + row(50)
        }
        spinner.assertDoesNotExist()
        assertEquals(before, anchor.fetchSemanticsNode().boundsInRoot.top, .01f)
        compose.onNodeWithText("New messages").assertIsDisplayed()
    }

    @Test fun returningToBottomWithArrivalsAfterHistoryResumesWithoutButton() {
        fun row(i: Int) = LiveMessage("row-$i", mapOf(
            "uid" to "other", "kind" to "roomTitleChanged", "roomTitle" to "Entry #$i.",
        ))
        val rows = mutableStateOf((50..99).map(::row))
        val state = mutableStateOf(LiveUiState(uid = "me", room = LiveRoom("room", emptyMap())))
        val vm = mock<LiveViewModel> {
            on { blockedAuthors } doReturn MutableStateFlow(emptySet())
            on { blockedAuthorsReady } doReturn MutableStateFlow(true)
        }
        compose.setContent { RoomChat(rows.value, state.value, vm, 0, {}, { _, _ -> }, Modifier.height(320.dp)) }
        val chat = compose.onNode(hasScrollToIndexAction())
        chat.performScrollToIndex(49)
        compose.runOnIdle {
            rows.value = (0..49).map(::row) + rows.value
            state.value = state.value.copy(hasNewerChat = true)
        }
        compose.onNodeWithText("New messages").assertIsDisplayed()
        org.mockito.kotlin.clearInvocations(vm)
        chat.performScrollToIndex(0)
        compose.waitForIdle()
        org.mockito.kotlin.verify(vm).followChat(true)
        compose.onNodeWithText("New messages").assertDoesNotExist()
        compose.runOnIdle {
            state.value = state.value.copy(hasNewerChat = false)
            rows.value = rows.value.drop(2) + row(100) + row(101)
        }
        compose.onNodeWithText("Entry #101.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("New messages").assertDoesNotExist()
    }

    @Test fun sendingWhileReadingReturnsToLatestAndManualReturnResumesFollowing() {
        fun row(i: Int) = LiveMessage("row-$i", mapOf(
            "uid" to "other", "displayName" to "listener", "kind" to "roomTitleChanged", "roomTitle" to "Room $i",
        ))
        val rows = mutableStateOf((0..35).map(::row))
        val state = mutableStateOf(LiveUiState(uid = "me", room = LiveRoom("room", emptyMap())))
        val vm = mock<LiveViewModel> {
            on { blockedAuthors } doReturn MutableStateFlow(emptySet())
            on { blockedAuthorsReady } doReturn MutableStateFlow(true)
        }
        compose.setContent { RoomChat(rows.value, state.value, vm, 0, {}, { _, _ -> }, Modifier.height(320.dp)) }
        val list = compose.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(15)
        compose.runOnIdle { rows.value = rows.value + row(36) }
        compose.onNodeWithText("New messages").assertIsDisplayed()
        val outgoing = row(37)
        compose.runOnIdle {
            state.value = state.value.copy(chatOutbox = state.value.chatOutbox.insert(outgoing))
            rows.value = rows.value + outgoing
        }
        compose.onNodeWithText("New messages").assertDoesNotExist()
        assertEquals(0f, list.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange].value(), .01f)
        list.performScrollToIndex(15)
        compose.runOnIdle { rows.value = rows.value + row(38) }
        compose.onNodeWithText("New messages").assertIsDisplayed()
        list.performScrollToIndex(0)
        compose.onNodeWithText("New messages").assertDoesNotExist()
        compose.runOnIdle { rows.value = rows.value + row(39) }
        assertEquals(0f, list.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange].value(), .01f)
    }

    @Test fun equalSizeWindowSwapsPreserveTheSameRowInBothDirections() {
        fun row(i: Int) = LiveMessage("row-$i", mapOf(
            "uid" to "other", "displayName" to "listener", "kind" to "roomTitleChanged",
            "roomTitle" to "Room $i: " + "a few words ".repeat(i % 3 + 1),
        ))
        val rows = mutableStateOf((50 until 1050).map(::row))
        val state = LiveUiState(uid = "me", room = LiveRoom("room", emptyMap()), hasNewerChat = true)
        val vm = mock<LiveViewModel> {
            on { blockedAuthors } doReturn MutableStateFlow(emptySet())
            on { blockedAuthorsReady } doReturn MutableStateFlow(true)
        }
        compose.setContent { RoomChat(rows.value, state, vm, 0, {}, { _, _ -> }, Modifier.height(320.dp)) }
        val list = compose.onNode(hasScrollToIndexAction())
        for ((index, first) in listOf(985 to 0, 1 to 50)) {
            list.performScrollToIndex(index)
            val id = rows.value[999 - index].id.removePrefix("row-")
            val anchor = compose.onNodeWithText("Room $id:", substring = true)
            val y = anchor.fetchSemanticsNode().boundsInRoot.top
            compose.runOnIdle { rows.value = (first until first + 1000).map(::row) }
            compose.waitForIdle()
            assertEquals(y, anchor.fetchSemanticsNode().boundsInRoot.top, .01f)
        }
    }

    @Test fun fiftyMessageWindowRolloverPreservesVisibleRowAndResumesFollowing() {
        fun row(i: Int) = LiveMessage("row-$i", mapOf(
            "uid" to "other", "displayName" to "listener", "kind" to "roomTitleChanged",
            "roomTitle" to "Room $i: " + "a few words ".repeat(i % 3 + 1),
        ))
        val rows = mutableStateOf((0 until 50).map(::row))
        val state = LiveUiState(uid = "me", room = LiveRoom("room", emptyMap()))
        val vm = mock<LiveViewModel> {
            on { blockedAuthors } doReturn MutableStateFlow(emptySet())
            on { blockedAuthorsReady } doReturn MutableStateFlow(true)
        }
        compose.setContent { RoomChat(rows.value, state, vm, 0, {}, { _, _ -> }, Modifier.height(320.dp)) }
        val list = compose.onNode(hasScrollToIndexAction())
        list.performScrollToIndex(15)
        val readingRow = compose.onNodeWithText("Room 34:", substring = true)
        val before = readingRow.fetchSemanticsNode().boundsInRoot.top
        var next = 50
        for (count in listOf(1, 3, 1)) {
            compose.runOnIdle {
                rows.value = rows.value.drop(count) + (next until next + count).map(::row)
                next += count
                assertEquals(50, rows.value.size)
            }
            compose.waitForIdle()
            assertEquals("Rollover must preserve the visible message", before,
                readingRow.fetchSemanticsNode().boundsInRoot.top, .01f)
            compose.onNodeWithText("New messages").assertIsDisplayed()
        }
        compose.onNodeWithText("New messages").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("New messages").assertDoesNotExist()
        compose.runOnIdle {
            rows.value = rows.value.drop(3) + (next until next + 3).map(::row)
        }
        compose.waitForIdle()
        compose.onNodeWithText("New messages").assertDoesNotExist()
        assertEquals(0f, list.fetchSemanticsNode().config[
            androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange
        ].value(), .01f)
    }

}

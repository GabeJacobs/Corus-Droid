package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.foundation.layout.height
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
        compose.runOnIdle { rows.value = rows.value + row(36) }
        val after = compose.onNodeWithText("Room 20", substring = true).fetchSemanticsNode().boundsInRoot.top
        assertEquals("The same message must stay at the same screen position", before, after, .01f)
        compose.onNodeWithText("New messages").assertIsDisplayed().performClick()
        compose.waitForIdle()
        compose.onNodeWithText("New messages").assertDoesNotExist()
        assertEquals(0f, list.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange].value(), .01f)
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

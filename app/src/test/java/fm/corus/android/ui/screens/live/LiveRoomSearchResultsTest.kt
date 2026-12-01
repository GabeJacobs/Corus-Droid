package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "en-rUS-w393dp-h800dp")
class LiveRoomSearchResultsTest {
    @get:Rule val compose = createComposeRule()

    private fun room(id: String, title: String, status: String) = LiveRoom(id, mapOf(
        "title" to title, "status" to status, "hostId" to "host", "hostUsername" to "host",
        "creator" to mapOf("uid" to "creator", "username" to "kkisageek"),
        "endedAt" to 1795737600000L,
    ))

    @Test fun pastResultDismissesSearchInputBeforeOpening() = dismissesSearchInput(active = false)
    @Test fun activeResultDismissesSearchInputBeforeOpening() = dismissesSearchInput(active = true)

    private fun dismissesSearchInput(active: Boolean) {
        val keyboard = org.mockito.kotlin.mock<androidx.compose.ui.platform.SoftwareKeyboardController>()
        var focused = false
        var opened = false
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalSoftwareKeyboardController provides keyboard,
            ) {
                androidx.compose.foundation.layout.Column {
                    androidx.compose.foundation.text.BasicTextField(
                        value = "worldwide", onValueChange = {},
                        modifier = androidx.compose.ui.Modifier.testTag("search-input")
                            .onFocusChanged { focused = it.isFocused },
                    )
                    LiveRoomSearchRow(room("result", "Worldwide Wednesday", if (active) "playing" else "ended"),
                        emptyList(), active) {
                        org.junit.Assert.assertFalse(focused)
                        org.mockito.kotlin.verify(keyboard).hide()
                        opened = true
                    }
                }
            }
        }
        compose.onNodeWithTag("search-input").performClick().assertIsFocused()
        compose.onNodeWithText("Worldwide Wednesday").performClick()
        compose.onNodeWithTag("search-input").assertIsNotFocused()
        org.junit.Assert.assertTrue(opened)
    }

    @Test fun queryResultsUseCompactRowsAndOpenTheCorrectDestination() {
        val pastRoom = room("past", "Worldwide Wednesday", "ended")
        val activeRoom = room("active", "Worldwide live", "playing")
        val past = LiveBrowsePageState().apply {
            rooms = listOf(LivePastRoom(pastRoom, emptyList(), 28)); loaded = true
        }
        val active = LiveDiscoverySnapshotState().apply {
            snapshot = LiveDiscoverySnapshot(listOf(LiveDiscoverySnapshotEntry(activeRoom, emptyList(), 1, 2)), 1)
        }
        var openedActive: String? = null
        var openedPast: String? = null
        compose.setContent {
            LiveRoomSearchResults(past, active, rememberLazyGridState(),
                { openedActive = it.id }, { openedPast = it.id }, {}, {}, {})
        }
        compose.onNodeWithText("Worldwide Wednesday").assertIsDisplayed()
        // The title's clickable parent is a 56dp row, rather than a browse card.
        compose.onNode(hasText("Worldwide Wednesday") and hasClickAction()).assertHeightIsEqualTo(56.dp)
        compose.onNodeWithText("Go Live").assertDoesNotExist()
        compose.onNodeWithText("Created by @kkisageek").assertDoesNotExist()
        compose.onAllNodesWithText("@kkisageek").assertCountEquals(2)
        compose.onNodeWithText("Worldwide live").performClick()
        compose.onNodeWithText("Worldwide Wednesday").performClick()
        assertEquals("active", openedActive)
        assertEquals("past", openedPast)
    }

    @Test fun noMatchesOnlyAppearsAfterBothSearchesSettle() {
        val past = LiveBrowsePageState().apply { loaded = true }
        val active = LiveDiscoverySnapshotState()
        compose.setContent {
            LiveRoomSearchResults(past, active, rememberLazyGridState(), {}, {}, {}, {}, {})
        }
        val noMatches = androidx.test.core.app.ApplicationProvider.getApplicationContext<Application>()
            .getString(fm.corus.android.localization.CorusStrings.live_browse_no_matches)
        compose.onNodeWithText(noMatches).assertDoesNotExist()
        compose.runOnIdle { active.snapshot = LiveDiscoverySnapshot(emptyList(), 1) }
        compose.onNodeWithText(noMatches).assertIsDisplayed()
    }
}

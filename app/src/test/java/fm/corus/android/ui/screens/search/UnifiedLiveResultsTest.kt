package fm.corus.android.ui.screens.search

import android.app.Application
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import fm.corus.android.ui.screens.live.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "en-rUS-w393dp-h800dp")
class UnifiedLiveResultsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun allShowsMatchingPastRoomAndSeeAllOpensLive() {
        val vm = mock<SearchViewModel> {
            on { followingIds } doReturn MutableStateFlow(emptySet<String>())
            on { localFollowedIds } doReturn MutableStateFlow(emptySet<String>())
            on { localUnfollowedIds } doReturn MutableStateFlow(emptySet<String>())
        }
        val room = LiveRoom("wednesday", mapOf("title" to "Worldwide Wednesday", "status" to "ended",
            "hostId" to "host", "hostUsername" to "host"))
        val past = LiveBrowsePageState().apply {
            rooms = listOf(LivePastRoom(room, emptyList(), 28)); loaded = true
        }
        val active = LiveDiscoverySnapshotState().apply { snapshot = LiveDiscoverySnapshot(emptyList(), 1) }
        var opened: String? = null
        var filter: UnifiedSearchFilter? = null
        compose.setContent {
            UnifiedAllResults(rememberLazyListState(), "wednesday", true, true,
                emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), false, true,
                emptySet(), vm, mock(), { filter = it }, {}, {}, {}, {}, {},
                LiveAllSearchState(past, active, {}, { opened = it.id }, {}))
        }
        compose.onNodeWithText("Worldwide Wednesday").assertIsDisplayed().performClick()
        assertEquals("wednesday", opened)
        compose.onNodeWithText("See All", ignoreCase = true).performClick()
        assertEquals(UnifiedSearchFilter.LIVE, filter)
    }
}

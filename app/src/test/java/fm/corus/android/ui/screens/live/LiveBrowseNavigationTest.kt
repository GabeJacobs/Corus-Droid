package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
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
class LiveBrowseNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun backFromSetlistRestoresYourRoomsAndScrollPosition() {
        val past = LiveBrowsePageState().apply { loaded = true }
        val mine = LiveBrowsePageState().apply {
            loaded = true
            rooms = (1..40).map { index ->
                LivePastRoom(LiveRoom("room-$index", mapOf("title" to "My room $index")), emptyList(), 0)
            }
        }
        val snapshot = LiveDiscoverySnapshotState().apply {
            this.snapshot = LiveDiscoverySnapshot(emptyList(), 1)
        }
        val vm = mock<LiveViewModel>()
        whenever(vm.shows).thenReturn(ShowSession().apply { clearAccess(disabledFor = "gabe") })
        whenever(vm.state).thenReturn(MutableStateFlow(LiveUiState(uid = "gabe")))
        whenever(vm.browseModel("gabe", "past", "")).thenReturn(past)
        whenever(vm.browseModel("gabe", "mine", "")).thenReturn(mine)
        whenever(vm.discoverySnapshotModel("gabe", "")).thenReturn(snapshot)
        val navigation = LiveNavigation(LiveNavigationState(
            access = LiveAccess(false, false, false, false, false, false, false),
            roomCoversFeed = false, discovery = emptyList(), discoveryListenerCounts = emptyMap(),
            trendingRooms = emptyList(), showGoLive = true, canOpenSetup = true,
            mixedSaves = null, mixedSavesLoading = false, mixedSavesHasMore = false, mixedSavesFailed = false,
        ), vm, {})
        lateinit var nav: NavHostController
        lateinit var grid: LazyGridState
        doAnswer { nav.navigate("setlist"); null }.whenever(vm).openPastRoom(any())
        compose.setContent {
            nav = rememberNavController()
            CompositionLocalProvider(LocalLiveNavigation provides navigation) {
                NavHost(nav, startDestination = "browse") {
                    composable("browse") {
                        grid = rememberLazyGridState()
                        Box(Modifier.fillMaxSize()) { LiveBrowseScreen("", grid, isActive = false) }
                    }
                    composable("setlist") {
                        Button(onClick = { nav.popBackStack() }) { Text("Back from setlist") }
                    }
                }
            }
        }
        compose.onNodeWithText("PAST ROOMS").performClick()
        compose.onNodeWithText("Your rooms").performClick()
        compose.runOnIdle { runBlocking { grid.scrollToItem(20, 37) } }
        var position = 0 to 0
        compose.runOnIdle { position = grid.firstVisibleItemIndex to grid.firstVisibleItemScrollOffset }
        compose.onAllNodes(hasText("My room", substring = true))[0].performClick()
        compose.onNodeWithText("Back from setlist").assertIsDisplayed()
        compose.waitForIdle()
        compose.onNodeWithText("Back from setlist").performClick()
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(position, grid.firstVisibleItemIndex to grid.firstVisibleItemScrollOffset)
        }
        compose.onAllNodes(hasText("My room", substring = true))[0].assertIsDisplayed()
        compose.runOnIdle { runBlocking { grid.scrollToItem(1) } }
        compose.onNodeWithText("YOUR ROOMS").assertIsDisplayed()
    }
}

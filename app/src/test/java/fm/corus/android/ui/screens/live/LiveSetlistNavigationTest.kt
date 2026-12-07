package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.padding
import fm.corus.android.ui.navigation.safePopBackStack
import fm.corus.android.ui.navigation.LiveSetlistRoute
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import fm.corus.android.ui.navigation.SongDetailRoute
import fm.corus.android.ui.player.rememberPlayerExpansionState
import kotlinx.coroutines.CompletableDeferred
import org.mockito.kotlin.doSuspendableAnswer
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "en-rUS-w393dp-h800dp")
class LiveSetlistNavigationTest {
    @get:Rule
    val compose = createComposeRule()

    @Test fun setlistLeavesBottomPlayerVisibleAndInteractive() {
        var playerTapped = false
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                // Match the app's sibling order and player layer.
                androidx.compose.material3.Surface(
                    modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
                        .zIndex(1f).fillMaxWidth().height(140.dp),
                ) {
                    Button(onClick = { playerTapped = true }) { Text("Mini player") }
                }
                Box(Modifier.fillMaxSize().padding(bottom = 140.dp)) {
                    LiveSetlistPage(close = {}, headerActions = {}) { Text("Setlist content") }
                }
            }
        }
        val content = compose.onNodeWithText("Setlist content").fetchSemanticsNode().boundsInRoot
        val player = compose.onNodeWithText("Mini player").fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue("content=$content player=$player", content.bottom <= player.top)
        compose.onNodeWithText("Mini player").assertIsDisplayed().performTouchInput { click() }
        org.junit.Assert.assertTrue(playerTapped)
    }

    @Test fun savedSetlistOpensAsAPageWithTheStandardBackButton() {
        val vm = mock<LiveViewModel> {
            onBlocking { fullSetlist("saved-room") } doSuspendableAnswer { emptyList<LiveTrack>() to true }
        }
        whenever(vm.profile).thenReturn(MutableStateFlow(null))
        whenever(vm.fullClubAccess).thenReturn(MutableStateFlow(true))
        whenever(vm.state).thenReturn(MutableStateFlow(LiveUiState()))
        val room = LiveRoom("saved-room", mapOf("title" to "Saved show", "status" to "ended"))
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                LiveSavedSetlistPage(room, vm, close = vm::closeSavedSetlist)
            }
        }
        compose.onNodeWithText("Saved show").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").assertIsDisplayed().performClick()
        org.mockito.kotlin.verify(vm).closeSavedSetlist()
    }

    @Test fun playPassesTheFullChronologicalSetlistToPlayback() {
        val tracks = (1..45).map { index -> LiveTrack(fm.corus.android.data.model.CymbalTrack(
            id = "song-$index", name = "Set song $index", artistName = "Artist", albumName = "Album",
            durationMs = 180000)) }
        val vm = mock<LiveViewModel> {
            onBlocking { fullSetlist("play-room") } doSuspendableAnswer { tracks to true }
        }
        whenever(vm.profile).thenReturn(MutableStateFlow(null))
        whenever(vm.fullClubAccess).thenReturn(MutableStateFlow(true))
        whenever(vm.state).thenReturn(MutableStateFlow(LiveUiState()))
        val room = LiveRoom("play-room", mapOf("title" to "Full show", "status" to "ended"))
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                LiveSavedSetlistPage(room, vm, close = vm::closeSavedSetlist)
            }
        }
        compose.onNodeWithText("Play").performScrollTo().performClick()
        org.mockito.kotlin.verify(vm).playSetlist("play-room", tracks)
    }

    @Test fun appleMusicExportUsesFullHistoryWithTheSharedButtonLabel() {
        val tracks = (1..145).map { index -> LiveTrack(fm.corus.android.data.model.CymbalTrack(
            id = "song-$index", name = "Set song $index", artistName = "Artist", albumName = "Album",
            durationMs = 180000)) }
        val vm = mock<LiveViewModel> {
            onBlocking { fullSetlist("apple-room") } doSuspendableAnswer { tracks to true }
            onBlocking { exportSetlist("apple-room") } doSuspendableAnswer { "https://music.apple.com/library/playlists" }
        }
        whenever(vm.profile).thenReturn(MutableStateFlow(null))
        whenever(vm.fullClubAccess).thenReturn(MutableStateFlow(true))
        whenever(vm.state).thenReturn(MutableStateFlow(LiveUiState(
            setlistExportProvider = fm.corus.android.data.model.MusicService.APPLE_MUSIC)))
        val room = LiveRoom("apple-room", mapOf("title" to "Full show", "status" to "ended"))
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                LiveSavedSetlistPage(room, vm, close = vm::closeSavedSetlist)
            }
        }
        compose.onNodeWithText("Export playlist").performScrollTo().performClick()
        kotlinx.coroutines.runBlocking { org.mockito.kotlin.verify(vm).exportSetlist("apple-room") }
    }

    @Test fun soundCloudOnlySetExplainsExportAndKeepsSong() = sourceOnlyExport(fm.corus.android.data.model.TrackSource.SOUNDCLOUD)
    @Test fun bandcampOnlySetExplainsExportAndKeepsSong() = sourceOnlyExport(fm.corus.android.data.model.TrackSource.BANDCAMP)

    private fun sourceOnlyExport(source: fm.corus.android.data.model.TrackSource) {
        val track = LiveTrack(fm.corus.android.data.model.CymbalTrack(
            id = "source-song", name = "Only source song", artistName = "Artist", albumName = "Album",
            source = source, durationMs = 180000))
        val vm = mock<LiveViewModel> {
            onBlocking { fullSetlist("source-room") } doSuspendableAnswer { listOf(track) to true }
        }
        whenever(vm.profile).thenReturn(MutableStateFlow(null))
        whenever(vm.fullClubAccess).thenReturn(MutableStateFlow(true))
        whenever(vm.state).thenReturn(MutableStateFlow(LiveUiState()))
        val room = LiveRoom("source-room", mapOf("title" to "Source set", "status" to "ended"))
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                LiveSavedSetlistPage(room, vm, close = vm::closeSavedSetlist)
            }
        }
        compose.onNodeWithText("Only source song").assertExists()
        compose.onNodeWithText("Export playlist").performScrollTo().performClick()
        compose.onNodeWithText("This set has no Spotify or Apple Music songs to export.").assertIsDisplayed()
        kotlinx.coroutines.runBlocking { org.mockito.kotlin.verify(vm, org.mockito.kotlin.never()).exportSetlist(org.mockito.kotlin.any()) }
    }

    @Test
    fun coldSetlistDoesNotFlashRecentWindowWhileFullHistoryLoads() {
        val history = CompletableDeferred<Pair<List<LiveTrack>, Boolean>>()
        val vm = mock<LiveViewModel> {
            onBlocking { fullSetlist("cold-room") } doSuspendableAnswer { history.await() }
        }
        whenever(vm.profile).thenReturn(MutableStateFlow(null))
        whenever(vm.fullClubAccess).thenReturn(MutableStateFlow(true))
        whenever(vm.state).thenReturn(MutableStateFlow(LiveUiState()))
        val room = LiveRoom("cold-room", mapOf("title" to "Selected room", "recent" to listOf(
            mapOf("id" to "recent", "title" to "Recent window song", "durationMs" to 180000),
        )))
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                LiveSavedSetlistPage(room, vm, close = vm::closeSavedSetlist)
            }
        }
        compose.onNodeWithText("Selected room").assertIsDisplayed()
        compose.onNodeWithText("Recent window song").assertDoesNotExist()
        history.complete(listOf(LiveTrack(fm.corus.android.data.model.CymbalTrack(
            id = "oldest", name = "Oldest full-history song", artistName = "Artist", albumName = "Album", durationMs = 180000))) to true)
        compose.waitForIdle()
        compose.onNodeWithText("Oldest full-history song").assertIsDisplayed()
    }

    @Test
    fun songPushKeepsSetlistUnderneathAndBackRestoresScrollPosition() {
        val vm = mock<LiveViewModel>()
        whenever(vm.profile).thenReturn(MutableStateFlow(null))
        whenever(vm.fullClubAccess).thenReturn(MutableStateFlow(true))
        whenever(vm.state).thenReturn(MutableStateFlow(LiveUiState()))
        val room = LiveRoom("room", mapOf(
            "title" to "Test Live Set",
            "recent" to (1..25).reversed().map { number ->
                mapOf("id" to "track-$number", "title" to "Song $number", "durationMs" to 180_000)
            },
        ))
        kotlinx.coroutines.runBlocking { whenever(vm.fullSetlist(room.id)).thenReturn(room.setlist to true) }
        compose.setContent {
            val navController = rememberNavController()
            NavHost(navController, startDestination = "feed",
                enterTransition = { slideInHorizontally(tween(400)) { it } },
                exitTransition = { slideOutHorizontally(tween(400)) { -it / 3 } },
                popEnterTransition = { slideInHorizontally(tween(400)) { -it / 3 } },
                popExitTransition = { slideOutHorizontally(tween(400)) { it } },
            ) {
                composable("feed") {
                    Button(onClick = { navController.navigate(LiveSetlistRoute(room.id)) }) { Text("Open setlist") }
                }
                composable<LiveSetlistRoute> {
                    LiveSavedSetlistPage(room, vm, navController, close = { navController.safePopBackStack() })
                }
                composable<SongDetailRoute> { entry ->
                    val song = entry.toRoute<SongDetailRoute>()
                    Box(Modifier.fillMaxSize().background(Color.Blue).testTag("song-page")) {
                        Button(onClick = { navController.popBackStack() }) { Text("Back from ${song.songName}") }
                    }
                }
            }
        }
        compose.onNodeWithText("Open setlist").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(21)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Song 21").performClick()
        compose.mainClock.advanceTimeBy(160)
        // The outgoing screen is the setlist for the whole ordinary push, never Search.
        compose.onNodeWithText("Setlist").assertExists()
        compose.onNodeWithText("Open setlist").assertDoesNotExist()
        org.junit.Assert.assertTrue(compose.onNodeWithTag("song-page").fetchSemanticsNode().boundsInRoot.left > 0f)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("Back from Song 21").assertIsDisplayed().performClick()
        compose.onNodeWithText("Setlist").assertIsDisplayed()
        compose.onNodeWithText("Song 21").assertIsDisplayed()
        // Full history belongs to the setlist entry and survives the song push.
        kotlinx.coroutines.runBlocking { org.mockito.kotlin.verify(vm).fullSetlist(room.id) }
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("Back").performClick()
        compose.mainClock.advanceTimeBy(160)
        org.junit.Assert.assertTrue(compose.onNodeWithText("Setlist").fetchSemanticsNode().boundsInRoot.left > 0f)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("Open setlist").assertIsDisplayed()
    }
}

package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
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

    @Test fun playPassesTheFullChronologicalSetlistToPlayback() {
        val tracks = (1..45).map { index -> LiveTrack(fm.corus.android.data.model.CymbalTrack(
            id = "song-$index", name = "Set song $index", artistName = "Artist", albumName = "Album",
            durationMs = 180000)) }
        val vm = mock<LiveViewModel> {
            onBlocking { fullSetlist("play-room") } doSuspendableAnswer { tracks to true }
        }
        whenever(vm.profile).thenReturn(MutableStateFlow(null))
        whenever(vm.state).thenReturn(MutableStateFlow(LiveUiState()))
        val room = LiveRoom("play-room", mapOf("title" to "Full show", "status" to "ended"))
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                LivePresentation(state = LiveUiState(openSavedSetlist = room), vm = vm,
                    profileDetails = { _, _ -> }, openSong = {}, nowPlayingDetails = { _, _ -> },
                    roomExpansion = rememberPlayerExpansionState(), parkInsetPx = 0f)
            }
        }
        compose.onNodeWithText("Play").performScrollTo().performClick()
        org.mockito.kotlin.verify(vm).playSetlist(tracks)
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
        whenever(vm.state).thenReturn(MutableStateFlow(LiveUiState()))
        val room = LiveRoom("source-room", mapOf("title" to "Source set", "status" to "ended"))
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                LivePresentation(state = LiveUiState(openSavedSetlist = room), vm = vm,
                    profileDetails = { _, _ -> }, openSong = {}, nowPlayingDetails = { _, _ -> },
                    roomExpansion = rememberPlayerExpansionState(), parkInsetPx = 0f)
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
        whenever(vm.state).thenReturn(MutableStateFlow(LiveUiState()))
        val room = LiveRoom("cold-room", mapOf("title" to "Selected room", "recent" to listOf(
            mapOf("id" to "recent", "title" to "Recent window song", "durationMs" to 180000),
        )))
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                LivePresentation(state = LiveUiState(openSavedSetlist = room), vm = vm,
                    profileDetails = { _, _ -> }, openSong = {}, nowPlayingDetails = { _, _ -> },
                    roomExpansion = rememberPlayerExpansionState(), parkInsetPx = 0f)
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
    fun backFromSongRestoresSetlistScrollPosition() {
        val vm = mock<LiveViewModel>()
        whenever(vm.profile).thenReturn(MutableStateFlow(null))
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
            Box(Modifier.fillMaxSize()) {
                NavHost(navController, startDestination = "feed") {
                    composable("feed") { Text("Feed") }
                    composable<SongDetailRoute> { entry ->
                        val song = entry.toRoute<SongDetailRoute>()
                        Button(onClick = { navController.popBackStack() }) { Text("Back from ${song.songName}") }
                    }
                }
                LivePresentation(
                    state = LiveUiState(ended = room),
                    vm = vm,
                    profileDetails = { _, _ -> },
                    openSong = {},
                    setlistNavController = navController,
                    nowPlayingDetails = { _, _ -> },
                    roomExpansion = rememberPlayerExpansionState(),
                    parkInsetPx = 0f,
                )
            }
        }

        compose.onNodeWithText("View setlist", ignoreCase = true).performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(21)
        compose.onNodeWithText("Song 21").performClick()
        compose.onNodeWithText("Live setlist").assertDoesNotExist()
        compose.onNodeWithText("Back from Song 21").assertIsDisplayed().performClick()
        compose.onNodeWithText("Live setlist").assertIsDisplayed()
        compose.onNodeWithText("Song 21").assertIsDisplayed()
    }
}

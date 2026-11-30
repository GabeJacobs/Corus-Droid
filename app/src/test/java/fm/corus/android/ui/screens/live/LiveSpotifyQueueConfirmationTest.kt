package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "en")
class LiveSpotifyQueueConfirmationTest {
    @get:Rule val compose = createComposeRule()
    private val song = LiveTrack.parse(mapOf("id" to "am:123", "source" to "applemusic", "title" to "Song", "durationMs" to 180_000))!!

    private fun render(missing: Boolean, added: MutableList<LiveTrack>) {
        val vm = mock<LiveViewModel> {
            onBlocking { queueTrackUnavailableOnSpotify(any()) } doReturn missing
        }
        compose.setContent {
            val confirmation = rememberLiveSpotifyQueueConfirmation(vm,
                onRemove = { tracks -> added.removeAll(tracks.toSet()) },
                isQueued = { it in added },
            ) { added.addAll(it) }
            TextButton(onClick = { confirmation.add(listOf(song)) }) { Text("Queue selection") }
        }
        compose.onNodeWithText("Queue selection").performClick()
        compose.waitForIdle()
    }

    @Test fun confirmedMissingSongIsAlreadyQueuedAndKeepDoesNotDuplicate() {
        val added = mutableListOf<LiveTrack>()
        render(true, added)
        compose.onNodeWithText("Not available on Spotify").assertIsDisplayed()
        compose.onNodeWithText("Listeners using Spotify won’t hear this song.", substring = true).assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(song), added) }
        compose.onNodeWithText("Keep in queue").performClick()
        compose.runOnIdle { assertEquals(listOf(song), added) }
    }

    @Test fun removeDeletesOnlyTheUnavailableSong() {
        val added = mutableListOf<LiveTrack>()
        render(true, added)
        val later = song.copy(song = song.song.copy(id = "spotify:later", name = "Later"))
        compose.runOnIdle { added.add(later) }
        compose.onNodeWithText("Remove from queue").performClick()
        compose.runOnIdle { assertEquals(listOf(later), added) }
    }

    @Test fun availableOrUnknownSongNeedsNoConfirmation() {
        val added = mutableListOf<LiveTrack>()
        render(false, added)
        compose.onNodeWithText("Not available on Spotify").assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf(song), added) }
    }
    @Test fun slowLookupDoesNotBlockAnotherAddition() {
        val answer = kotlinx.coroutines.CompletableDeferred<Boolean>()
        val vm = mock<LiveViewModel> {
            onBlocking { queueTrackUnavailableOnSpotify(any()) } doSuspendableAnswer { answer.await() }
        }
        val added = mutableListOf<LiveTrack>()
        val later = song.copy(song = song.song.copy(id = "am:later", name = "Later"))
        compose.setContent {
            val confirmation = rememberLiveSpotifyQueueConfirmation(vm,
                onRemove = { tracks -> added.removeAll(tracks.toSet()) },
                isQueued = { it in added },
            ) { added.addAll(it) }
            androidx.compose.foundation.layout.Column {
                TextButton(onClick = { confirmation.add(listOf(song)) }) { Text("First") }
                TextButton(onClick = { confirmation.add(listOf(later)) }) { Text("Second") }
            }
        }
        compose.onNodeWithText("First").performClick()
        compose.onNodeWithText("Second").performClick()
        compose.runOnIdle { assertEquals(listOf(song, later), added) }
        compose.runOnIdle { answer.complete(false) }
        compose.waitForIdle()
        compose.onNodeWithText("Not available on Spotify").assertDoesNotExist()
    }

}

package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import fm.corus.android.ui.theme.CorusTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "en-rUS")
class LiveHistoryTrackRowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun showsReadOnlySaveCountAndOpensSong() {
        val track = requireNotNull(LiveTrack.parse(mapOf(
            "id" to "recent-song", "title" to "Song", "artist" to "Artist", "durationMs" to 180_000L,
        )))
        var songOpens = 0
        compose.setContent {
            CorusTheme(darkTheme = false) {
                LiveHistoryTrackRow(
                    track = track,
                    onTrack = { songOpens++ },
                    saveCount = 4,
                    showDJCredit = false,
                )
            }
        }
        compose.onNodeWithContentDescription("Save song").assertDoesNotExist()
        compose.onNodeWithContentDescription("Remove from Saves").assertDoesNotExist()
        compose.onNodeWithText("4", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Song").performClick()
        compose.runOnIdle { assertEquals(1, songOpens) }
    }
}

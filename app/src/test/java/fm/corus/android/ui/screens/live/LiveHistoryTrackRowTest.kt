package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import fm.corus.android.ui.theme.CorusTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "en-rUS")
class LiveHistoryTrackRowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun bookmarkShowsSaveAndUnsaveActions() {
        val track = requireNotNull(LiveTrack.parse(mapOf(
            "id" to "recent-song", "title" to "Song", "artist" to "Artist", "durationMs" to 180_000L,
        )))
        val access = LiveAccess(false, false, false, false, false, saves = true, sourceTracks = false)
        val state = mutableStateOf(LiveUiState(uid = "listener", access = access))
        val id = LiveViewModel.saveId(track)
        compose.setContent {
            CorusTheme(darkTheme = false) {
                LiveHistoryTrackRow(
                    track = track,
                    state = state.value,
                    onSave = {
                        val savedIds = state.value.savedIds
                        state.value = state.value.copy(savedIds = if (id in savedIds) savedIds - id else savedIds + id)
                    },
                    onTrack = {},
                    saveCount = 0,
                    showDJCredit = false,
                )
            }
        }
        compose.onNodeWithContentDescription("Save song").performClick()
        compose.onNodeWithContentDescription("Remove from Saves").performClick()
        compose.onNodeWithContentDescription("Save song").assertExists()
    }
}

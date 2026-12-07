package fm.corus.android.ui.screens.feed

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import fm.corus.android.data.model.CymbalTrack
import fm.corus.android.localization.CorusStrings
import fm.corus.android.ui.components.ToastManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SongBookmarkControlTest {
    @get:Rule val compose = createComposeRule()

    private val track = CymbalTrack(id = "althea", name = "Althea", artistName = "Grateful Dead", albumName = "Go to Heaven")
    private val saveLabel get() = RuntimeEnvironment.getApplication().getString(CorusStrings.song_save_action)
    private val removeLabel get() = RuntimeEnvironment.getApplication().getString(CorusStrings.corus_live_save_unsave)

    @Test fun failedAutomaticBookmarkCheckDoesNotShowToast() {
        val model = mock<SongDetailViewModel> {
            on { songSaveUserId }.thenReturn("viewer")
            on { observeSongSave("viewer", track) }.thenReturn(flow { error("Lookup failed") })
        }
        val events = mutableListOf<ToastManager.Event>()
        val listener = CoroutineScope(Dispatchers.Unconfined).launch {
            ToastManager.events.collect { events += it }
        }
        try {
            compose.setContent { SongBookmarkControl(track, setlist = null, tint = Color.Black, viewModel = model) }
            compose.onNodeWithTag("song_bookmark_icon", useUnmergedTree = true).assertIsDisplayed()
            compose.runOnIdle { assertTrue(events.isEmpty()) }
        } finally {
            listener.cancel()
        }
    }

    @Test fun unknownRecordingDisplaysDisabledBookmarkImmediately() {
        val status = MutableStateFlow<Boolean?>(null)
        val model = mock<SongDetailViewModel> {
            on { songSaveUserId }.thenReturn("viewer")
            on { observeSongSave("viewer", track) }.thenReturn(status.filterNotNull())
        }
        compose.setContent { SongBookmarkControl(track, setlist = null, tint = Color.Black, viewModel = model) }

        compose.onNodeWithTag("song_bookmark_icon", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription(saveLabel).assertDoesNotExist()
        compose.onNodeWithContentDescription(removeLabel).assertDoesNotExist()

        compose.runOnIdle { status.value = true }
        compose.onNodeWithContentDescription(removeLabel).assertIsDisplayed().assertIsEnabled()

        compose.runOnIdle { status.value = false }
        compose.onNodeWithContentDescription(saveLabel).assertIsDisplayed().assertIsEnabled()
    }

    @Test fun savedSourcePostShowsFilledBookmarkBeforeLookupFinishes() {
        val status = MutableStateFlow<Boolean?>(null)
        val model = mock<SongDetailViewModel> {
            on { songSaveUserId }.thenReturn("viewer")
            on { isSourcePostSaved("saved-post") }.thenReturn(true)
            on { observeSongSave("viewer", track) }.thenReturn(status.filterNotNull())
        }
        compose.setContent {
            SongBookmarkControl(track, setlist = null, tint = Color.Black, viewModel = model, discoveryPostId = "saved-post")
        }

        compose.onNodeWithContentDescription(removeLabel).assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithContentDescription(saveLabel).assertDoesNotExist()

        compose.runOnIdle { status.value = true }
        compose.onNodeWithContentDescription(removeLabel).assertIsDisplayed().assertIsEnabled()
    }

    @Test fun recentlyPlayedCanShowTheKnownSavedStateBeforeLookupFinishes() {
        val status = MutableStateFlow<Boolean?>(null)
        val model = mock<SongDetailViewModel> {
            on { songSaveUserId }.thenReturn("viewer")
            on { observeSongSave("viewer", track) }.thenReturn(status.filterNotNull())
        }
        compose.setContent {
            SongBookmarkControl(track, setlist = null, tint = Color.Black, viewModel = model, initiallySaved = true)
        }
        compose.onNodeWithContentDescription(removeLabel).assertIsDisplayed().assertIsNotEnabled()

        compose.runOnIdle { status.value = false }
        compose.onNodeWithContentDescription(saveLabel).assertIsDisplayed().assertIsEnabled()
    }
}

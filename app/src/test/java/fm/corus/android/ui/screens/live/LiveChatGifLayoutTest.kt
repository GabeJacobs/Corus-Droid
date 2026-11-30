package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiveChatGifLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun wideGifReservesItsFinalFrameBeforeLoading() = checkFrame(3.0, 170f, 170f / 3)
    @Test fun portraitGifReservesItsFinalFrameBeforeLoading() = checkFrame(1.0 / 3, 170f / 3, 170f)
    @Test fun squareGifReservesItsFinalFrameBeforeLoading() = checkFrame(1.0, 170f, 170f)

    private fun checkFrame(ratio: Double, width: Float, height: Float) {
        val state = LiveUiState(uid = "me", room = LiveRoom("room", emptyMap()), hasLoadedMessages = true)
        val message = LiveMessage("gif", mapOf(
            "uid" to "other", "displayName" to "listener", "text" to "A GIF",
            "gifURL" to "https://gif.test/pending.gif", "gifAspectRatio" to ratio,
        ))
        val vm = mock<LiveViewModel> {
            on { blockedAuthors } doReturn MutableStateFlow(emptySet())
            on { blockedAuthorsReady } doReturn MutableStateFlow(true)
        }
        compose.setContent { RoomChat(listOf(message), state, vm, 0, {}, { _, _ -> }, Modifier.height(400.dp)) }
        compose.onNodeWithContentDescription("GIF", useUnmergedTree = true)
            .assertWidthIsEqualTo(width.dp).assertHeightIsEqualTo(height.dp)
    }
}

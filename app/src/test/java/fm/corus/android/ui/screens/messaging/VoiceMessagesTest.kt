package fm.corus.android.ui.screens.messaging

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import fm.corus.android.data.model.CymbalMessage
import fm.corus.android.data.model.MessageType
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class VoiceMessagesTest {
    @get:Rule val compose = createComposeRule()

    @Test fun loadingImmediatelyReplacesPlayWithoutChangingTheTouchTarget() {
        var downloads = 0
        val message = CymbalMessage("id", "thread", "other", type = MessageType.VOICE, mediaDurationMs = 5000)
        compose.setContent {
            VoiceMessagePlayer(message) {
                downloads++
                awaitCancellation()
            }
        }
        val play = compose.onNodeWithContentDescription("Play voice message")
        val bounds = play.fetchSemanticsNode().boundsInRoot
        play.performClick()
        compose.runOnIdle { assertEquals(1, downloads) }
        val loading = compose.onNodeWithContentDescription("Loading voice message")
        loading.assertIsDisplayed().assertIsNotEnabled()
        play.assertDoesNotExist()
        compose.onNodeWithContentDescription("Pause voice message").assertDoesNotExist()
        assertEquals(bounds, loading.fetchSemanticsNode().boundsInRoot)
        loading.performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, downloads) }
    }

    @Test fun failedDownloadOffersRetryAndClearsLoading() {
        var downloads = 0
        val message = CymbalMessage("id", "thread", "other", type = MessageType.VOICE, mediaDurationMs = 5000)
        compose.setContent {
            VoiceMessagePlayer(message) {
                downloads++
                if (downloads == 1) error("offline")
                awaitCancellation()
            }
        }
        compose.onNodeWithContentDescription("Play voice message").performClick()
        compose.onNodeWithContentDescription("Loading voice message").assertDoesNotExist()
        compose.onNodeWithContentDescription("Retry playback").assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("Loading voice message").assertIsDisplayed()
        compose.runOnIdle { assertEquals(2, downloads) }
    }

    @Test fun pauseShowsScrubbablePreviewAndResumeDoesNotSubmit() {
        val reviewing = androidx.compose.runtime.mutableStateOf(false)
        val playing = androidx.compose.runtime.mutableStateOf(false)
        val position = androidx.compose.runtime.mutableIntStateOf(0)
        var sent = false
        var discarded = false
        val samples = List(78) { i ->
            ((kotlin.math.sin(i * 0.127) * .85 + .1).coerceAtLeast(0.0) *
                (.8 + .2 * kotlin.math.cos(i * 2.2))).toFloat()
        }
        compose.setContent {
            fm.corus.android.ui.theme.CorusContentTheme(false) {
                VoiceRecordingControls(
                    levels = samples, elapsed = 5000, reviewing = reviewing.value,
                    playing = playing.value, position = position.intValue, preparing = false, sending = false,
                    onDiscard = { discarded = true },
                    onToggleRecording = { reviewing.value = !reviewing.value },
                    onPreview = { playing.value = !playing.value },
                    onSeek = { position.intValue = it },
                    onSend = { sent = true },
                )
            }
        }
        fun button(label: String) = compose.onNodeWithContentDescription(label)
        compose.onNodeWithText("0:05").assertIsDisplayed()
        button("Pause recording").performClick()
        button("Play preview").performClick()
        button("Pause preview").performClick()
        button("Playback position").performTouchInput { click(center) }
        compose.onNodeWithText("0:02").assertIsDisplayed()
        button("Resume recording").performClick()
        button("Pause recording").assertIsDisplayed()
        button("Play preview").assertDoesNotExist()
        assertEquals(false, discarded)
        assertEquals(false, sent)
        button("Send voice message").performClick()
        assertEquals(true, sent)
    }
}

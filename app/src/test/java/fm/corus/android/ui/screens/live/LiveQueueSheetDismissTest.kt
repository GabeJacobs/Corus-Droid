package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "en-rUS-w393dp-h800dp")
class LiveQueueSheetDismissTest {
    @get:Rule val compose = createComposeRule()

    private fun showQueue(close: () -> Unit) {
        compose.setContent {
            var visible by remember { mutableStateOf(true) }
            val dismiss = { visible = false; close() }
            if (visible) LiveSheet("Queue", dismiss, large = true, done = dismiss, guardDismissGestures = true) {
                Box(Modifier.fillMaxWidth().height(600.dp).testTag("queue-content"))
            }
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1200)
        compose.waitForIdle()
    }

    @Test fun shortFlickStaysOpenAndDoneCloses() {
        var dismissed = 0
        showQueue { dismissed++ }
        compose.onNodeWithTag("queue-content").performTouchInput {
            swipe(Offset(center.x, 20f), Offset(center.x, 55f), durationMillis = 80)
        }
        compose.waitForIdle()
        compose.onNodeWithText("Queue").assertIsDisplayed()
        assertEquals(0, dismissed)
        compose.onNodeWithText("Done").performClick()
        compose.waitForIdle()
        assertEquals(1, dismissed)
        compose.onNodeWithText("Queue").assertDoesNotExist()
    }

    @Test fun deliberateDownwardDragStillCloses() {
        var dismissed = 0
        showQueue { dismissed++ }
        compose.onNodeWithTag("queue-content").performTouchInput {
            swipe(Offset(center.x, 20f), Offset(center.x, height.toFloat() - 20f), durationMillis = 300)
        }
        compose.waitForIdle()
        assertEquals(1, dismissed)
    }
}

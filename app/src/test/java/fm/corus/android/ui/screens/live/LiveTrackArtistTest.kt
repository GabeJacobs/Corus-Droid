package fm.corus.android.ui.screens.live

import android.app.Application
import android.os.Looper
import org.robolectric.Shadows.shadowOf
import java.time.Duration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import fm.corus.android.ui.components.MarqueeText
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [34])
class LiveTrackArtistTest {
    @get:Rule val compose = createComposeRule()
    private val longText = "Robson Jorge & Lincoln Olivetti — a long name that exceeds the available width"

    @Test fun artistStaysStill() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CorusTheme(darkTheme = false) {
                Box(Modifier.width(180.dp)) { LiveTrackArtist(longText) }
            }
        }
        compose.waitForIdle()
        val before = compose.onNodeWithText(longText, useUnmergedTree = true).fetchSemanticsNode().positionInRoot.x
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(3_000))
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        val after = compose.onNodeWithText(longText, useUnmergedTree = true).fetchSemanticsNode().positionInRoot.x
        assertEquals("Artist should truncate without scrolling", before, after, 0.5f)
    }

    @Test fun titleMovesThroughIntermediatePositions() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CorusTheme(darkTheme = false) {
                Box(Modifier.width(180.dp)) {
                    MarqueeText(longText, CorusFont.songTitle, CorusColors.Text, endpointPauseMs = 0)
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(2_700)
        val positions = (0..5).map {
            compose.mainClock.advanceTimeBy(200)
            compose.waitForIdle()
            compose.onNodeWithText(longText, useUnmergedTree = true).fetchSemanticsNode().positionInRoot.x
        }
        println("TITLE_POSITIONS $positions")
        assertTrue("Title must move through multiple positions, not flip endpoints", positions.distinct().size >= 5)
        assertTrue("Title should move continuously toward the end", positions.zipWithNext().all { (a, b) -> b < a })
    }
}

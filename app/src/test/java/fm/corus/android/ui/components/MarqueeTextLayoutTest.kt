package fm.corus.android.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusTheme
import fm.corus.android.ui.screens.live.LiveTrackArtist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class MarqueeTextLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `overflowing title starts inset and holds before scrolling left`() {
        val title = mutableStateOf("The first song title that overflows the player")
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CorusTheme(darkTheme = false) {
                MarqueeText(
                    text = title.value,
                    style = CorusFont.songTitle,
                    color = CorusColors.Text,
                    modifier = Modifier.width(140.dp).testTag("marquee"),
                    pointsPerSecond = 21f,
                    endpointPauseMs = 1_000,
                )
            }
        }

        val left = compose.onNodeWithTag("marquee").getUnclippedBoundsInRoot().left
        fun titleLeft() = compose.onNodeWithText(title.value).getUnclippedBoundsInRoot().left

        val start = titleLeft()
        assertEquals(left + 2.dp, start)
        compose.mainClock.advanceTimeBy(500)
        assertEquals(start, titleLeft())
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue(titleLeft() < start)

        compose.runOnIdle { title.value = "The next song title that overflows the player" }
        compose.mainClock.advanceTimeByFrame()
        assertEquals(start, titleLeft())
        compose.mainClock.advanceTimeBy(500)
        assertEquals(start, titleLeft())
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue(titleLeft() < start)

        compose.runOnIdle { title.value = "Short title" }
        compose.mainClock.advanceTimeByFrame()
        assertEquals(left, titleLeft())
    }

    @Test fun `short artist keeps likes and saves beside its text`() {
        compose.setContent {
            CorusTheme(darkTheme = false) {
                Row(Modifier.width(280.dp).testTag("row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    LiveTrackArtist("Ellisar", Modifier.weight(1f, fill = false).testTag("artist"))
                    Text("· ♥ 4", Modifier.testTag("likes"))
                    Text("▣ 2", Modifier.testTag("saves"))
                }
            }
        }
        val row = compose.onNodeWithTag("row").fetchSemanticsNode().boundsInRoot
        val artist = compose.onNodeWithTag("artist").fetchSemanticsNode().boundsInRoot
        val likes = compose.onNodeWithTag("likes").fetchSemanticsNode().boundsInRoot
        val saves = compose.onNodeWithTag("saves").fetchSemanticsNode().boundsInRoot
        assertTrue("Short artist must wrap its content, leaving counts beside the name", artist.width < row.width / 2)
        assertTrue("Likes must follow the artist", likes.left >= artist.right)
        assertTrue("Saves must follow likes and fit in the row", saves.left >= likes.right && saves.right <= row.right)
    }
}

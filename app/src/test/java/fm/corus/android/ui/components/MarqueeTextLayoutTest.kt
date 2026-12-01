package fm.corus.android.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class MarqueeTextLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `short artist keeps likes and saves beside its text`() {
        compose.setContent {
            CorusTheme(darkTheme = false) {
                Row(Modifier.width(280.dp).testTag("row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MarqueeText("Ellisar", CorusFont.artistName, CorusColors.Secondary,
                        Modifier.weight(1f, fill = false).testTag("artist"), fillWidth = false)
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

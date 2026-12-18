package fm.corus.android.age

import android.app.Application
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextReplacement
import android.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import androidx.core.view.drawToBitmap
import fm.corus.android.ui.theme.CorusTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[34], application=Application::class, qualifiers="en-rUS-w390dp-h844dp-port-xhdpi")
class BirthdayCaretTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Test fun caretPrecedesEmptyHintAndFollowsEnteredDigits() {
        compose.setContent { CorusTheme(darkTheme = true) { BirthdayScreen({}, {}) } }
        val field = compose.onNode(hasSetTextAction())
        field.performClick()

        fun checkCaret(empty: Boolean) {
            compose.mainClock.advanceTimeBy(64)
            val bounds = field.fetchSemanticsNode().boundsInRoot
            compose.runOnIdle {
                val content = compose.activity.findViewById<android.view.View>(android.R.id.content)
                val bitmap = content.drawToBitmap()
                // Sample through the text baseline area, excluding the focus ring.
                val y = bounds.center.y.toInt()
                val columns = (bounds.left + bounds.width * .1f).toInt()..(bounds.right - bounds.width * .1f).toInt()
                val caret = columns.filter {
                    val pixel = bitmap.getPixel(it, y)
                    Color.blue(pixel) - Color.red(pixel) > 60
                }
                val text = columns.filter { Color.red(bitmap.getPixel(it, y)) > 120 }
                assertTrue("Expected a visible caret and text", caret.isNotEmpty() && text.isNotEmpty())
                if (empty) assertTrue("Caret must precede the hint", caret.last() < text.first())
                else assertTrue("Caret must follow the digits", caret.first() > text.last())
            }
        }

        checkCaret(empty = true)
        field.performTextReplacement("05")
        checkCaret(empty = false)
        field.performTextClearance()
        checkCaret(empty = true)
    }
}

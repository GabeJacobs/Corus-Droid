package fm.corus.android.age

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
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
@Config(sdk = [34], application = Application::class, qualifiers = "en-rUS")
class AgeGateScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun underageOnlyOffersExit() {
        var closed = false
        compose.setContent {
            CorusTheme { AgeGateScreen { closed = true } }
        }
        compose.onNodeWithText("Corus is for ages 13 and up").assertIsDisplayed()
        compose.onNodeWithText("Open Google Play").assertDoesNotExist()
        compose.onNodeWithText("GOT IT").performClick()
        assertEquals(true, closed)
    }
}

package fm.corus.android.age

import android.app.Application
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import fm.corus.android.ui.theme.CorusTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "en-rUS")
class BirthdayFlowTest {
    @get:Rule val compose = createComposeRule()

    private fun show(required: Boolean = true) {
        compose.setContent {
            CorusTheme {
                BirthdayStep(required, "test", {}, {}) { Text("Profile") }
            }
        }
    }

    private val field get() = compose.onNode(hasSetTextAction())

    @Test fun numericEntryUsesOneFieldAndKeyboardDone() {
        show()
        compose.onNodeWithText("MM/DD/YYYY").assertIsDisplayed()
        field.performClick()
        field.performTextInput("02")
        field.performTextInput("29")
        field.performTextInput("2000")
        field.performImeAction()
        compose.onNodeWithText("Confirm").assertDoesNotExist()
        compose.onNodeWithText("Profile").assertIsDisplayed()
    }

    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @Test fun backspaceAtSecondSlashDeletesTheLastDigit() {
        show()
        field.performClick()
        field.performTextInput("0229")
        field.performKeyInput { pressKey(Key.Backspace) }
        field.performTextInput("82001")
        compose.onNodeWithText("CONTINUE").assertIsEnabled()
    }

    @Test fun onlyCompleteValidInputEnablesContinue() {
        show()
        val next = compose.onNodeWithText("CONTINUE")
        field.performTextReplacement("0229200")
        next.assertIsNotEnabled()
        field.performTextReplacement("02292000")
        next.assertIsEnabled()
        field.performTextClearance()
        next.assertIsNotEnabled()
        field.performTextReplacement("01/01/0000")
        next.assertIsNotEnabled()
    }

    @Test fun playAlreadyEstablishedEligibility() {
        show(false)
        compose.onNodeWithText("Profile").assertIsDisplayed()
        field.assertDoesNotExist()
    }

    @Test fun invalidThenValidDate() {
        show()
        compose.onNodeWithText("CONTINUE").assertIsNotEnabled()
        field.performTextReplacement("02292001")
        compose.onNodeWithText("Enter a valid date.").assertIsDisplayed()
        field.performTextReplacement("02/28/2001")
        compose.onNodeWithText("CONTINUE").performClick()
        compose.onNodeWithText("Confirm").assertDoesNotExist()
        compose.onNodeWithText("Profile").assertIsDisplayed()
    }

    @Test fun editTypoBeforeCooldownAndContinueDirectly() {
        show()
        val year = LocalDate.now().year - 9
        field.performTextReplacement("0212$year")
        compose.onNodeWithText("CONTINUE").performClick()
        compose.onNodeWithText("Is your birthday February 12, $year?").assertIsDisplayed()
        compose.onNodeWithText("GOT IT").assertDoesNotExist()
        compose.onNodeWithText("Edit birthday").performClick()
        compose.onNodeWithText("02/12/$year").assertIsDisplayed()
        field.performTextReplacement("02121998")
        compose.onNodeWithText("CONTINUE").performClick()
        compose.onNodeWithText("Confirm").assertDoesNotExist()
        compose.onNodeWithText("Profile").assertIsDisplayed()
    }

    @Test fun thirteenthBirthdaySkipsConfirmation() {
        show()
        val date = LocalDate.now().minusYears(13)
        field.performTextReplacement(date.format(java.time.format.DateTimeFormatter.ofPattern("MMddyyyy")))
        compose.onNodeWithText("CONTINUE").performClick()
        compose.onNodeWithText("Confirm").assertDoesNotExist()
        compose.onNodeWithText("Profile").assertIsDisplayed()
    }

    @Test fun childCannotReachProfile() {
        show()
        field.performTextReplacement("0212" + (LocalDate.now().year - 9))
        compose.onNodeWithText("CONTINUE").performClick()
        compose.onNodeWithText("Confirm").performClick()
        compose.onNodeWithText("GOT IT").assertIsDisplayed()
        compose.onNodeWithText("Profile").assertDoesNotExist()
        field.assertDoesNotExist()
    }
}

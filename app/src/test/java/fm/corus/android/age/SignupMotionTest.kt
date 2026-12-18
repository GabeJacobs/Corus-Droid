package fm.corus.android.age

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import fm.corus.android.ui.theme.CorusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "en-rUS")
class SignupMotionTest {
    @get:Rule val compose = createComposeRule()
    private val login = mutableStateOf(true)
    private var shown = 0
    private val birthday get() = compose.onNodeWithText("When’s your birthday?")

    private fun start() {
        compose.setContent {
            CorusTheme {
                BirthdayStep(
                    required = true, uid = if (login.value) null else "new",
                    onBack = { login.value = true }, onShown = { shown++ },
                    signingIn = login.value,
                    signIn = { Box(Modifier.fillMaxSize().background(Color.White).testTag("login")) },
                ) { Box(Modifier.fillMaxSize().background(Color.White).testTag("profile")) }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { login.value = false }
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(140)
        compose.waitForIdle()
        val loginX = compose.onNodeWithTag("login").fetchSemanticsNode().positionInRoot.x
        assertTrue("Sign-in x=$loginX, birthday x=${birthday.fetchSemanticsNode().positionInRoot.x}", loginX < 0f)
        val entering = birthday.fetchSemanticsNode().positionInRoot.x
        compose.mainClock.advanceTimeBy(450)
        assertTrue(entering > birthday.fetchSemanticsNode().positionInRoot.x)
        compose.onNodeWithTag("login").assertDoesNotExist()
        assertEquals(1, shown)
    }

    @Test fun backSlidesBirthdayOffToTheRight() {
        start()
        val origin = birthday.fetchSemanticsNode().positionInRoot.x
        compose.onNodeWithContentDescription("Back").performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(140)
        compose.waitForIdle()
        assertTrue(birthday.fetchSemanticsNode().positionInRoot.x > origin)
        val loginX = compose.onNodeWithTag("login").fetchSemanticsNode().positionInRoot.x
        assertTrue("Sign-in x=$loginX, birthday x=${birthday.fetchSemanticsNode().positionInRoot.x}", loginX < 0f)
        compose.mainClock.advanceTimeBy(450)
        birthday.assertDoesNotExist()
        compose.onNodeWithTag("login").assertIsDisplayed()
        assertEquals(1, shown)
    }

    @Test fun continuePushesProfileFromTheRight() {
        start()
        val origin = birthday.fetchSemanticsNode().positionInRoot.x
        compose.onNode(hasSetTextAction()).performTextReplacement("05211998")
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("CONTINUE").performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(140)
        compose.waitForIdle()
        assertTrue(compose.onNodeWithTag("profile").fetchSemanticsNode().positionInRoot.x > 0f)
        assertTrue(birthday.fetchSemanticsNode().positionInRoot.x < origin)
        compose.mainClock.advanceTimeBy(450)
        birthday.assertDoesNotExist()
        compose.onNodeWithTag("profile").assertIsDisplayed()
        assertEquals(1, shown)
    }
}

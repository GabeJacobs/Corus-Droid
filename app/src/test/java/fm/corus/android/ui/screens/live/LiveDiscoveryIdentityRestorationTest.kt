package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiveDiscoveryIdentityRestorationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun profileRoundTripKeepsTheVisibleDJIdentityAndThenContinuesRotating() {
        compose.mainClock.autoAdvance = false
        val restoration = StateRestorationTester(compose)
        val rotating = mutableStateOf(true)
        restoration.setContent {
            Text(if (rememberLiveDiscoveryIdentity("trending", rotating.value)) "DJ names" else "Room title")
        }
        compose.mainClock.advanceTimeBy(4600)
        compose.onNodeWithText("DJ names").assertIsDisplayed()
        compose.runOnIdle { rotating.value = false }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("DJ names").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("DJ names").assertIsDisplayed()
        compose.runOnIdle { rotating.value = true }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("DJ names").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(4600)
        compose.onNodeWithText("Room title").assertIsDisplayed()
    }
}

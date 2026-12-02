package fm.corus.android.ui.screens.feed

import android.app.Application
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class FeedChromeRestorationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun returningToScrolledFeedPreservesHeaderAndContentInset() {
        val restoration = StateRestorationTester(compose)
        lateinit var chrome: FeedChromeCollapse
        restoration.setContent {
            chrome = rememberSaveable(saver = FeedChromeCollapse.Saver) { FeedChromeCollapse() }
        }
        compose.runOnIdle {
            chrome.recordMeasuredHeight(280f)
            chrome.applyFingerDelta(90f)
            chrome.hideCompletely(animated = false)
        }
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle {
            assertEquals(280f, chrome.heightPx)
            assertEquals(280f, chrome.hiddenPx)
            assertEquals(280f, chrome.contentPadPx(222f))
            // Scrolling back reveals chrome naturally after restoration.
            chrome.applyFingerDelta(-30f)
            assertEquals(250f, chrome.hiddenPx)
        }
    }

    @Test fun openHeaderRestoresMeasuredInsetWithoutAnEstimateJump() {
        val restoration = StateRestorationTester(compose)
        lateinit var chrome: FeedChromeCollapse
        restoration.setContent {
            chrome = rememberSaveable(saver = FeedChromeCollapse.Saver) { FeedChromeCollapse() }
        }
        compose.runOnIdle { chrome.recordMeasuredHeight(280f) }
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle {
            assertEquals(0f, chrome.hiddenPx)
            assertEquals(280f, chrome.contentPadPx(222f))
        }
    }
}

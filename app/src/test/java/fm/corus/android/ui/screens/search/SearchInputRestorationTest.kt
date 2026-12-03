package fm.corus.android.ui.screens.search

import android.app.Application
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SearchInputRestorationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun openingARecentUserThenReturningKeepsRecentWithoutReopeningKeyboard() {
        val restoration = StateRestorationTester(compose)
        lateinit var input: SearchInputState
        restoration.setContent {
            input = rememberSaveable(saver = SearchInputState.Saver) { SearchInputState() }
        }
        compose.runOnIdle {
            input.focusChanged(true)
            input.dismissInput()
            input.focusChanged(false)
            assertTrue(input.showingRecents)
            assertFalse(input.focused)
        }
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle {
            assertTrue(input.showingRecents)
            assertFalse(input.focused)
        }
    }

    @Test fun explicitlyClosingRecentReturnsToBrowseAndStaysClosedAfterRestoration() {
        val restoration = StateRestorationTester(compose)
        lateinit var input: SearchInputState
        restoration.setContent {
            input = rememberSaveable(saver = SearchInputState.Saver) { SearchInputState() }
        }
        compose.runOnIdle {
            input.focusChanged(true)
            input.dismissRecents()
        }
        restoration.emulateSavedInstanceStateRestore()
        compose.runOnIdle {
            assertFalse(input.showingRecents)
            assertFalse(input.focused)
        }
    }
}

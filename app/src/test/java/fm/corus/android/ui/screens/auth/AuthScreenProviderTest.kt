package fm.corus.android.ui.screens.auth

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.junit4.createComposeRule
import fm.corus.android.R
import fm.corus.android.domain.HapticManager
import fm.corus.android.service.AnalyticsService
import fm.corus.android.ui.LocalHapticManager
import fm.corus.android.ui.theme.CorusTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AuthScreenProviderTest {
    @get:Rule val compose = createComposeRule()
    private val busy = MutableStateFlow<String?>(null)
    private val finishing = mutableStateOf(false)

    private fun show(provider: String?) {
        busy.value = provider
        val analytics = AnalyticsService(mock())
        val vm = mock<AuthViewModel> {
            on { isLoading } doReturn MutableStateFlow(false)
            on { busyProvider } doReturn busy
            on { error } doReturn MutableStateFlow<String?>(null)
            on { verificationSent } doReturn MutableStateFlow(false)
            on { analyticsService } doReturn analytics
        }
        compose.setContent {
            CorusTheme {
                CompositionLocalProvider(LocalHapticManager provides mock<HapticManager>()) {
                    AuthScreen(vm, finishingSignIn = finishing.value)
                }
            }
        }
    }

    private val indicator get() = compose.onNodeWithText(
        RuntimeEnvironment.getApplication().getString(R.string.auth_signing_in), useUnmergedTree = true,
    )

    private fun verifyHandoff(provider: String) {
        show(provider)
        val initial = indicator.fetchSemanticsNode().boundsInRoot
        compose.runOnIdle {
            finishing.value = true
            busy.value = null
        }
        assertEquals(initial, indicator.fetchSemanticsNode().boundsInRoot)
        compose.runOnIdle { finishing.value = false }
        indicator.assertDoesNotExist()
    }

    @Test fun googleHandoffKeepsIndicatorInButton() = verifyHandoff("google")
    @Test fun appleHandoffKeepsIndicatorInButton() = verifyHandoff("apple")
    @Test fun noProviderDoesNotAddFloatingIndicator() {
        finishing.value = true
        show(null)
        indicator.assertDoesNotExist()
    }
}

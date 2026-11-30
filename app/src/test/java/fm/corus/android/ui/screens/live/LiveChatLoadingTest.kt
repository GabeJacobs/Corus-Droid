package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiveChatLoadingTest {
    @get:Rule val compose = createComposeRule()

    @Test fun emptyPromptWaitsForServerConfirmation() {
        val state = mutableStateOf(LiveUiState())
        val vm = mock<LiveViewModel> {
            on { blockedAuthors } doReturn MutableStateFlow(emptySet())
            on { blockedAuthorsReady } doReturn MutableStateFlow(true)
        }
        compose.setContent {
            RoomChat(emptyList(), state.value, vm, 0, {}, { _, _ -> }, Modifier)
        }
        compose.onNodeWithText("Be the first to comment").assertDoesNotExist()
        compose.runOnIdle { state.value = state.value.copy(hasLoadedMessages = true) }
        compose.onNodeWithText("Be the first to comment").assertIsDisplayed()
    }
}

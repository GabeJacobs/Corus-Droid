package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import fm.corus.android.ui.theme.CorusTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w360dp-h800dp")
class LiveRoomInfoKeyboardTest {
    @get:Rule val compose = createComposeRule()

    @Test fun setupEditorHidesImageControlsAndSavesRoomDetails() {
        assertTextOnlyEditorSavesRoomDetails(imageURL = null)
    }

    @Test fun hostEditorHidesImageControlsForRoomsWithArtwork() {
        assertTextOnlyEditorSavesRoomDetails(imageURL = "https://example.invalid/room.jpg")
    }

    private fun assertTextOnlyEditorSavesRoomDetails(imageURL: String?) {
        var savedDetails: Pair<String, String>? = null
        var dismissals = 0
        compose.setContent {
            CorusTheme(darkTheme = false) {
                LiveRoomInfoSheet(
                    initialTitle = "", initialDescription = "",
                    fallbackTitle = "", editable = true,
                    onDismiss = { dismissals++ },
                    imageURL = imageURL,
                    onSave = { title, description -> savedDetails = title to description },
                )
            }
        }

        compose.onNodeWithText("Room image").assertDoesNotExist()
        compose.onNodeWithText("Choose image").assertDoesNotExist()
        compose.onNode(hasSetTextAction() and hasContentDescription("Room name"))
            .performTextReplacement("After hours")
        compose.onNode(hasSetTextAction() and hasContentDescription("Description"))
            .performTextReplacement("Deep cuts welcome.")
        compose.onNodeWithText("Save changes").performClick()
        compose.runOnIdle {
            assertEquals("After hours" to "Deep cuts welcome.", savedDetails)
            assertEquals(1, dismissals)
        }
    }

    @Test fun keyboardDoneClearsFieldFocusAndKeepsRoomDraftOpen() {
        InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
        var saves = 0
        var dismissals = 0
        compose.setContent {
            CorusTheme(darkTheme = false) {
                LiveRoomInfoSheet(
                    initialTitle = "Room", initialDescription = "",
                    fallbackTitle = "gabe", editable = true,
                    onDismiss = { dismissals++ },
                    onSave = { _, _ -> saves++ },
                )
            }
        }
        compose.onNode(hasSetTextAction() and hasText("Room"))
            .performTouchInput { click() }
            .performTextReplacement("testing")
        compose.onNode(hasSetTextAction() and hasText("testing")).assertIsFocused().performImeAction()
        compose.runOnIdle {
            assertEquals(0, saves)
            assertEquals(0, dismissals)
        }
        compose.onNode(hasSetTextAction() and hasText("testing")).assertIsNotFocused()
    }
}

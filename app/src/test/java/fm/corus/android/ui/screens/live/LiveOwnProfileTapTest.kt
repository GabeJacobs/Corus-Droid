package fm.corus.android.ui.screens.live

import android.app.Application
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
@Config(application = Application::class, sdk = [35])
class LiveOwnProfileTapTest {
    @get:Rule val compose = createComposeRule()

    @Test fun hostCanOpenOwnProfileAndAnotherDJ() {
        val opened = mutableListOf<String>()
        val room = LiveRoom("room", mapOf(
            "hostId" to "self", "hostUsername" to "gabe",
            "djs" to listOf(mapOf("uid" to "guest", "username" to "guestdj")),
        ))
        compose.setContent {
            CorusTheme(darkTheme = false) {
                RoomLineup(room, emptyMap(), emptySet(), opened::add)
            }
        }
        compose.onNodeWithText("gabe").performClick()
        compose.runOnIdle { assertEquals(listOf("self"), opened) }
        compose.onNodeWithText("guestdj").performClick()
        compose.runOnIdle { assertEquals(listOf("self", "guest"), opened) }
    }
}

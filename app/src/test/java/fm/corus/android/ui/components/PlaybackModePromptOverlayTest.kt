package fm.corus.android.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import fm.corus.android.data.model.MusicService
import fm.corus.android.domain.SpotifyFtuePromptKind
import fm.corus.android.localization.CorusStrings
import fm.corus.android.ui.theme.CorusTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@OptIn(ExperimentalMaterial3Api::class)
class PlaybackModePromptOverlayTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `play from a sheet presents connection choice in its own window`() {
        val host = PromptOverlayHostState()
        var connections = 0
        var secondaryChoices = 0
        var connectLabel = ""
        compose.setContent {
            CorusTheme(darkTheme = false) {
                var showPrompt by remember { mutableStateOf(false) }
                connectLabel = LocalContext.current.getString(CorusStrings.playback_mode_prompt_link_spotify)
                CompositionLocalProvider(LocalPromptOverlayHost provides host) {
                    Box {
                        CorusModalBottomSheet(onDismissRequest = {}) {
                            Button(onClick = { showPrompt = true }) { Text("Play setlist") }
                        }
                        if (showPrompt) {
                            PlaybackModePromptOverlay(
                                kind = SpotifyFtuePromptKind.LINK_SPOTIFY,
                                musicService = MusicService.SPOTIFY,
                                onSecondary = { secondaryChoices++; showPrompt = false },
                                onConnect = { connections++; showPrompt = false },
                            )
                        }
                        PromptOverlayHost(host)
                    }
                }
            }
        }
        compose.onNodeWithText("Play setlist").performClick()
        compose.onNode(hasText(connectLabel) and hasAnyAncestor(isDialog()))
            .assertIsDisplayed().performClick()
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(1, connections)
            assertEquals(0, secondaryChoices)
            assertNull(host.request)
        }
        compose.onNodeWithText("Play setlist").assertIsDisplayed()
    }
}

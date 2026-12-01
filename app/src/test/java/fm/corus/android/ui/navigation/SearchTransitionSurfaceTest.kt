package fm.corus.android.ui.navigation

import android.app.Application
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class SearchTransitionSurfaceTest {
    @get:Rule val compose = createComposeRule()

    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.STARTED }
        override val lifecycle: Lifecycle get() = registry
    }

    @Test fun cachedFrameDefersLiveContentUntilBackHasFinished() {
        val owner = Owner()
        val frame = SearchTransitionFrame().apply { image = ImageBitmap(4, 4) }
        compose.setContent {
            val configuration = LocalConfiguration.current
            frame.configuration = Triple(configuration.screenWidthDp, configuration.screenHeightDp, configuration.uiMode)
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                SearchTransitionSurface(frame) { Text("Live Search") }
            }
        }
        compose.onNodeWithText("Live Search").assertDoesNotExist()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.onNodeWithText("Live Search").assertIsDisplayed()
        org.junit.Assert.assertNull(frame.image)
    }

    @Test fun restoredRouteWithoutAFrameRendersLiveContent() {
        val owner = Owner()
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                SearchTransitionSurface(SearchTransitionFrame()) { Text("Live Search") }
            }
        }
        compose.onNodeWithText("Live Search").assertIsDisplayed()
    }

    @Test fun changedWindowConfigurationDiscardsTheOldFrame() {
        val owner = Owner()
        val frame = SearchTransitionFrame().apply { image = ImageBitmap(4, 4) }
        compose.setContent {
            val configuration = LocalConfiguration.current
            frame.configuration = Triple(configuration.screenWidthDp + 1, configuration.screenHeightDp, configuration.uiMode)
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                SearchTransitionSurface(frame) { Text("Live Search") }
            }
        }
        compose.onNodeWithText("Live Search").assertIsDisplayed()
    }
}

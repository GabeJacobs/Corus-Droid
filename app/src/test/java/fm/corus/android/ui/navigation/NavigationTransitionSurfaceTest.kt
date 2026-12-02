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
class NavigationTransitionSurfaceTest {
    @get:Rule val compose = createComposeRule()

    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.STARTED }
        override val lifecycle: Lifecycle get() = registry
    }

    @Test fun openingMoreRoutesEvictsTheOldestSnapshot() {
        val oldest = NavigationTransitionFrame().apply { image = ImageBitmap(4, 4) }
        val middle = NavigationTransitionFrame().apply { image = ImageBitmap(4, 4) }
        val newest = NavigationTransitionFrame().apply { image = ImageBitmap(4, 4) }
        org.junit.Assert.assertNull(oldest.image)
        org.junit.Assert.assertNotNull(middle.image)
        org.junit.Assert.assertNotNull(newest.image)
        middle.image = null
        newest.image = null
    }

    @Test fun removingTheRouteReleasesItsSnapshot() {
        val store = androidx.lifecycle.ViewModelStore()
        val frame = NavigationTransitionFrame().apply { image = ImageBitmap(4, 4) }
        store.put("navigation-frame", frame)
        store.clear()
        org.junit.Assert.assertNull(frame.image)
    }

    @Test fun cachedFrameDefersLiveContentUntilBackHasFinished() {
        val owner = Owner()
        val frame = NavigationTransitionFrame().apply { image = ImageBitmap(4, 4) }
        compose.setContent {
            val configuration = LocalConfiguration.current
            frame.configuration = Triple(configuration.screenWidthDp, configuration.screenHeightDp, configuration.uiMode)
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                NavigationTransitionSurface(frame) { Text("Live Search") }
            }
        }
        compose.onNodeWithText("Live Search").assertDoesNotExist()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.onNodeWithText("Live Search").assertIsDisplayed()
        org.junit.Assert.assertNull(frame.image)
    }

    @Test fun restoredFeedSkipsCachedArtworkRevealAfterBack() {
        val owner = Owner()
        val frame = NavigationTransitionFrame().apply { image = ImageBitmap(4, 4) }
        var skipsReveal = false
        compose.setContent {
            val configuration = LocalConfiguration.current
            frame.configuration = Triple(configuration.screenWidthDp, configuration.screenHeightDp, configuration.uiMode)
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                NavigationTransitionSurface(frame, awaitContentDraw = true) {
                    skipsReveal = fm.corus.android.ui.components.LocalSkipImageRevealWhenCached.current
                    Text("Live Feed")
                }
            }
        }
        compose.onNodeWithText("Live Feed").assertDoesNotExist()
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.onNodeWithText("Live Feed").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(64)
        compose.runOnIdle { org.junit.Assert.assertTrue(skipsReveal) }
    }

    @Test fun restoredRouteWithoutAFrameRendersLiveContent() {
        val owner = Owner()
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                NavigationTransitionSurface(NavigationTransitionFrame()) { Text("Live Search") }
            }
        }
        compose.onNodeWithText("Live Search").assertIsDisplayed()
    }

    @Test fun changedWindowConfigurationDiscardsTheOldFrame() {
        val owner = Owner()
        val frame = NavigationTransitionFrame().apply { image = ImageBitmap(4, 4) }
        compose.setContent {
            val configuration = LocalConfiguration.current
            frame.configuration = Triple(configuration.screenWidthDp + 1, configuration.screenHeightDp, configuration.uiMode)
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                NavigationTransitionSurface(frame) { Text("Live Search") }
            }
        }
        compose.onNodeWithText("Live Search").assertIsDisplayed()
    }
}

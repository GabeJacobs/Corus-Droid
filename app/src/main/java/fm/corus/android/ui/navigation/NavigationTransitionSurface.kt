package fm.corus.android.ui.navigation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.components.LocalSkipImageRevealWhenCached
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal class NavigationTransitionFrame : ViewModel() {
    var image: ImageBitmap? = null
        set(value) {
            field = value
            NavigationTransitionCache.update(this, value != null)
        }
    var configuration: Triple<Int, Int, Int>? = null

    override fun onCleared() { image = null }
}

/** Bound snapshots across all tab stacks and nested profiles, not just per route. */
private object NavigationTransitionCache {
    private const val MAX_FRAMES = 2
    private val frames = linkedSetOf<NavigationTransitionFrame>()

    fun update(frame: NavigationTransitionFrame, retained: Boolean) {
        frames.remove(frame)
        if (retained) frames.add(frame)
        while (frames.size > MAX_FRAMES) {
            // The setter also unregisters the evicted frame. Its route falls
            // back to normal live rendering if the user navigates back to it.
            frames.first().image = null
        }
    }
}

/** Keeps the normal NavHost slide from waiting for heavy root screens to rebuild. */
@Composable
internal fun NavigationTransitionSurface(
    frame: NavigationTransitionFrame = viewModel(),
    awaitContentDraw: Boolean = false,
    content: @Composable () -> Unit,
) {
    val configuration = LocalConfiguration.current.let { Triple(it.screenWidthDp, it.screenHeightDp, it.uiMode) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state by lifecycle.currentStateAsState()
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf(frame.image.takeIf { frame.configuration == configuration }) }
    var showContent by remember { mutableStateOf(preview == null || state.isAtLeast(Lifecycle.State.RESUMED)) }

    var contentDrawn by remember { mutableStateOf(false) }
    val restoringFrame = remember { preview != null }

    LaunchedEffect(state) {
        if (state.isAtLeast(Lifecycle.State.RESUMED)) {
            showContent = true
            if (!awaitContentDraw) preview = null
            frame.image = null
        }
    }
    LaunchedEffect(contentDrawn) {
        if (contentDrawn && awaitContentDraw) {
            // Keep the opaque preview through the first real draw. Measurement
            // callbacks (including Feed chrome height) can schedule another layout.
            withFrameNanos { }
            preview = null
        }
    }
    val canCapture by rememberUpdatedState(preview == null)
    DisposableEffect(lifecycle, layer, configuration) {
        val observer = LifecycleEventObserver { _, event ->
            // Capture while the outgoing root entry is still composed. The entry's
            // ViewModel retains one frame after NavHost disposes its UI, until Back.
            if (event == Lifecycle.Event.ON_PAUSE && canCapture && layer.size.width > 0 && layer.size.height > 0) {
                scope.launch {
                    try {
                        frame.image = layer.toImageBitmap()
                        frame.configuration = configuration
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        frame.image = null // Fall back to rendering the live screen.
                    }
                }
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val background = CorusColors.Background
    Box(Modifier.fillMaxSize().background(background)) {
        if (showContent) {
            CompositionLocalProvider(
                LocalSkipImageRevealWhenCached provides (awaitContentDraw && restoringFrame),
            ) {
                Box(Modifier.fillMaxSize().drawWithContent {
                    layer.record {
                        // This frame is later drawn over the live Feed. Its own
                        // background must be opaque, or translucent room pills
                        // are blended twice during the first-draw handoff.
                        drawRect(background)
                        this@drawWithContent.drawContent()
                    }
                    drawLayer(layer)
                    if (!contentDrawn) contentDrawn = true
                }) { content() }
            }
        }
        preview?.let { image ->
            Image(image, contentDescription = null, modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.None, alignment = Alignment.TopStart)
        }
    }
}

package fm.corus.android.ui.navigation

import androidx.compose.foundation.Image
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

internal class SearchTransitionFrame : ViewModel() {
    var image: ImageBitmap? = null
    var configuration: Triple<Int, Int, Int>? = null

    override fun onCleared() { image = null }
}

/** Keeps the normal NavHost slide from waiting for Search's browse trees to rebuild. */
@Composable
internal fun SearchTransitionSurface(frame: SearchTransitionFrame = viewModel(), content: @Composable () -> Unit) {
    val configuration = LocalConfiguration.current.let { Triple(it.screenWidthDp, it.screenHeightDp, it.uiMode) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state by lifecycle.currentStateAsState()
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    var preview by remember { mutableStateOf(frame.image.takeIf { frame.configuration == configuration }) }
    var showContent by remember { mutableStateOf(preview == null || state.isAtLeast(Lifecycle.State.RESUMED)) }

    LaunchedEffect(state) {
        if (state.isAtLeast(Lifecycle.State.RESUMED)) {
            showContent = true
            preview = null
            frame.image = null
        }
    }
    DisposableEffect(lifecycle, layer, configuration) {
        val observer = LifecycleEventObserver { _, event ->
            // Capture while the outgoing Search entry is still composed. The entry's
            // ViewModel retains one frame after NavHost disposes its UI, until Back.
            if (event == Lifecycle.Event.ON_PAUSE && layer.size.width > 0 && layer.size.height > 0) {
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

    val image = preview
    if (!showContent && image != null) {
        Image(image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.None, alignment = Alignment.TopStart)
    } else {
        Box(Modifier.fillMaxSize().drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
        }) { content() }
    }
}

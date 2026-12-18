package fm.corus.android.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusSpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.atomic.AtomicLong

/**
 * Global toast manager. Call `ToastManager.show("message")` from anywhere.
 *
 * For long-running operations, use [showLoading] to display a spinner toast
 * immediately, then call [update] on completion or [dismiss] on error.
 */
object ToastManager {
    sealed class Event {
        abstract val id: Long
        data class Show(override val id: Long, val text: String, val isLoading: Boolean, val durationMs: Long = 2000, val success: Boolean = false) : Event()
        data class Update(override val id: Long, val text: String, val success: Boolean) : Event()
        data class Dismiss(override val id: Long) : Event()
    }

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 8)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    private val nextId = AtomicLong(0)

    fun show(message: String, durationMs: Long = 2000): Long {
        val id = nextId.incrementAndGet()
        _events.tryEmit(Event.Show(id, message, isLoading = false, durationMs = durationMs))
        return id
    }

    fun success(message: String, durationMs: Long = 2000): Long {
        val id = nextId.incrementAndGet()
        _events.tryEmit(Event.Show(id, message, isLoading = false, durationMs = durationMs, success = true))
        return id
    }

    fun showLoading(message: String): Long {
        val id = nextId.incrementAndGet()
        _events.tryEmit(Event.Show(id, message, isLoading = true))
        return id
    }

    fun update(id: Long, message: String, success: Boolean = false) {
        _events.tryEmit(Event.Update(id, message, success))
    }

    fun dismiss(id: Long) {
        _events.tryEmit(Event.Dismiss(id))
    }
}

private data class DisplayedToast(val id: Long, val text: String, val isLoading: Boolean, val durationMs: Long = 2000, val success: Boolean = false)

/**
 * Host for [ToastManager] messages. Uses a [Popup] so the capsule renders above
 * the expanding player / tab bar (and remains visible after bottom sheets close),
 * matching iOS's confirmation toasts.
 */
@Composable
fun ToastHost(
    modifier: Modifier = Modifier,
) {
    var current by remember { mutableStateOf<DisplayedToast?>(null) }

    LaunchedEffect(Unit) {
        ToastManager.events.collect { event ->
            when (event) {
                is ToastManager.Event.Show -> {
                    current = DisplayedToast(event.id, event.text, event.isLoading, event.durationMs, event.success)
                }
                is ToastManager.Event.Update -> {
                    if (current?.id == event.id) {
                        current = DisplayedToast(event.id, event.text, isLoading = false, success = event.success)
                    }
                }
                is ToastManager.Event.Dismiss -> {
                    if (current?.id == event.id) current = null
                }
            }
        }
    }

    LaunchedEffect(current) {
        val shown = current ?: return@LaunchedEffect
        if (!shown.isLoading) {
            delay(shown.durationMs)
            if (current == shown) current = null
        }
    }

    // Start hidden even on the first popup and keep it mounted through fade-out.
    val state = remember { MutableTransitionState<DisplayedToast?>(null) }
    state.targetState = current
    val transition = rememberTransition(state, label = "Toast")
    Box(modifier = modifier.fillMaxSize()) {
        if (current != null || !state.isIdle || state.currentState != null) {
            Popup(
                alignment = Alignment.TopCenter,
                properties = PopupProperties(
                    focusable = false,
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false,
                ),
            ) {
                transition.AnimatedContent(
                    contentAlignment = Alignment.TopCenter,
                    transitionSpec = {
                        val enter = if (targetState?.success == true) fadeIn(tween(200))
                            else fadeIn() + slideInVertically { -it / 2 }
                        val exit = if (initialState?.success == true) fadeOut(tween(200))
                            else fadeOut() + slideOutVertically { -it / 2 }
                        (enter togetherWith exit).using(null)
                    },
                ) { toast ->
                    if (toast == null) return@AnimatedContent
                    val shape = RoundedCornerShape(50)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(CorusSpacing.sm),
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .padding(top = 72.dp)
                            .shadow(8.dp, shape)
                            .clip(shape)
                            .background(CorusColors.CardBackground.copy(alpha = if (toast.success) 0.96f else 1f))
                            .border(1.dp, CorusColors.Divider, shape)
                            .padding(horizontal = CorusSpacing.xl, vertical = if (toast.success) 11.dp else CorusSpacing.md),
                    ) {
                        if (toast.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = CorusColors.Accent,
                            )
                        } else if (toast.success) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = CorusColors.Accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            text = toast.text,
                            style = CorusFont.bodyMedium,
                            color = CorusColors.Text,
                        )
                    }
                }
            }
        }
    }
}

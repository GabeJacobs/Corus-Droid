package fm.corus.android.ui.screens.live

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import fm.corus.android.ui.theme.CorusColors

@Composable
internal fun LiveChatScrollIndicator(list: LazyListState, modifier: Modifier) {
    val scrolling = list.isScrollInProgress
    val opacity by animateFloatAsState(
        targetValue = if (scrolling) 1f else 0f,
        animationSpec = if (scrolling) tween(70) else tween(220, delayMillis = 350),
        label = "Live chat scrollbar",
    )
    val color = CorusColors.Secondary
    // Read layout and animation values during drawing. This overlay never
    // measures the messages, changes their padding or handles gestures.
    Canvas(modifier) {
        if (opacity <= 0f) return@Canvas
        val inset = 2.dp.toPx()
        val width = 3.dp.toPx()
        val track = size.height - 2 * inset
        val thumb = list.chatScrollThumb(track, 24.dp.toPx()) ?: return@Canvas
        val left = if (layoutDirection == LayoutDirection.Ltr) size.width - inset - width else inset
        drawRoundRect(
            color = color,
            alpha = opacity * .85f,
            topLeft = Offset(left, inset + thumb.top),
            size = Size(width, thumb.height),
            cornerRadius = CornerRadius(width / 2),
        )
    }
}

internal data class ChatScrollThumb(val top: Float, val height: Float)

internal fun LazyListState.chatScrollThumb(track: Float, minimum: Float): ChatScrollThumb? {
    if (track <= minimum || (!canScrollForward && !canScrollBackward)) return null
    val layout = layoutInfo
    val first = layout.visibleItemsInfo.firstOrNull() ?: return null
    val last = layout.visibleItemsInfo.last()
    // Row heights vary. Interpolate the two clipped rows in item units
    // instead of extrapolating a pixel height for all unloaded rows.
    val start = first.index + ((layout.viewportStartOffset - first.offset).toFloat() /
        (first.size + layout.mainAxisItemSpacing).coerceAtLeast(1)).coerceIn(0f, 1f)
    val end = last.index + ((layout.viewportEndOffset - last.offset).toFloat() /
        (last.size + layout.mainAxisItemSpacing).coerceAtLeast(1)).coerceIn(0f, 1f)
    val visible = (end - start).coerceIn(0f, layout.totalItemsCount.toFloat())
    val height = (track * visible / layout.totalItemsCount).coerceAtLeast(minimum)
    // Reverse layout puts item zero at the bottom and history at the top.
    val progress = when {
        !canScrollBackward -> 0f
        !canScrollForward -> 1f
        else -> (start / (layout.totalItemsCount - visible).coerceAtLeast(.001f)).coerceIn(0f, 1f)
    }
    return ChatScrollThumb((1f - progress) * (track - height), height)
}

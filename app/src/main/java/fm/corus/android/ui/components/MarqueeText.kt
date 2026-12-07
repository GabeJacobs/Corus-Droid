package fm.corus.android.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Single-line text that auto-scrolls horizontally (ping-pong: scroll to the end,
 * pause, scroll back, pause, repeat) when it overflows the available width, and
 * renders normally with tail truncation when it fits. Honors the system
 * Reduce-Motion / animations-disabled setting.
 *
 * Mirrors the iOS [MarqueeText] component used in the now-playing player.
 */
@Composable
fun MarqueeText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
    pointsPerSecond: Float = 18f,
    endpointPauseMs: Long = 2_500L,
    fadeWidth: Dp = 2.dp,
    fillWidth: Boolean = true,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val reduceMotion = isSystemReduceMotionEnabled()

    val textWidthPx = textMeasurer.measure(
        text = text,
        style = style,
        softWrap = false,
    ).size.width
    val fadePx = with(density) { fadeWidth.toPx() }

    BoxWithConstraints(
        modifier = modifier.then(if (fillWidth) Modifier.fillMaxWidth() else Modifier),
    ) {
        val containerWidthPx = constraints.maxWidth
        if (!reduceMotion && containerWidthPx > 0 && textWidthPx > containerWidthPx) {
            // Start at the leading fade on the first layout, including on song changes.
            val startOffset = fadePx
            val endOffset = -(textWidthPx - containerWidthPx + fadePx)
            val travel = startOffset - endOffset
            val durationMs = (travel / pointsPerSecond * 1000f).roundToInt().coerceAtLeast(1)
            val offset = remember(text, startOffset, endOffset, durationMs, endpointPauseMs) {
                Animatable(startOffset)
            }

            LaunchedEffect(offset) {
                val animation = tween<Float>(durationMillis = durationMs, easing = LinearEasing)
                delay(endpointPauseMs)
                while (true) {
                    offset.animateTo(endOffset, animation)
                    delay(endpointPauseMs)
                    offset.animateTo(startOffset, animation)
                    delay(endpointPauseMs)
                }
            }

            Box(Modifier.marqueeEdgeFade(fadePx)) {
                Text(
                    text = text,
                    style = style,
                    color = color,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier.offset { IntOffset(offset.value.roundToInt(), 0) },
                )
            }
        } else {
            Text(
                text = text,
                style = style,
                color = color,
                textAlign = textAlign,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (textAlign != null) Modifier.fillMaxWidth() else Modifier,
            )
        }
    }
}

private fun Modifier.marqueeEdgeFade(fadePx: Float): Modifier {
    if (fadePx <= 0f) return this

    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val w = size.width
            if (w <= 0f) return@drawWithContent
            val leadingFraction = (fadePx / w).coerceIn(0f, 0.5f)
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to Color.Transparent,
                    leadingFraction to Color.Black,
                    (1f - leadingFraction) to Color.Black,
                    1f to Color.Transparent,
                ),
                blendMode = BlendMode.DstIn,
            )
        }
}

@Composable
private fun isSystemReduceMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

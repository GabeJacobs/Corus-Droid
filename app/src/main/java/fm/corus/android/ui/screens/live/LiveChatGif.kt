package fm.corus.android.ui.screens.live

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import fm.corus.android.data.model.KlipyGif

internal fun liveGifRatio(value: Any?): Double? = (value as? Number)?.toDouble()
    ?.takeIf { it.isFinite() && it in 0.05..20.0 }

internal val KlipyGif.liveAspectRatio: Double?
    get() = if (thumbnailWidth > 0 && thumbnailHeight > 0)
        liveGifRatio(thumbnailWidth.toDouble() / thumbnailHeight) else null

/** Reserve the image's own frame before loading, without letterboxing. */
@Composable
internal fun LiveChatGif(
    url: String,
    aspectRatio: Double?,
    contentDescription: String?,
    maxWidth: Dp = 170.dp,
    maxHeight: Dp = 170.dp,
) {
    // Messages from older clients may lack the hint. Recover their proportions
    // from the decoded image; new messages never resize when decoding completes.
    var decodedRatio by remember(url) { mutableStateOf<Double?>(null) }
    val ratio = liveGifRatio(aspectRatio) ?: decodedRatio ?: 1.0
    val width = minOf(maxWidth.value.toDouble(), maxHeight.value * ratio)
    AsyncImage(
        model = url,
        contentDescription = contentDescription,
        modifier = Modifier.size(width.toFloat().dp, (width / ratio).toFloat().dp)
            .clip(RoundedCornerShape(9.dp)),
        onSuccess = { result ->
            val size = result.painter.intrinsicSize
            if (size.width > 0 && size.height > 0) decodedRatio = liveGifRatio(size.width.toDouble() / size.height)
        },
    )
}

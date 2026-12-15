package fm.corus.android.ui.screens.live

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.sp
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fm.corus.android.localization.CorusStrings as S

internal fun showCrop(src:Bitmap,zoom:Float,x:Float,y:Float):Bitmap {
    val scale=maxOf(1040f/src.width,344f/src.height)*zoom
    val w=src.width*scale
    val h=src.height*scale
    val left=(1040f-w)*x
    val top=(344f-h)*y
    return Bitmap.createBitmap(1040,344,Bitmap.Config.ARGB_8888).also {
        Canvas(it).drawBitmap(src,null,RectF(left,top,left+w,top+h),Paint(Paint.FILTER_BITMAP_FLAG))
    }
}

@Composable
internal fun ColumnScope.ShowCrop(
    src: Bitmap,
    preview: @Composable ColumnScope.(@Composable () -> Unit) -> Unit,
    apply: (Bitmap) -> Unit,
) {
    var zoom by remember(src) { mutableFloatStateOf(1f) }
    var x by remember(src) { mutableFloatStateOf(.5f) }
    var y by remember(src) { mutableFloatStateOf(.5f) }
    val bitmap = remember(src) { src.asImageBitmap() }
    // Paint both surfaces from the same transform. Only allocate the output bitmap on Done.
    val draw: @Composable (Modifier, Boolean) -> Unit = { modifier, guide ->
        Canvas(modifier.clip(RoundedCornerShape(if (guide) 12.dp else 0.dp)).background(Color.Black)) {
            val height = size.width * 86 / 260
            val top = (size.height - height) / 2
            val scale = maxOf(size.width / src.width, height / src.height) * zoom
            withTransform({
                translate((size.width - src.width * scale) * x, top + (height - src.height * scale) * y)
                scale(scale, scale, Offset.Zero)
            }) { drawImage(bitmap) }
            if (guide) {
                drawRect(Color.Black.copy(.55f), size = Size(size.width, top))
                drawRect(Color.Black.copy(.55f), Offset(0f, top + height), Size(size.width, top))
                val line = Color.White.copy(.9f)
                drawRect(line, Offset(0f, top), Size(size.width, height), style = Stroke(1.dp.toPx()))
                for (i in 1..2) {
                    val dx = size.width * i / 3
                    val dy = top + height * i / 3
                    drawLine(line, Offset(dx, top), Offset(dx, top + height), 1.dp.toPx())
                    drawLine(line, Offset(0f, dy), Offset(size.width, dy), 1.dp.toPx())
                }
            }
        }
    }
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        draw(Modifier.width(showCardWidth()).aspectRatio(1f).pointerInput(src) {
            detectTransformGestures { _, pan, change, _ ->
                zoom = (zoom * change).coerceIn(1f, 4f)
                val height = size.width * 86f / 260
                val scale = maxOf(size.width.toFloat() / src.width, height / src.height) * zoom
                val dx = src.width * scale - size.width
                val dy = src.height * scale - height
                x = if (dx < 1) .5f else (x - pan.x / dx).coerceIn(0f, 1f)
                y = if (dy < 1) .5f else (y - pan.y / dy).coerceIn(0f, 1f)
            }
        }, true)
        LiveText(stringResource(S.schedule_crop_hint), CorusFont.caption, CorusColors.Secondary)
        LiveText(stringResource(S.schedule_show_preview), CorusFont.songTitle.copy(fontSize = 15.sp), modifier = Modifier.width(showCardWidth()))
        preview { draw(Modifier.fillMaxSize(), false) }
    }
    LivePrimary(stringResource(S.common_done)) { apply(showCrop(src, zoom, x, y)) }
}

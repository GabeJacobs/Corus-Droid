package fm.corus.android.ui.screens.live

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Image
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
internal fun ShowCrop(src:Bitmap,busy:Boolean,cancel:()->Unit,apply:(Bitmap)->Unit) {
    var zoom by remember(src){mutableFloatStateOf(1f)}
    var x by remember(src){mutableFloatStateOf(.5f)}
    var y by remember(src){mutableFloatStateOf(.5f)}
    val preview=remember(src,zoom,x,y){showCrop(src,zoom,x,y)}
    Image(preview.asImageBitmap(),stringResource(S.schedule_crop_image),
        Modifier.fillMaxWidth().aspectRatio(260f/86).pointerInput(src){
            detectTransformGestures {_,pan,change,_->
                zoom=(zoom*change).coerceIn(1f,4f)
                val scale=maxOf(size.width.toFloat()/src.width,size.height.toFloat()/src.height)*zoom
                x=(x-pan.x/(src.width*scale-size.width).coerceAtLeast(1f)).coerceIn(0f,1f)
                y=(y-pan.y/(src.height*scale-size.height).coerceAtLeast(1f)).coerceIn(0f,1f)
            }
        })
    Text(stringResource(S.schedule_crop_hint))
    Slider(zoom,{zoom=it},valueRange=1f..4f)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        Button({apply(preview)},enabled=!busy){Text(stringResource(S.schedule_use_image))}
        TextButton(cancel,enabled=!busy){Text(stringResource(S.schedule_not_now))}
    }
}

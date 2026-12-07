package fm.corus.android.ui.screens.live

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.exifinterface.media.ExifInterface
import com.valentinilk.shimmer.shimmer
import fm.corus.android.R
import fm.corus.android.localization.CorusStrings
import fm.corus.android.ui.components.anchoredZoom
import fm.corus.android.ui.components.clampPhotoOffset
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusSystemBars
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

internal data class LiveChatPhoto(val data: String, val width: Int, val height: Int)

internal suspend fun prepareLiveChatPhoto(context: Context, uri: Uri): LiveChatPhoto = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val bitmap = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            val (width, height) = info.size.let { it.width to it.height }
            val scale = (1280.0 / maxOf(width, height)).coerceAtMost(1.0)
            decoder.setTargetSize((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        require(bounds.outWidth > 0 && bounds.outHeight > 0)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1280) sample *= 2
        val image = requireNotNull(resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        })
        val orientation = resolver.openInputStream(uri)?.use {
            runCatching { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }.getOrDefault(1)
        } ?: 1
        val transform = Matrix().apply {
            when (orientation) {
                2 -> setScale(-1f, 1f)
                3 -> setRotate(180f)
                4 -> setScale(1f, -1f)
                5 -> { setRotate(90f); postScale(-1f, 1f) }
                6 -> setRotate(90f)
                7 -> { setRotate(-90f); postScale(-1f, 1f) }
                8 -> setRotate(-90f)
            }
        }
        if (transform.isIdentity) image else Bitmap.createBitmap(image, 0, 0, image.width, image.height, transform, true)
    }
    val bytes = ByteArrayOutputStream()
    check(bitmap.compress(Bitmap.CompressFormat.JPEG, 80, bytes) && bytes.size() <= 2 * 1024 * 1024)
    LiveChatPhoto(Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP), bitmap.width, bitmap.height)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LiveChatPhotoThumbnail(
    key: String,
    localData: String?,
    ratio: Double?,
    load: suspend () -> String?,
    open: (Bitmap) -> Unit,
    attachment: Boolean = false,
    openOptions: (() -> Unit)? = null,
) {
    var loadFailed by remember(key, localData) { mutableStateOf(false) }
    var bitmap by remember(key) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(key, localData) {
        try {
            val data = localData ?: load()
            val decoded = data?.let {
                withContext(Dispatchers.IO) {
                    val bytes = Base64.decode(it, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            }
            if (decoded != null) bitmap = decoded else loadFailed = true
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            loadFailed = true
        }
    }
    val label = stringResource(CorusStrings.live_chat_photo_action)
    val aspect = ratio?.takeIf { it.isFinite() && it > 0 } ?: 1.0
    val width = if (attachment) 48.dp else (180 * aspect).coerceIn(44.0, 140.0).dp
    val height = if (attachment) 48.dp else (width.value / aspect).coerceIn(44.0, 180.0).dp
    val decoded = bitmap
    val modifier = Modifier.size(width, height).clip(RoundedCornerShape(8.dp))
    if (decoded != null) {
        Image(
            decoded.asImageBitmap(),
            label,
            modifier.combinedClickable(
                onClick = { open(decoded) },
                onLongClick = openOptions,
                onLongClickLabel = stringResource(R.string.live_message_options),
            ),
            contentScale = if (attachment) ContentScale.Crop else ContentScale.Fit,
        )
    } else if (attachment || loadFailed) {
        Box(modifier.background(CorusColors.CardBackground), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Photo, label, tint = CorusColors.Secondary)
        }
    } else {
        Box(modifier.shimmer().background(CorusColors.Skeleton))
    }
}

@Composable
internal fun LiveChatPhotoPreview(image: Bitmap, zoomEnabled: Boolean, close: () -> Unit) {
    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        CorusSystemBars()
        Box(
            Modifier.fillMaxSize()
                .background(CorusColors.Background)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            val imageAspect = image.width.toFloat() / image.height
            var transform by remember(image) { mutableStateOf(1f to Offset.Zero) }
            val gestures = if (zoomEnabled) {
                Modifier.pointerInput(image) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val (scale, offset) = transform
                        val width = size.width.toFloat()
                        val height = size.height.toFloat()
                        transform = anchoredZoom(
                            scale, clampPhotoOffset(scale, offset, width, height, imageAspect),
                            zoom, pan, centroid, width, height, imageAspect,
                        )
                    }
                }
            } else {
                Modifier
            }
            Box(Modifier.fillMaxSize().clipToBounds().then(gestures)) {
                Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = stringResource(CorusStrings.live_chat_photo_action),
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        val (scale, offset) = transform
                        val bounded = clampPhotoOffset(scale, offset, size.width, size.height, imageAspect)
                        scaleX = scale
                        scaleY = scale
                        translationX = bounded.x
                        translationY = bounded.y
                    },
                    contentScale = ContentScale.Fit,
                )
            }
            IconButton(onClick = close, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                .size(48.dp).background(Color.Black.copy(alpha = .58f), CircleShape)) {
                Icon(Icons.Filled.Close, stringResource(CorusStrings.corus_live_close), tint = Color.White)
            }
        }
    }
}

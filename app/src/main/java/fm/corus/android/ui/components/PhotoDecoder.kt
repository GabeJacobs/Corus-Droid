package fm.corus.android.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.exifinterface.media.ExifInterface
import java.io.InputStream
import java.nio.ByteBuffer
import kotlin.math.roundToInt

internal const val PHOTO_MAX_EDGE = 2048

fun uriToBitmap(context: Context, uri: Uri): Bitmap? = safePhoto {
    if (Build.VERSION.SDK_INT >= 28) {
        decodeSized(ImageDecoder.createSource(context.contentResolver, uri))
    } else {
        decodeSampled { requireNotNull(context.contentResolver.openInputStream(uri)) }
    }
}

internal fun decodePhoto(bytes: ByteArray): Bitmap? = safePhoto {
    if (Build.VERSION.SDK_INT >= 28) {
        decodeSized(ImageDecoder.createSource(ByteBuffer.wrap(bytes)))
    } else {
        decodeSampled { bytes.inputStream() }
    }
}

private inline fun safePhoto(decode: () -> Bitmap?): Bitmap? = try {
    decode()?.takeIf { maxOf(it.width, it.height) <= PHOTO_MAX_EDGE }
} catch (_: Exception) {
    null
} catch (_: OutOfMemoryError) {
    null
}

// ImageDecoder applies EXIF orientation. Software pixels are needed for avatar cropping.
@RequiresApi(28)
private fun decodeSized(source: ImageDecoder.Source): Bitmap =
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val (w, h) = info.size.let { it.width to it.height }
        val edge = maxOf(w, h)
        if (edge > PHOTO_MAX_EDGE) {
            val scale = PHOTO_MAX_EDGE.toDouble() / edge
            decoder.setTargetSize((w * scale).roundToInt().coerceAtLeast(1),
                (h * scale).roundToInt().coerceAtLeast(1))
        }
    }

// Android 8 decoders round the sample down to a power of two.
internal fun decodeSampled(open: () -> InputStream): Bitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open().use { BitmapFactory.decodeStream(it, null, options) }
    if (options.outWidth <= 0 || options.outHeight <= 0) return null
    val edge = maxOf(options.outWidth, options.outHeight)
    options.inJustDecodeBounds = false
    options.inSampleSize = 1
    while (edge > PHOTO_MAX_EDGE.toLong() * options.inSampleSize) options.inSampleSize *= 2
    val exif = open().use { ExifInterface(it) }
    val bitmap = open().use { BitmapFactory.decodeStream(it, null, options) } ?: return null
    if (!exif.isFlipped && exif.rotationDegrees == 0) return bitmap
    val matrix = Matrix().apply {
        if (exif.isFlipped) postScale(-1f, 1f)
        postRotate(exif.rotationDegrees.toFloat())
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

package fm.corus.android.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.RenderNode
import android.net.Uri
import android.os.Build
import androidx.compose.ui.geometry.Offset
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class PhotoDecoderTest {
    @Test fun rotated50MP() = checkPhoto(50, 8160, 6120)
    @Test fun landscape200MP() = checkPhoto(200, 16320, 12240)

    private fun checkPhoto(mp: Int, width: Int, height: Int) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        // Two-tone JPEGs. The smaller one has EXIF orientation 6 (90 degrees clockwise).
        val bytes = instrumentation.context.assets.open("photo-${mp}mp.jpg")
            .use { it.readBytes() }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        assertEquals(width, bounds.outWidth)
        assertEquals(height, bounds.outHeight)
        val file = File.createTempFile("photo", ".jpg", context.cacheDir)
        try {
            file.writeBytes(bytes)
            val original = bytes.copyOf()
            checkDrawing(requireNotNull(decodePhoto(bytes)), mp)
            assertArrayEquals(original, bytes)
            checkDrawing(requireNotNull(uriToBitmap(context, Uri.fromFile(file))), mp)
            checkDrawing(requireNotNull(decodeSampled { bytes.inputStream() }), mp)
        } finally {
            file.delete()
        }
    }

    private fun checkDrawing(bitmap: Bitmap, mp: Int) {
        val w = bitmap.width
        val h = bitmap.height
        assertTrue(maxOf(w, h) in 2000..2048)
        assertEquals(if (mp == 50) 0.75 else 4.0 / 3, w.toDouble() / h, 0.001)
        assertTrue(Color.red(bitmap.getPixel(10, 10)) > 180)
        assertTrue(Color.red(bitmap.getPixel(w - 10, h - 10)) < 60)
        if (Build.VERSION.SDK_INT >= 29) {
            val node = RenderNode("photo")
            node.beginRecording(w, h).drawBitmap(bitmap, 0f, 0f, null)
            node.endRecording()
            node.discardDisplayList()
        }
        val crop = requireNotNull(decodePhoto(cropBitmap(bitmap, 1f, Offset.Zero, 400f)))
        assertEquals(crop.width, crop.height)
        crop.recycle()
        bitmap.recycle()
    }

    @Test fun smallAndInvalidPhotos() {
        val bytes = ByteArrayOutputStream().apply {
            Bitmap.createBitmap(80, 40, Bitmap.Config.ARGB_8888)
                .compress(Bitmap.CompressFormat.PNG, 100, this)
        }.toByteArray()
        val small = requireNotNull(decodePhoto(bytes))
        assertEquals(80, small.width)
        assertEquals(40, small.height)
        assertNull(decodePhoto(byteArrayOf(1, 2, 3)))
        assertNull(decodeSampled { byteArrayOf(1, 2, 3).inputStream() })
        assertNull(uriToBitmap(InstrumentationRegistry.getInstrumentation().targetContext, Uri.EMPTY))
    }
}

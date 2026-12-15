package fm.corus.android.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LiveStoryArtworkTest {
    @Test
    fun wrappedSoloTitleUsesTheIosBaselineSpacing() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val host = LiveStoryDJ("host", "@host", null)
        val story = LiveStory("MMMM\nMMMM", host, host, true, null, listOf(host))
        val result = renderLiveStory(context, story, LiveStoryLayout.Solo, LiveStoryTheme.Blue, emptyMap(), null, 0)
        val lineTops = mutableListOf<Int>()
        var previous = false
        for (y in 820..1540) {
            val hasWhite = (380..700 step 2).any { x ->
                val color = result.preview.getPixel(x, y)
                Color.red(color) >= 248 && Color.green(color) >= 248 && Color.blue(color) >= 248
            }
            if (hasWhite && !previous) lineTops += y
            previous = hasWhite
        }
        assertTrue("Could not find both title lines: $lineTops", lineTops.size >= 2)
        val spacing = lineTops.last() - lineTops[lineTops.lastIndex - 1]
        assertTrue("Expected 42 points at 3× scale, got $spacing pixels", spacing in 124..128)
        result.preview.recycle()
        result.sticker.recycle()
        result.backdrop.recycle()
    }

    @Test
    fun groupStoryCompositesTheSameMovableArtworkOverItsBackground() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val host = LiveStoryDJ("host", "@host", null)
        val guests = (1..3).map { LiveStoryDJ("dj$it", "@dj$it", null) }
        val cover = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val track = LiveStoryTrack("Waterfalls", "TLC", null)
        val two = LiveStory("Soulsunday", host, host, true, track, listOf(host, guests.first()))
        val four = two.copy(title = "dub Techno Tuesday (studying)", djs = listOf(host) + guests)
        val solo = two.copy(title = null, djs = listOf(host))
        val listener = four.copy(presenter = null)
        assertEquals(LiveStoryLayout.Solo, solo.defaultLayout)
        assertEquals(LiveStoryLayout.Group, two.defaultLayout)
        assertEquals(listOf(LiveStoryTheme.Navy, LiveStoryTheme.Blue, LiveStoryTheme.AfterHours), LiveStoryTheme.available(null))
        assertEquals(LiveStoryTheme.Frosted, LiveStoryTheme.available(cover).first())

        for ((story, layout) in listOf(
            two to LiveStoryLayout.Group, four to LiveStoryLayout.Group,
            solo to LiveStoryLayout.Solo, listener to LiveStoryLayout.Solo,
        )) {
            val result = renderLiveStory(context, story, layout, LiveStoryTheme.Frosted, emptyMap(), cover, Color.RED)
            assertEquals(1080, result.preview.width)
            assertEquals(1920, result.preview.height)
            assertEquals(0, Color.alpha(result.sticker.getPixel(0, 0)))
            assertEquals(255, Color.alpha(result.backdrop.getPixel(0, 0)))
            assertTrue((300..1500 step 20).any { y -> result.sticker.getPixel(100, y) == Color.RED })
            assertTrue((600..1570 step 20).any { y -> result.backdrop.getPixel(540, y) != result.preview.getPixel(540, y) })
            assertEquals(result.backdrop.getPixel(540, 1670), result.preview.getPixel(540, 1670))

            val recomposed = result.backdrop.copy(Bitmap.Config.ARGB_8888, true)
            Canvas(recomposed).drawBitmap(
                result.sticker, null, RectF(135f, 240f, 945f, 1680f),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
            )
            assertTrue(result.preview.sameAs(recomposed))
            recomposed.recycle()
            result.preview.recycle()
            result.sticker.recycle()
            result.backdrop.recycle()
        }
        cover.recycle()
    }
}

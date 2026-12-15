package fm.corus.android.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import fm.corus.android.R
import fm.corus.android.localization.CorusStrings
import kotlin.math.ceil
import kotlin.math.roundToInt

internal data class LiveStoryDJ(val id: String, val handle: String, val avatarUrl: String?)
internal data class LiveStoryTrack(val title: String, val artist: String, val artworkUrl: String?)
internal data class LiveStory(
    val title: String?,
    val host: LiveStoryDJ,
    val presenter: LiveStoryDJ?,
    val presenterIsPlaying: Boolean,
    val track: LiveStoryTrack?,
    val djs: List<LiveStoryDJ>,
) {
    val defaultLayout get() = if (djs.size > 1) LiveStoryLayout.Group else LiveStoryLayout.Solo
}

internal enum class LiveStoryLayout(val key: String, val label: Int) {
    Solo("solo", CorusStrings.live_story_solo),
    Group("group", CorusStrings.live_story_group),
}

internal enum class LiveStoryTheme(val key: String, val label: Int) {
    Frosted("frosted", CorusStrings.instagram_v2_frosted),
    Navy("navy", CorusStrings.live_story_navy),
    Blue("blue", CorusStrings.profile_share_background_blue),
    AfterHours("after_hours", CorusStrings.live_story_after_hours);

    companion object {
        fun available(artwork: Bitmap?) = entries.filter { it != Frosted || artwork != null }
    }
}

internal data class LiveStoryLayers(val backdrop: Bitmap, val sticker: Bitmap, val preview: Bitmap)

private const val WIDTH = 360
private const val HEIGHT = 640
private const val SCALE = 3
private const val BLUE = 0xff6495ed.toInt()
private const val BADGE = 0xff4774ca.toInt()
private const val SECONDARY = 0xffd6e5ff.toInt()

internal fun renderLiveStoryBackground(story: LiveStory, theme: LiveStoryTheme, art: Bitmap?): Bitmap =
    renderLiveStoryBackground(theme, art, story.presenter != null)

internal fun renderLiveStoryBackground(theme: LiveStoryTheme, art: Bitmap?, dj: Boolean): Bitmap =
    Bitmap.createBitmap(WIDTH * SCALE, HEIGHT * SCALE, Bitmap.Config.ARGB_8888).also { bitmap ->
        val canvas = Canvas(bitmap).apply { scale(SCALE.toFloat(), SCALE.toFloat()) }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        fun gradient(colors: IntArray, diagonal: Boolean = false) {
            paint.shader = LinearGradient(0f, 0f, if (diagonal) WIDTH.toFloat() else 0f, HEIGHT.toFloat(),
                colors, null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), paint)
            paint.shader = null
        }
        fun glow(x: Float, y: Float, radius: Float, color: Int) {
            paint.shader = RadialGradient(WIDTH * x, HEIGHT * y, radius, color, color and 0xffffff, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), paint)
            paint.shader = null
        }
        when (theme) {
            LiveStoryTheme.Frosted -> {
                canvas.drawColor(Color.BLACK)
                if (art != null) {
                    val blur = bakeInstagramV2FrostedBackground(art)
                    canvas.drawBitmap(blur, null, RectF(-32.4f, -57.6f, 392.4f, 697.6f), paint)
                    blur.recycle()
                }
                gradient(intArrayOf(0x99231c21.toInt(), 0xa6231c21.toInt()))
            }
            LiveStoryTheme.Navy -> {
                gradient(intArrayOf(0xff172d58.toInt(), 0xff0c1730.toInt()), diagonal = true)
                glow(if (dj) .22f else .85f, if (dj) .30f else .33f, 285f, 0xf23159a9.toInt())
                glow(1f, .5f, 240f, 0xb8274485.toInt())
            }
            LiveStoryTheme.Blue -> {
                canvas.drawColor(BLUE)
                val shades = IntArray(49) { step ->
                    val position = step / 48f
                    val fade = minOf(position / .14f, (1f - position) / .20f, 1f)
                    val opacity = (.34f * fade * fade * (3f - 2f * fade) * 255).roundToInt()
                    (opacity shl 24) or 0x0e1c38
                }
                gradient(shades)
            }
            LiveStoryTheme.AfterHours -> {
                gradient(intArrayOf(0xff12133d.toInt(), 0xff261447.toInt(), 0xff32102e.toInt()), diagonal = true)
                glow(.04f, .20f, WIDTH * .96f, 0xb85750f2.toInt())
                glow(.99f, .15f, WIDTH * .85f, 0x6e19dcdf)
                glow(.91f, .72f, WIDTH * .97f, 0x9ef02f98.toInt())
                glow(.04f, .94f, WIDTH * .78f, 0x7dff9851)
            }
        }
    }

internal fun renderLiveStory(
    context: Context, story: LiveStory, layout: LiveStoryLayout, theme: LiveStoryTheme,
    avatars: Map<String, Bitmap>, artwork: Bitmap?, accent: Int,
): LiveStoryLayers {
    val backdrop = renderLiveStoryBackground(story, theme, artwork)
    val foreground = Bitmap.createBitmap(backdrop.width, backdrop.height, Bitmap.Config.ARGB_8888)
    val group = layout == LiveStoryLayout.Group && story.djs.size > 1
    val two = group && story.djs.size == 2
    val wordmarkTop = if (!group && story.presenter == null && story.title != null) 100f else 80f
    val drawer = LiveStoryDrawing(context, Canvas(foreground).apply { scale(SCALE.toFloat(), SCALE.toFloat()) })
    drawer.wordmark(wordmarkTop)
    var y = when {
        group -> {
            var top = wordmarkTop - 24 + drawer.wordmarkHeight + if (two) 62 else 48
            story.djs.chunked(2).forEach { row ->
                val diameter = if (two) 92f else 61f
                val handleSize = if (two) 19f else 15f
                row.forEachIndexed { index, dj ->
                    val center = if (row.size == 1) 180f else 118f + index * 124f
                    drawer.avatar(dj, avatars[dj.id], center, top, diameter, if (two) 3f else 2.5f)
                    drawer.text(dj.handle, center - 53, top + diameter + 2, 106, handleSize, 600,
                        centered = true, minScale = if (two) .65f else 1f)
                }
                top += diameter + 2 + if (two) 48 else 32
            }
            top += drawer.badge(context.getString(CorusStrings.live_story_djing_live), 180f, top, 14f)
            top
        }
        story.presenter != null -> {
            val untitled = story.title == null
            val diameter = if (untitled) 122f else 108f
            val portraitTop = wordmarkTop - 24 + drawer.wordmarkHeight + if (untitled) 31 else 39
            val portraitHeight = if (untitled) 167f else 162f
            val avatarTop = portraitTop + (portraitHeight - diameter) / 2
            drawer.avatar(story.presenter, avatars[story.presenter.id], 180f, avatarTop, diameter, 3f)
            val badgeSize = if (untitled) 19f else 18f
            drawer.badge(context.getString(CorusStrings.live_story_avatar_badge), 180f,
                avatarTop + diameter - 22, badgeSize, outlined = true)
            var after = portraitTop + portraitHeight + if (untitled) 13 else 2
            val ink = if (theme == LiveStoryTheme.Blue || theme == LiveStoryTheme.Frosted) Color.WHITE else SECONDARY
            if (untitled) {
                val heading = if (story.presenterIsPlaying) CorusStrings.live_story_djing_live else CorusStrings.live_story_on_corus
                after += drawer.text(context.getString(heading), 30f, after, 300, 29f, 750, centered = true, minScale = .70f) + 4
                after += drawer.text(story.presenter.handle, 30f, after, 300, 17f, 600, ink, centered = true)
            } else {
                val credit = if (story.presenterIsPlaying) context.getString(CorusStrings.live_story_dj_credit, story.presenter.handle) else story.presenter.handle
                after += drawer.text(credit, 30f, after, 300, 18f, 600, ink, centered = true, minScale = .65f) + 16
            }
            after
        }
        else -> {
            var top = wordmarkTop - 24 + drawer.wordmarkHeight + if (story.title == null) 75 else 62
            top += drawer.badge(context.getString(CorusStrings.live_story_room_badge).uppercase(), null, top, 16f, dot = true) + 12
            val title = story.title ?: context.getString(CorusStrings.live_story_with, story.host.handle)
            top += drawer.headline(title, top, if (story.title == null) 43 else 47, if (story.title == null) 2 else 3, false)
            if (story.title != null) {
                top += 16
                drawer.avatar(story.host, avatars[story.host.id], 44.5f, top, 29f, 1f)
                val hostLine = context.getString(CorusStrings.live_room_hosted_by, story.host.handle)
                top += maxOf(29f, drawer.text(hostLine, 68f, top + 4, 262, 16f, 600, lines = 2) + 4)
            }
            top
        }
    }
    if ((group || story.presenter != null) && story.title != null) {
        if (group) y += if (two) 17 else 5
        y += drawer.headline(story.title, y, if (group) 38 else 42, if (story.track == null) 3 else 2, true)
    }
    story.track?.let {
        y += if (story.presenter != null && story.title == null) 22 else 18
        if (two) y += 14
        drawer.track(it, artwork, y, group || (story.presenter != null && story.title != null), theme, accent)
    }
    return packLiveStory(backdrop, foreground).also { foreground.recycle() }
}

internal fun packLiveStory(background: Bitmap, foreground: Bitmap): LiveStoryLayers {
    val width = foreground.width
    val height = foreground.height
    val pixels = IntArray(width * height)
    foreground.getPixels(pixels, 0, width, 0, 0, width, height)
    var left = width
    var right = 0
    var top = height
    var bottom = 0
    for (y in 0 until height) for (x in 0 until width) {
        if (pixels[y * width + x] ushr 24 <= 8) continue
        left = minOf(x, left)
        right = maxOf(x, right)
        top = minOf(y, top)
        bottom = maxOf(y, bottom)
    }
    check(left <= right && top <= bottom)
    val source = Rect((left - 24).coerceAtLeast(0), (top - 24).coerceAtLeast(0),
        (right + 25).coerceAtMost(width), (bottom + 25).coerceAtMost(height))
    // Instagram centers the movable full-canvas PNG inside this inset.
    val scale = .75f
    val inset = RectF(width * .125f, height * .125f, width * .875f, height * .875f)
    val fit = minOf(1f, inset.width() / source.width(), inset.height() / source.height())
    val w = source.width() * fit
    val h = source.height() * fit
    val x = (source.exactCenterX() - w / 2).coerceIn(inset.left, maxOf(inset.left, inset.right - w))
    val y = (source.exactCenterY() - h / 2).coerceIn(inset.top, maxOf(inset.top, inset.bottom - h))
    val sticker = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    Canvas(sticker).drawBitmap(foreground, source, RectF(
        (x - inset.left) / scale, (y - inset.top) / scale,
        (x + w - inset.left) / scale, (y + h - inset.top) / scale,
    ), paint)
    return compositeLiveStory(background,sticker)
}

internal fun compositeLiveStory(background:Bitmap, sticker:Bitmap):LiveStoryLayers {
    val preview=background.copy(Bitmap.Config.ARGB_8888,true)
    val inset=RectF(background.width*.125f,background.height*.125f,background.width*.875f,background.height*.875f)
    Canvas(preview).drawBitmap(sticker,null,inset,Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    return LiveStoryLayers(background, sticker, preview)
}

private class LiveStoryDrawing(private val context: Context, private val canvas: Canvas) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val logo = BitmapFactory.decodeResource(context.resources, R.drawable.corus_story_wordmark)
    val wordmarkHeight = 94f * logo.height / logo.width

    fun wordmark(y: Float) {
        paint.colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(logo, null, RectF(30f, y, 124f, y + wordmarkHeight), paint)
        paint.colorFilter = null
        logo.recycle()
    }

    private fun block(value: String, width: Int, size: Float, weight: Int, ink: Int,
                      centered: Boolean, lines: Int, truncate: Boolean, roomTitle: Boolean = false): StaticLayout {
        val textPaint = TextPaint(nunitoPaint(context, size, weight, ink))
        if (roomTitle) textPaint.letterSpacing = -.035f
        return StaticLayout.Builder.obtain(value, 0, value.length, textPaint, width)
            .setAlignment(if (centered) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .apply {
                if (roomTitle) {
                    val metrics = textPaint.fontMetricsInt
                    setLineSpacing(ceil(size) - (metrics.descent - metrics.ascent), 1f)
                }
                if (truncate) setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END)
            }
            .build()
    }

    private fun draw(layout: StaticLayout, x: Float, y: Float): Float {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    fun text(value: String, x: Float, y: Float, width: Int, size: Float, weight: Int, ink: Int = Color.WHITE,
             centered: Boolean = false, lines: Int = 1, minScale: Float = 1f): Float {
        val textPaint = nunitoPaint(context, size, weight, ink)
        val fitted = if (lines == 1 && minScale < 1f && textPaint.measureText(value) > width) {
            (width / textPaint.measureText(value)).coerceAtLeast(minScale) * size
        } else size
        return draw(block(value, width, fitted, weight, ink, centered, lines, true), x, y)
    }

    fun headline(value: String, y: Float, size: Int, lines: Int, centered: Boolean): Float {
        val minimum = (size * .68f).toInt()
        var candidate = size
        var layout = block(value, 296, candidate.toFloat(), 900, Color.WHITE, centered, lines, false, roomTitle = true)
        while (candidate > minimum) {
            val preferred = if (candidate > size * .76f) minOf(lines, 2) else lines
            if (layout.lineCount <= preferred) break
            candidate = maxOf(minimum, candidate - 2)
            layout = block(value, 296, candidate.toFloat(), 900, Color.WHITE, centered, lines, false, roomTitle = true)
        }
        if (layout.lineCount > lines) {
            layout = block(value, 296, candidate.toFloat(), 900, Color.WHITE, centered, lines, true, roomTitle = true)
        }
        return draw(layout, 32f, y + 8) + 16
    }

    fun avatar(dj: LiveStoryDJ, image: Bitmap?, x: Float, y: Float, size: Float, ring: Float) {
        val shape = RectF(x - size / 2, y, x + size / 2, y + size)
        if (image == null) {
            paint.color = 0xff263b65.toInt()
            canvas.drawOval(shape, paint)
            text(dj.handle.removePrefix("@").take(1).uppercase(), shape.left, y + size * .32f, ceil(size).toInt(),
                size * .30f, 800, centered = true)
        } else {
            clippedBitmap(image, shape, size / 2)
        }
        paint.color = BLUE
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = ring
        shape.inset(ring / 2, ring / 2)
        canvas.drawOval(shape, paint)
        paint.style = Paint.Style.FILL
    }

    private fun clippedBitmap(image: Bitmap, dest: RectF, radius: Float) {
        val size = minOf(image.width, image.height)
        val x = (image.width - size) / 2
        val y = (image.height - size) / 2
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(dest, radius, radius, Path.Direction.CW) })
        paint.alpha = 255
        canvas.drawBitmap(image, Rect(x, y, x + size, y + size), dest, paint)
        canvas.restore()
    }

    fun badge(value: String, center: Float?, y: Float, size: Float, outlined: Boolean = false, dot: Boolean = false): Float {
        val label = if (dot) "• $value" else value
        val type = nunitoPaint(context, size, 900, Color.WHITE)
        val width = minOf(300f, type.measureText(label) + if (outlined) 34 else 32)
        val height = size * 1.35f + if (outlined) 9 else 8
        val x = center?.minus(width / 2) ?: 30f
        paint.color = BADGE
        canvas.drawRoundRect(x, y, x + width, y + height, height / 2, height / 2, paint)
        if (outlined) {
            paint.color = SECONDARY
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2f
            canvas.drawRoundRect(x + 1, y + 1, x + width - 1, y + height - 1, height / 2, height / 2, paint)
            paint.style = Paint.Style.FILL
        }
        text(label, x + 8, y + (height - size) / 2 - 1, (width - 16).toInt(), size, 900, centered = true)
        return height
    }

    fun track(track: LiveStoryTrack, image: Bitmap?, y: Float, compact: Boolean, theme: LiveStoryTheme, accent: Int) {
        val frosted = theme == LiveStoryTheme.Frosted
        val padding = if (compact) 11f else 13f
        val size = if (compact) 66f else 88f
        val x = 30 + padding
        val column = x + size + if (compact) 13 else 16
        val width = (330 - padding - column).toInt()
        val label = block(context.getString(CorusStrings.live_story_currently_playing), width,
            if (compact) 12f else 13f, 650, if (frosted) 0xffc3bfc2.toInt() else 0xffa8bbde.toInt(), false, 2, true)
        val titleSize = if (compact) 20f else 21f
        val measuredTitle = nunitoPaint(context, titleSize, 900, Color.WHITE).measureText(track.title)
        val fittedTitle = if (compact && measuredTitle > width) titleSize * (width / measuredTitle).coerceAtLeast(.75f) else titleSize
        val title = block(track.title, width, fittedTitle, 900, Color.WHITE, false, if (compact) 1 else 2, true)
        val artist = block(track.artist, width, if (compact) 15f else 16f, 600,
            if (frosted) 0xffe6dfe1.toInt() else SECONDARY, false, if (compact) 2 else 1, true)
        val textHeight = label.height + 4 + title.height + 1 + artist.height
        val height = maxOf(size, textHeight.toFloat()) + 2 * padding
        val box = RectF(30f, y, 330f, y + height)
        paint.color = if (frosted) 0xff1b171c.toInt() else 0xff12254a.toInt()
        canvas.drawRoundRect(box, 16f, 16f, paint)
        if (frosted) {
            paint.color = (accent and 0xffffff) or 0x3d000000
            canvas.drawRoundRect(box, 16f, 16f, paint)
        }
        paint.color = if (frosted) 0x29ffffff else 0x666495ed
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        box.inset(.5f, .5f)
        canvas.drawRoundRect(box, 16f, 16f, paint)
        paint.style = Paint.Style.FILL
        val imageTop = y + (height - size) / 2
        val artRect = RectF(x, imageTop, x + size, imageTop + size)
        if (image != null) clippedBitmap(image, artRect, 10f) else {
            paint.color = 0xff233b68.toInt()
            canvas.drawRoundRect(artRect, 10f, 10f, paint)
            text("♪", x, imageTop + size / 3, size.toInt(), 26f, 700, centered = true)
        }
        val labelY = y + (height - textHeight) / 2
        val titleY = labelY + draw(label, column, labelY) + 4
        val artistY = titleY + draw(title, column, titleY) + 1
        draw(artist, column, artistY)
    }
}

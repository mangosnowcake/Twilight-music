package com.twilight.music.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils

/**
 * Paints the widgets' background: the cover, blurred like behind Now Playing, under a veil in the theme's
 * colors that keeps the text readable.
 */
object WidgetPainter {
    private const val SIZE = 480
    private const val BLUR_SIZE = 96

    fun background(cover: Bitmap?, colors: ColorScheme, dark: Boolean): Bitmap {
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val s = SIZE.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        canvas.drawColor(colors.surface.toArgb())

        if (cover != null) {
            val scenery = blurred(cover)
            canvas.drawBitmap(scenery, null, Rect(0, 0, SIZE, SIZE), paint.apply { alpha = (COVER_STRENGTH * 255).toInt() })
            paint.alpha = 255
            // Like on Now Playing the veil thickens going down. Widgets are wide, so only the middle of this
            // square is seen: the whole change happens there.
            val veil = lerp(colors.surface, colors.primaryContainer, 0.35f)
            val least = veilNeeded(scenery, colors.surface, veil, artistColor(colors))
            fun veil(strength: Float) = veil.copy(alpha = maxOf(strength, least)).toArgb()
            paint.shader = LinearGradient(
                0f, s * 0.22f, 0f, s * 0.78f,
                intArrayOf(veil(0.35f), veil(0.50f), veil(0.72f)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP,
            )
            canvas.drawPaint(paint)
            paint.shader = null
        } else {
            // No cover: the glow of the app's own pages.
            glow(canvas, paint, colors.primaryContainer, 0.1f, 0.05f, 0.85f, if (dark) 0.8f else 0.95f)
            glow(canvas, paint, colors.tertiaryContainer, 0.9f, 1f, 0.85f, if (dark) 0.6f else 0.8f)
        }

        return out
    }

    /** The artist's name: the faintest text there, so the one that decides how thick the veil must be. */
    fun artistColor(colors: ColorScheme) = lerp(colors.onSurfaceVariant, colors.onSurface, 0.6f)

    /** The thinnest veil that keeps [text] readable everywhere on this cover. */
    private fun veilNeeded(scenery: Bitmap, surface: Color, veil: Color, text: Color): Float {
        val step = 8
        val cover = (COVER_STRENGTH * 255).toInt() shl 24
        val samples = buildList {
            for (y in 0 until scenery.height step step) for (x in 0 until scenery.width step step) {
                add(ColorUtils.compositeColors(scenery.getPixel(x, y) and 0xFFFFFF or cover, surface.toArgb()))
            }
        }
        var strength = 0f
        while (strength < THICKEST_VEIL) {
            val layer = veil.copy(alpha = strength).toArgb()
            if (samples.all { ColorUtils.calculateContrast(text.toArgb(), ColorUtils.compositeColors(layer, it)) >= READABLE }) break
            strength += 0.03f
        }
        return strength.coerceAtMost(THICKEST_VEIL)
    }

    /** What stands in for a cover: the app's gradient tile (the note is a separate icon on top). */
    fun placeholder(colors: ColorScheme, size: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.DITHER_FLAG)
        paint.shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), colors.primaryContainer.toArgb(), colors.tertiaryContainer.toArgb(), Shader.TileMode.CLAMP)
        Canvas(out).drawPaint(paint)
        return out
    }

    private fun glow(canvas: Canvas, paint: Paint, color: Color, x: Float, y: Float, radius: Float, alpha: Float) {
        paint.shader = RadialGradient(SIZE * x, SIZE * y, SIZE * radius, color.copy(alpha = alpha).toArgb(), color.copy(alpha = 0f).toArgb(), Shader.TileMode.CLAMP)
        canvas.drawPaint(paint)
        paint.shader = null
    }

    /** A Gaussian-like blur: three box blurs on a small copy, which is plenty for something this soft. */
    private fun blurred(cover: Bitmap): Bitmap {
        val side = minOf(cover.width, cover.height)
        val square = Bitmap.createBitmap(cover, (cover.width - side) / 2, (cover.height - side) / 2, side, side)
        val small = Bitmap.createScaledBitmap(square, BLUR_SIZE, BLUR_SIZE, true)
        var pixels = IntArray(BLUR_SIZE * BLUR_SIZE)
        small.getPixels(pixels, 0, BLUR_SIZE, 0, 0, BLUR_SIZE, BLUR_SIZE)
        repeat(3) { pixels = boxBlurTransposed(boxBlurTransposed(pixels)) }
        return Bitmap.createBitmap(pixels, BLUR_SIZE, BLUR_SIZE, Bitmap.Config.ARGB_8888)
    }

    /** Blurs along the rows and flips rows and columns, so doing it twice covers both directions. */
    private fun boxBlurTransposed(src: IntArray): IntArray {
        val n = BLUR_SIZE
        val radius = 5 // the same softness as on Now Playing, measured against the size of the picture
        val out = IntArray(src.size)
        val window = radius * 2 + 1
        for (y in 0 until n) {
            var r = 0; var g = 0; var b = 0
            fun add(x: Int, sign: Int) {
                val c = src[y * n + x.coerceIn(0, n - 1)]
                r += sign * (c shr 16 and 0xFF); g += sign * (c shr 8 and 0xFF); b += sign * (c and 0xFF)
            }
            for (x in -radius..radius) add(x, 1)
            for (x in 0 until n) {
                out[x * n + y] = (0xFF shl 24) or (r / window shl 16) or (g / window shl 8) or (b / window)
                add(x + radius + 1, 1)
                add(x - radius, -1)
            }
        }
        return out
    }

    /** How strongly the cover shows, as on Now Playing. */
    private const val COVER_STRENGTH = 0.75f
    private const val THICKEST_VEIL = 0.85f

    /** The contrast that accessibility guidelines ask for with small text. */
    private const val READABLE = 4.5
}

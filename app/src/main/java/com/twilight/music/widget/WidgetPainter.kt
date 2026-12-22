package com.twilight.music.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.random.Random

/**
 * Paints the widgets' frosted glass. Android won't let a widget blur the wallpaper behind it, so the glass
 * brings its own scenery: the current cover, blurred beyond recognition, under the same kind of tint, sheen
 * and grain as the glass inside the app.
 */
object WidgetPainter {
    private const val SIZE = 480
    private const val BLUR_SIZE = 96

    fun glass(cover: Bitmap?, colors: ColorScheme, dark: Boolean): Bitmap {
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val s = SIZE.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        canvas.drawColor(colors.surface.toArgb())

        if (cover != null) {
            paint.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.35f) })
            canvas.drawBitmap(blurred(cover), null, android.graphics.Rect(0, 0, SIZE, SIZE), paint)
            paint.colorFilter = null
            // Enough tint to belong to the theme, and for the text to be readable on any cover.
            canvas.drawColor(colors.surfaceContainer.copy(alpha = if (dark) 0.70f else 0.72f).toArgb())
        } else {
            // No cover: the glow of the app's own pages.
            glow(canvas, paint, colors.primaryContainer, 0.1f, 0.05f, 0.85f, if (dark) 0.8f else 0.95f)
            glow(canvas, paint, colors.tertiaryContainer, 0.9f, 1f, 0.85f, if (dark) 0.6f else 0.8f)
        }

        // Light catching the glass from the top left.
        paint.shader = LinearGradient(
            0f, 0f, s * 0.7f, s,
            intArrayOf(Color.White.copy(alpha = if (dark) 0.10f else 0.32f).toArgb(), 0x00FFFFFF, Color.White.copy(alpha = if (dark) 0.03f else 0.10f).toArgb()),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, s, s, paint)
        paint.shader = null

        grain(out)
        return out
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
        val radius = 9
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

    /** The fine texture of frosted glass, and a trace of see-through at the end. */
    private fun grain(bitmap: Bitmap) {
        val pixels = IntArray(SIZE * SIZE)
        bitmap.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
        val random = Random(7)
        for (i in pixels.indices) {
            val d = random.nextInt(-5, 6)
            val c = pixels[i]
            val r = ((c shr 16 and 0xFF) + d).coerceIn(0, 255)
            val g = ((c shr 8 and 0xFF) + d).coerceIn(0, 255)
            val b = ((c and 0xFF) + d).coerceIn(0, 255)
            pixels[i] = (GLASS_ALPHA shl 24) or (r shl 16) or (g shl 8) or b
        }
        bitmap.setPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
    }

    private const val GLASS_ALPHA = 240
}

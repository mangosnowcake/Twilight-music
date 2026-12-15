package com.twilight.music.ui.theme

import androidx.compose.material3.ColorScheme
import com.twilight.music.R
import androidx.annotation.StringRes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Twilight's built-in color palettes. Each is described by a few hues and how colorful they are;
 * the full light and dark schemes are generated from that, the way Material 3 does it:
 * every role is a fixed "tone" (lightness) of one of five tonal palettes.
 *
 * Hues are CIE LCh angles (0 = pink-red, 60 = orange, 100 = yellow, 140 = green,
 * 220 = teal, 270 = blue, 305 = violet). Chroma is colorfulness: ~10 is almost grey,
 * ~40 is soft, 70+ is vivid. These palettes stay soft on purpose.
 */
enum class TwilightPalette(
    @StringRes val labelRes: Int,
    val primaryHue: Float,
    val primaryChroma: Float,
    val secondaryHue: Float,
    val tertiaryHue: Float,
    val neutralChroma: Float = 4f,
) {
    Twilight(R.string.palette_twilight, primaryHue = 300f, primaryChroma = 38f, secondaryHue = 330f, tertiaryHue = 20f),
    // The app icon's colors: indigo night sky, violet dusk and a peach glow at the horizon.
    Dusk(R.string.palette_dusk, primaryHue = 280f, primaryChroma = 40f, secondaryHue = 310f, tertiaryHue = 55f),
    Ocean(R.string.palette_ocean, primaryHue = 255f, primaryChroma = 36f, secondaryHue = 230f, tertiaryHue = 300f),
    Sage(R.string.palette_sage, primaryHue = 140f, primaryChroma = 30f, secondaryHue = 120f, tertiaryHue = 200f),
    Peach(R.string.palette_peach, primaryHue = 50f, primaryChroma = 38f, secondaryHue = 30f, tertiaryHue = 100f),
    Rose(R.string.palette_rose, primaryHue = 10f, primaryChroma = 36f, secondaryHue = 350f, tertiaryHue = 60f),
    Slate(R.string.palette_slate, primaryHue = 260f, primaryChroma = 12f, secondaryHue = 260f, tertiaryHue = 300f, neutralChroma = 3f),
    ;

    private val primary get() = Tones(primaryHue, primaryChroma)
    private val secondary get() = Tones(secondaryHue, primaryChroma * 0.4f)
    private val tertiary get() = Tones(tertiaryHue, primaryChroma * 0.8f)
    private val neutral get() = Tones(primaryHue, neutralChroma)
    private val neutralVariant get() = Tones(primaryHue, neutralChroma * 2f)

    /** A few sample colors for the picker in Settings. */
    fun swatch(dark: Boolean): List<Color> =
        if (dark) listOf(primary(80), secondary(70), tertiary(75)) else listOf(primary(40), secondary(60), tertiary(55))

    fun lightScheme(): ColorScheme {
        val p = primary; val s = secondary; val t = tertiary; val n = neutral; val nv = neutralVariant
        return lightColorScheme(
            primary = p(40), onPrimary = p(100), primaryContainer = p(90), onPrimaryContainer = p(10), inversePrimary = p(80),
            secondary = s(40), onSecondary = s(100), secondaryContainer = s(90), onSecondaryContainer = s(10),
            tertiary = t(40), onTertiary = t(100), tertiaryContainer = t(90), onTertiaryContainer = t(10),
            background = n(98), onBackground = n(10), surface = n(98), onSurface = n(10),
            surfaceVariant = nv(90), onSurfaceVariant = nv(30), surfaceTint = p(40),
            inverseSurface = n(20), inverseOnSurface = n(95),
            error = Color(0xFFBA1A1A), onError = Color.White, errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
            outline = nv(50), outlineVariant = nv(80), scrim = Color.Black,
            surfaceBright = n(98), surfaceDim = n(87),
            surfaceContainerLowest = n(100), surfaceContainerLow = n(96), surfaceContainer = n(94),
            surfaceContainerHigh = n(92), surfaceContainerHighest = n(90),
        )
    }

    fun darkScheme(): ColorScheme {
        val p = primary; val s = secondary; val t = tertiary; val n = neutral; val nv = neutralVariant
        return darkColorScheme(
            primary = p(80), onPrimary = p(20), primaryContainer = p(30), onPrimaryContainer = p(90), inversePrimary = p(40),
            secondary = s(80), onSecondary = s(20), secondaryContainer = s(30), onSecondaryContainer = s(90),
            tertiary = t(80), onTertiary = t(20), tertiaryContainer = t(30), onTertiaryContainer = t(90),
            background = n(6), onBackground = n(90), surface = n(6), onSurface = n(90),
            surfaceVariant = nv(30), onSurfaceVariant = nv(80), surfaceTint = p(80),
            inverseSurface = n(90), inverseOnSurface = n(20),
            error = Color(0xFFFFB4AB), onError = Color(0xFF690005), errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
            outline = nv(60), outlineVariant = nv(30), scrim = Color.Black,
            surfaceBright = n(24), surfaceDim = n(6),
            surfaceContainerLowest = n(4), surfaceContainerLow = n(10), surfaceContainer = n(12),
            surfaceContainerHigh = n(17), surfaceContainerHighest = n(22),
        )
    }
}

/** One tonal palette: a hue at a given colorfulness, at any tone from 0 (black) to 100 (white). */
private class Tones(val hue: Float, val chroma: Float) {
    operator fun invoke(tone: Int): Color = lchToColor(tone.toDouble(), chroma.toDouble(), hue.toDouble())
}

/**
 * CIE LCh(ab) → sRGB. Tone (L*) is kept exact; if the color can't be shown on screen at the
 * requested colorfulness, chroma is reduced until it fits (like Material's own palettes).
 */
private fun lchToColor(l: Double, c: Double, hDeg: Double): Color {
    if (l <= 0.0) return Color.Black
    if (l >= 100.0) return Color.White
    var lo = 0.0
    var hi = c
    var best = labToRgb(l, 0.0, 0.0)!!
    repeat(18) {
        val mid = (lo + hi) / 2
        val h = hDeg * PI / 180
        val rgb = labToRgb(l, mid * cos(h), mid * sin(h))
        if (rgb != null) { best = rgb; lo = mid } else hi = mid
    }
    // Try the full chroma first (common case).
    val h = hDeg * PI / 180
    labToRgb(l, c * cos(h), c * sin(h))?.let { best = it }
    return Color(best[0].toFloat(), best[1].toFloat(), best[2].toFloat())
}

/** Lab (D65) → gamma-encoded sRGB in 0..1, or null if outside the sRGB gamut. */
private fun labToRgb(l: Double, a: Double, b: Double): DoubleArray? {
    val fy = (l + 16) / 116
    val fx = fy + a / 500
    val fz = fy - b / 200
    fun inv(t: Double) = if (t > 6.0 / 29) t * t * t else 3 * (6.0 / 29).pow(2) * (t - 4.0 / 29)
    val x = 0.95047 * inv(fx)
    val y = 1.00000 * inv(fy)
    val z = 1.08883 * inv(fz)
    val rl = 3.2404542 * x - 1.5371385 * y - 0.4985314 * z
    val gl = -0.9692660 * x + 1.8760108 * y + 0.0415560 * z
    val bl = 0.0556434 * x - 0.2040259 * y + 1.0572252 * z
    val eps = 1e-4
    if (rl < -eps || gl < -eps || bl < -eps || rl > 1 + eps || gl > 1 + eps || bl > 1 + eps) return null
    fun gamma(v: Double): Double {
        val c = v.coerceIn(0.0, 1.0)
        return if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1 / 2.4) - 0.055
    }
    return doubleArrayOf(gamma(rl), gamma(gl), gamma(bl))
}

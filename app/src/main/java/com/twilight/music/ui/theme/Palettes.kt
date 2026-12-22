package com.twilight.music.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.hypot
import kotlin.math.roundToInt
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
 * Twilight's built-in color palettes. Each one is a pair of tones, like the app icon's purple and beige:
 * a main color, and a pale partner.
 *
 * By day the main color sits on paper tinted with the partner; by night the partner glows on a deep
 * version of the main color. Every role of the theme is a fixed "tone" (lightness) of one of these colors,
 * so all palettes are equally easy to read.
 *
 * Hues are CIE LCh angles (0 = pink-red, 60 = orange, 100 = yellow, 140 = green,
 * 220 = teal, 270 = blue, 305 = violet). Chroma is colorfulness: ~10 is almost grey,
 * ~40 is soft, 70+ is vivid. These palettes stay soft on purpose.
 */
enum class TwilightPalette(
    @StringRes val labelRes: Int,
    mainHue: Float,
    mainChroma: Float,
    partnerHue: Float,
    partnerChroma: Float,
    accentHue: Float,
    accentChroma: Float = 38f,
) {
    /** The app icon: soft purple and beige, with its peach horizon. The default. */
    Dusk(R.string.palette_dusk, 308f, 46f, partnerHue = 85f, partnerChroma = 17f, accentHue = 58f),
    /** Lavender and blush. */
    Twilight(R.string.palette_twilight, 292f, 42f, partnerHue = 358f, partnerChroma = 15f, accentHue = 345f),
    /** Deep blue and sea foam. */
    Ocean(R.string.palette_ocean, 262f, 42f, partnerHue = 195f, partnerChroma = 16f, accentHue = 205f, accentChroma = 30f),
    /** Leaf green and butter. */
    Sage(R.string.palette_sage, 145f, 32f, partnerHue = 100f, partnerChroma = 22f, accentHue = 85f),
    /** Coral and vanilla. */
    Peach(R.string.palette_peach, 45f, 48f, partnerHue = 78f, partnerChroma = 24f, accentHue = 90f),
    /** Rose and lilac. */
    Rose(R.string.palette_rose, 5f, 44f, partnerHue = 318f, partnerChroma = 15f, accentHue = 320f),
    /** Slate and stone. */
    Slate(R.string.palette_slate, 262f, 14f, partnerHue = 80f, partnerChroma = 7f, accentHue = 60f, accentChroma = 16f),
    ;

    private val colors = TonePair(Tones(mainHue, mainChroma), Tones(partnerHue, partnerChroma), Tones(accentHue, accentChroma))

    /** The pair of soft colors that stands for this palette in Settings; the same in light and dark mode. */
    fun tones(): Pair<Color, Color> = colors.main(72) to colors.partner(91)

    fun scheme(dark: Boolean): ColorScheme = if (dark) colors.dark() else colors.light()
}

/** The theme for a saved choice: a palette's name, or the code of a single color ("#7A52A6"). */
fun schemeFor(choice: String, dark: Boolean): ColorScheme =
    parseColorCode(choice)?.let { singleColorScheme(it, dark) }
        ?: (TwilightPalette.entries.firstOrNull { it.name == choice } ?: TwilightPalette.Dusk).scheme(dark)

/**
 * A whole theme from one color: everything is a lighter, darker or paler version of it. Buttons use the
 * color itself, nudged lighter or darker only as far as needed to keep their text readable.
 */
fun singleColorScheme(color: Color, dark: Boolean): ColorScheme {
    val (tone, chroma, hue) = colorToLch(color)
    val c = chroma.coerceAtMost(70f)
    val main = Tones(hue, c)
    val pair = TonePair(
        main = main,
        partner = Tones(hue, (c * 0.4f).coerceAtMost(17f)),
        accent = Tones(hue, c * 0.75f),
        lightPrimaryTone = tone.roundToInt().coerceIn(28, 44),
        darkPrimary = main(tone.roundToInt().coerceIn(72, 90)),
    )
    return if (dark) pair.dark() else pair.light()
}

/** "#7A52A6" */
fun colorCode(color: Color): String = "#%06X".format(color.toArgb() and 0xFFFFFF)

/** Reads a color code, with or without the "#"; null if it isn't one. */
fun parseColorCode(text: String): Color? {
    val digits = text.trim().removePrefix("#")
    if (digits.length != 6 || digits.any { it.digitToIntOrNull(16) == null }) return null
    return Color(0xFF000000 or digits.toLong(16))
}

/** The recipe every theme is made with; see [TwilightPalette]. */
private class TonePair(
    val main: Tones,
    val partner: Tones,
    val accent: Tones,
    val lightPrimaryTone: Int = 44,
    val darkPrimary: Color = partner(90),
) {
    private val soft = Tones(main.hue, main.chroma * 0.48f)
    private val ink = Tones(main.hue, main.chroma * 0.26f)
    private val night = Tones(main.hue, (main.chroma * 0.32f).coerceAtMost(16f))
    private val paper = Tones(partner.hue, partner.chroma * 0.42f)

    /** By day: the main color on paper tinted with its partner. */
    fun light(): ColorScheme = lightColorScheme(
        primary = main(lightPrimaryTone), onPrimary = paper(99), primaryContainer = soft(87), onPrimaryContainer = main(18), inversePrimary = main(80),
        secondary = soft(42), onSecondary = paper(99), secondaryContainer = soft(87), onSecondaryContainer = main(20),
        tertiary = accent(45), onTertiary = paper(99), tertiaryContainer = accent(88), onTertiaryContainer = accent(18),
        background = paper(96), onBackground = ink(13), surface = paper(96), onSurface = ink(13),
        surfaceVariant = paper(88), onSurfaceVariant = ink(36), surfaceTint = main(45),
        inverseSurface = ink(22), inverseOnSurface = paper(95),
        error = Color(0xFFBA1A1A), onError = Color.White, errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002),
        outline = ink(52), outlineVariant = paper(80), scrim = Color.Black,
        surfaceBright = paper(97), surfaceDim = paper(86),
        surfaceContainerLowest = paper(99), surfaceContainerLow = paper(94), surfaceContainer = paper(92),
        surfaceContainerHigh = paper(90), surfaceContainerHighest = paper(87),
    )

    /** By night: the partner glowing on a deep version of the main color. */
    fun dark(): ColorScheme = darkColorScheme(
        primary = darkPrimary, onPrimary = main(22), primaryContainer = main(36), onPrimaryContainer = partner(93), inversePrimary = main(45),
        secondary = soft(80), onSecondary = main(20), secondaryContainer = soft(31), onSecondaryContainer = partner(92),
        tertiary = accent(80), onTertiary = accent(20), tertiaryContainer = accent(33), onTertiaryContainer = accent(90),
        background = night(8), onBackground = paper(92), surface = night(8), onSurface = paper(92),
        surfaceVariant = night(30), onSurfaceVariant = paper(77), surfaceTint = main(80),
        inverseSurface = paper(90), inverseOnSurface = night(20),
        error = Color(0xFFFFB4AB), onError = Color(0xFF690005), errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
        outline = night(60), outlineVariant = night(32), scrim = Color.Black,
        surfaceBright = night(27), surfaceDim = night(8),
        surfaceContainerLowest = night(5), surfaceContainerLow = night(12), surfaceContainer = night(15),
        surfaceContainerHigh = night(20), surfaceContainerHighest = night(25),
    )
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
    val h = hDeg * PI / 180
    fun at(chroma: Double) = labToRgb(l, chroma * cos(h), chroma * sin(h))
    var best = at(c)
    if (best == null) {
        var lo = 0.0
        var hi = c
        best = at(0.0)!!
        repeat(18) {
            val mid = (lo + hi) / 2
            val rgb = at(mid)
            if (rgb != null) { best = rgb; lo = mid } else hi = mid
        }
    }
    val rgb = best!!
    return Color(rgb[0].toFloat(), rgb[1].toFloat(), rgb[2].toFloat())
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

/** sRGB → CIE LCh(ab): tone (0..100), chroma and hue (0..360). The reverse of [lchToColor]. */
private fun colorToLch(color: Color): Triple<Float, Float, Float> {
    fun linear(v: Float): Double = if (v <= 0.04045f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    val r = linear(color.red); val g = linear(color.green); val b = linear(color.blue)
    fun f(t: Double) = if (t > (6.0 / 29).pow(3)) cbrt(t) else t / (3 * (6.0 / 29).pow(2)) + 4.0 / 29
    val fx = f((0.4124564 * r + 0.3575761 * g + 0.1804375 * b) / 0.95047)
    val fy = f(0.2126729 * r + 0.7151522 * g + 0.0721750 * b)
    val fz = f((0.0193339 * r + 0.1191920 * g + 0.9503041 * b) / 1.08883)
    val a = 500 * (fx - fy)
    val bb = 200 * (fy - fz)
    val hue = Math.toDegrees(atan2(bb, a)).let { if (it < 0) it + 360 else it }
    return Triple((116 * fy - 16).toFloat(), hypot(a, bb).toFloat(), hue.toFloat())
}

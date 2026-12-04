package com.twilight.music.ui.components

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/**
 * Twilight's glass look, kept in one place so everything frosted matches:
 * a strong Gaussian blur of what's behind, a theme-colored tint (Material 3 Expressive
 * favors tinted surfaces over grey glass) and a touch of grain.
 *
 * Real blur needs Android 12+; older phones get the tint alone, a little stronger.
 */
val supportsBlur: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Frosted glass over the pages ([state] is the pages' hazeSource).
 * @param tint the color laid over the blur; keep its alpha around 0.4–0.7.
 * @param base solid color under the blur. The pages have no background of their own, so without
 *   it sharp content could show through.
 */
@Composable
fun Modifier.glass(
    state: HazeState,
    tint: Color,
    base: Color = MaterialTheme.colorScheme.surface,
    blurRadius: Dp = 28.dp,
): Modifier {
    val style = remember(tint, base, blurRadius) {
        HazeBlurStyle {
            backgroundColor(base)
            blurRadius(blurRadius)
            noiseFactor(0.06f)
            colorEffects(listOf(HazeColorEffect.tint(tint)))
        }
    }
    return this.hazeBlur(HazeInput.Sources(state), style)
}

/**
 * A blur that is strongest at the top and fades out going down. Used under the status bar,
 * so content scrolling up softly dissolves instead of being cut off by the clock.
 */
@Composable
fun Modifier.fadingTopGlass(state: HazeState): Modifier {
    val surface = MaterialTheme.colorScheme.surface
    val style = remember(surface) {
        HazeBlurStyle {
            backgroundColor(surface)
            blurRadius(24.dp)
            noiseFactor(0f)
            colorEffects(listOf(HazeColorEffect.tint(surface.copy(alpha = 0.55f))))
            progressive(HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = 0f))
            // Fade the whole effect (tint included) so there is no visible bottom edge.
            mask(Brush.verticalGradient(0f to Color.Black, 0.55f to Color.Black, 1f to Color.Transparent))
        }
    }
    return this.hazeBlur(HazeInput.Sources(state), style)
}

/**
 * A soft glow of a cover behind a cover-sized element. The blurred picture reaches [spread] past the
 * cover on every side, without changing the layout.
 */
@Composable
fun CoverGlow(model: Any?, spread: Dp = 45.dp, blur: Dp = 48.dp, alpha: Float = 0.5f) {
    // A blur can't draw past its own layer, so the layer needs a margin around the picture wide enough
    // for the glow to fade all the way to nothing. A Gaussian blur reaches about 3 sigma, and Android's
    // sigma is about 0.58 × the radius, so ~1.8 × the radius is enough. With less, the glow stops at the
    // layer's edge in a hard straight line.
    val margin = blur * 1.8f
    // requiredSize lets the glow be bigger than this box; it stays centered and doesn't affect layout.
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
        val overflow = spread + margin
        BlurredBackdrop(
            model,
            Modifier.requiredSize(maxWidth + overflow * 2, maxHeight + overflow * 2),
            blur = blur,
            alpha = alpha,
            scale = 1f,
            inset = margin,
        )
    }
}

/**
 * A huge, heavily blurred copy of a cover, used as a soft colored glow behind content
 * (Now Playing background, album and playlist headers). Draws nothing on phones without blur,
 * where a sharp enlarged picture would look wrong.
 */
@Composable
fun BlurredBackdrop(
    model: Any?,
    modifier: Modifier = Modifier,
    blur: Dp = 80.dp,
    alpha: Float = 0.7f,
    scale: Float = 1.25f,
    /**
     * Empty margin around the picture inside this element. The blur can only spread within the
     * element's own bounds, so a glow needs room (about the blur radius) to fade out softly
     * instead of ending in a hard square edge.
     */
    inset: Dp = 0.dp,
) {
    if (!supportsBlur || model == null) return
    val context = LocalContext.current
    // A small picture is plenty: the blur hides every detail anyway, and it's much cheaper.
    val request = remember(model) { ImageRequest.Builder(context).data(model).size(96).build() }
    // The blur sits on the outer box and the picture is inset inside it, so the blur has room
    // to fade out before reaching the box's edge (a blur can't spread past its own layer).
    Box(
        modifier
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
            }
            .blur(blur, BlurredEdgeTreatment.Unbounded),
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().padding(inset),
        )
    }
}

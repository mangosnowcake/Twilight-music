package com.twilight.music.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import com.twilight.music.R
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val STEP_MS = 10_000L

/** One double-tap burst: which side, and how many seconds in total so far. */
private data class SeekHint(val forward: Boolean, val seconds: Int, val tap: Int)

/**
 * Double-tap the left half to go back 10 s, the right half to go forward 10 s.
 * Quick repeated double-taps on the same side add up, and a bubble shows the total over a ripple that
 * spreads from that edge of the cover.
 */
@Composable
fun BoxScope.DoubleTapSeek(enabled: Boolean, onSeek: (deltaMs: Long) -> Unit) {
    var hint by remember { mutableStateOf<SeekHint?>(null) }
    val seek by rememberUpdatedState(onSeek)
    val scope = rememberCoroutineScope()
    val motion = MaterialTheme.motionScheme
    val ripples = remember(motion) { SeekRipples(scope, motion.defaultSpatialSpec(), motion.slowEffectsSpec()) }

    // Hide the bubble shortly after the last double-tap.
    LaunchedEffect(hint?.tap) {
        if (hint != null) {
            delay(800)
            hint = null
            ripples.release()
        }
    }

    Box(
        Modifier
            .matchParentSize()
            .then(
                if (enabled) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { offset ->
                            val forward = offset.x > size.width / 2f
                            seek(if (forward) STEP_MS else -STEP_MS)
                            ripples.tap(forward)
                            val previous = hint
                            hint = if (previous != null && previous.forward == forward) {
                                previous.copy(seconds = previous.seconds + 10, tap = previous.tap + 1)
                            } else {
                                SeekHint(forward, 10, (previous?.tap ?: 0) + 1)
                            }
                        })
                    }
                } else {
                    Modifier
                },
            ),
    )

    Canvas(Modifier.matchParentSize()) { with(ripples) { draw() } }

    val current = hint
    SeekBubble(visible = current != null && !current.forward, forward = false, seconds = current?.seconds ?: 10)
    SeekBubble(visible = current != null && current.forward, forward = true, seconds = current?.seconds ?: 10)
}

@Composable
private fun BoxScope.SeekBubble(visible: Boolean, forward: Boolean, seconds: Int) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(120)) + scaleIn(MaterialTheme.motionScheme.fastSpatialSpec(), initialScale = 0.6f),
        exit = fadeOut(tween(200)),
        modifier = Modifier
            .align(if (forward) Alignment.CenterEnd else Alignment.CenterStart)
            .fillMaxWidth(0.5f)
            .fillMaxHeight(),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val icon = if (forward) Icons.Rounded.Forward10 else Icons.Rounded.Replay10
                Box {
                    // A soft shadow keeps the white icon readable on pale covers.
                    Icon(icon, null, tint = Color.Black.copy(alpha = 0.55f), modifier = Modifier.size(40.dp).blur(5.dp, BlurredEdgeTreatment.Unbounded))
                    Icon(icon, null, tint = Color.White, modifier = Modifier.size(40.dp))
                }
                AnimatedContent(targetState = seconds, label = "seconds") { s ->
                    Text(
                        stringResource(if (forward) R.string.seek_forward else R.string.seek_back, s),
                        style = MaterialTheme.typography.titleMedium.copy(shadow = Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 14f)),
                        color = Color.White,
                    )
                }
            }
        }
    }
}

/**
 * The ripple behind the seek bubble, in Material's style: a flat, faint white curve sweeps in from the
 * cover's edge, on the side you're seeking towards, and every double-tap sends another ripple
 * through it. Read only while drawing, and nothing is drawn or animated once it's over.
 */
@Stable
private class SeekRipples(
    private val scope: CoroutineScope,
    private val grow: FiniteAnimationSpec<Float>,
    private val fade: FiniteAnimationSpec<Float>,
) {
    /** The white curve of one burst of taps. */
    private class Surface(val forward: Boolean) {
        val size = Animatable(0f)
        val gone = Animatable(0f)
        var leaving = false
        val waves = mutableStateListOf<Animatable<Float, AnimationVector1D>>()
    }

    private val surfaces = mutableStateListOf<Surface>()

    fun tap(forward: Boolean) {
        val surface = surfaces.firstOrNull { it.forward == forward && !it.leaving } ?: run {
            release() // the other side's, if you switched direction
            Surface(forward).also {
                surfaces += it
                scope.launch { it.size.animateTo(1f, grow) }
            }
        }
        val wave = Animatable(0f)
        surface.waves += wave
        scope.launch {
            try {
                wave.animateTo(1f, tween(WAVE_MS, easing = LinearOutSlowInEasing))
            } finally {
                surface.waves -= wave
            }
        }
    }

    fun release() {
        surfaces.filter { !it.leaving }.forEach { surface ->
            surface.leaving = true
            scope.launch {
                try {
                    surface.gone.animateTo(1f, fade)
                } finally {
                    surfaces -= surface
                }
            }
        }
    }

    fun DrawScope.draw() {
        surfaces.forEach { surface ->
            // Centered well outside the cover, so only a gentle curve sweeps in from the side.
            val outside = size.width * OUTSIDE
            val center = Offset(if (surface.forward) size.width + outside else -outside, size.height / 2)
            val gone = surface.gone.value.coerceIn(0f, 1f)
            // How far it reaches in: just short of the middle when open, a little more while fading away.
            val reach = size.width * (0.46f * surface.size.value + 0.08f * gone)
            if (reach <= 0f) return@forEach
            drawCircle(Color.White, outside + reach, center, alpha = SURFACE_ALPHA * (1f - gone))
            surface.waves.forEach { wave ->
                val p = wave.value
                drawCircle(Color.White, outside + reach * p, center, alpha = WAVE_ALPHA * (1f - p) * (1f - gone))
            }
        }
    }

    private companion object {
        const val WAVE_MS = 600
        /** How far outside the cover the ripple is centered, in cover widths. Further out = flatter curve. */
        const val OUTSIDE = 0.7f
        // Faint on purpose: a hint over the cover, the same in every theme.
        const val SURFACE_ALPHA = 0.2f
        const val WAVE_ALPHA = 0.18f
    }
}

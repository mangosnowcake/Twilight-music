package com.twilight.music.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * A seek bar whose played part ripples like a sound wave while music plays and settles
 * into a flat line when paused (the Material 3 Expressive "wavy" style).
 *
 * @param progress 0..1 position in the song; a function so it's read only while drawing, and a
 *   position tick redraws just the bar.
 * @param visible false while the player is closed: the wave then stands still instead of redrawing unseen
 * @param onSeek called with the final 0..1 position when the user lets go
 */
@Composable
fun WavySeekBar(
    progress: () -> Float,
    playing: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    // The gesture handlers below live as long as the bar; read the newest onSeek each time, or a
    // seek after a song change would use the previous song's length.
    val seek by rememberUpdatedState(onSeek)

    val amplitude by animateFloatAsState(if (playing && dragFraction == null) 1f else 0f, label = "amp")
    // Kept when paused, so the wave flattens where it is and carries on from there.
    val phaseAnim = remember { Animatable(0f) }
    LaunchedEffect(playing, visible) {
        if (!playing || !visible) return@LaunchedEffect
        val full = (2 * PI).toFloat()
        while (true) {
            val from = phaseAnim.value % full
            phaseAnim.snapTo(from)
            phaseAnim.animateTo(from + full, tween(1600, easing = LinearEasing))
        }
    }
    val path = remember { Path() }
    val thumbHeight by animateFloatAsState(if (dragFraction != null) 1.25f else 1f, label = "thumb")

    Canvas(
        modifier
            .fillMaxWidth()
            .height(36.dp)
            .pointerInput(Unit) {
                detectTapGestures { seek((it.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragFraction = (it.x / size.width).coerceIn(0f, 1f) },
                    onHorizontalDrag = { change, _ ->
                        dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                    },
                    onDragEnd = { dragFraction?.let(seek); dragFraction = null },
                    onDragCancel = { dragFraction = null },
                )
            },
    ) {
        val phase = phaseAnim.value
        val shown = dragFraction ?: progress().coerceIn(0f, 1f)
        val stroke = 5.dp.toPx()
        val cy = size.height / 2
        val thumbX = size.width * shown
        val gap = 6.dp.toPx()
        val wave = 4.dp.toPx() * amplitude
        val wavelength = 34.dp.toPx()

        // Played part: a sine wave.
        if (thumbX - gap > 0) {
            path.apply {
                rewind()
                fun waveY(x: Float) = cy + wave * sin((x / wavelength) * 2 * PI.toFloat() - phase)
                // Start ON the wave. Starting on the centre line drew a tiny extra segment at the
                // left end whenever the wave was above/below it, which showed up as a stray dot.
                moveTo(0f, waveY(0f))
                val end = thumbX - gap
                var x = 2f
                while (x < end) {
                    lineTo(x, waveY(x))
                    x += 2f
                }
                lineTo(end, waveY(end))
            }
            drawPath(path, colors.primary, style = Stroke(width = stroke, cap = StrokeCap.Round))
        }
        // Remaining part: a flat track.
        if (thumbX + gap < size.width) {
            drawLine(
                colors.secondaryContainer,
                start = Offset(thumbX + gap, cy),
                end = Offset(size.width, cy),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
        // Thumb: a tall rounded bar.
        val tw = 5.dp.toPx()
        val th = 26.dp.toPx() * thumbHeight
        drawRoundRect(
            colors.primary,
            topLeft = Offset(thumbX - tw / 2, cy - th / 2),
            size = Size(tw, th),
            cornerRadius = CornerRadius(tw / 2),
        )
    }
}

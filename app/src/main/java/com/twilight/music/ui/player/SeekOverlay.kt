package com.twilight.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.twilight.music.R
import kotlin.math.pow
import kotlinx.coroutines.delay

private const val STEP_MS = 10_000L

/** The dot the pill grows from, and how far its center is from the cover's edge. */
private val DotSize = 7.dp
private val DotFromEdge = 18.dp

/** How much of the way the dot takes to reach its size. */
private const val DOT_PART = 0.12f

/** How far the dot has opened into a pill when it's [g] of the way in: slow at first, so it sets off as a dot. */
private fun opened(g: Float): Float = if (g < 1f) g.coerceAtLeast(0f).pow(1.7f) else 1f + (g - 1f) * 1.7f

/** One double-tap burst: which side, and how many seconds in total so far. */
private data class SeekHint(val forward: Boolean, val seconds: Int, val tap: Int)

/**
 * Double-tap the left half to go back 10 s, the right half to go forward 10 s.
 * Quick repeated double-taps on the same side add up, and a small pill shows the total.
 */
@Composable
fun BoxScope.DoubleTapSeek(enabled: Boolean, onSeek: (deltaMs: Long) -> Unit) {
    var hint by remember { mutableStateOf<SeekHint?>(null) }
    val seek by rememberUpdatedState(onSeek)
    // The pills are built at the first touch, a moment before a double-tap can complete, so that work
    // doesn't land on the first frames of the animation.
    var ready by remember { mutableStateOf(false) }

    // Hide the pill shortly after the last double-tap.
    LaunchedEffect(hint?.tap) {
        if (hint != null) {
            delay(650)
            hint = null
        }
    }

    Box(
        Modifier
            .matchParentSize()
            .then(
                if (enabled) {
                    Modifier.pointerInput(Unit) {
                        detectTapGestures(onPress = { ready = true }, onDoubleTap = { offset ->
                            val forward = offset.x > size.width / 2f
                            seek(if (forward) STEP_MS else -STEP_MS)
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

    if (!ready) return
    val current = hint
    SeekPill(current?.takeIf { !it.forward }, forward = false)
    SeekPill(current?.takeIf { it.forward }, forward = true)
}

/**
 * The pill on one side: starts as a tiny dot by the cover's edge that moves in while growing into a pill, gets a
 * little push from every further double-tap while its number rolls up, and goes back the same way when you stop.
 * [hint] is null while there's nothing to show.
 */
@Composable
private fun BoxScope.SeekPill(hint: SeekHint?, forward: Boolean) {
    // One motion from start to end: 0 = nothing yet, 1 = the full pill. A spring picks up from wherever the pill
    // is and however fast it's moving, so tapping again while it leaves turns it around without a jolt.
    val grow = remember { Animatable(0f) }
    val visible = hint != null
    LaunchedEffect(visible) {
        if (visible) {
            grow.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 520f))
        } else {
            grow.animateTo(0f, spring(dampingRatio = 1f, stiffness = 900f))
        }
    }
    val present by remember { derivedStateOf { grow.value > 0f } }

    // Keep showing the last total while the pill leaves; go back to 10 once it's out of sight.
    val last = remember { arrayOf(SeekHint(forward, 10, 0)) }
    if (hint != null) last[0] = hint else if (!present) last[0] = SeekHint(forward, 10, 0)
    val shown = last[0]

    val push = remember { Animatable(0f) }
    LaunchedEffect(shown.tap) {
        if (shown.seconds > 10) push.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 700f), initialVelocity = 15f)
    }

    val colors = MaterialTheme.colorScheme
    val pillColor = colors.primaryContainer
    val towards = if (forward) 1 else -1
    // From the middle of this half of the cover, where the pill ends up, to where the dot starts.
    var toEdge by remember { mutableFloatStateOf(0f) }
    Box(
        Modifier
            .align(if (forward) Alignment.CenterEnd else Alignment.CenterStart)
            .fillMaxWidth(0.5f)
            .onSizeChanged { toEdge = it.width / 2f },
        contentAlignment = Alignment.Center,
    ) {
        val label = stringResource(if (forward) R.string.seek_forward else R.string.seek_back, shown.seconds)
        Box(
            Modifier
                .graphicsLayer {
                    scaleX = 1f + push.value * 0.35f
                    scaleY = scaleX
                }
                .drawBehind {
                    val g = grow.value
                    if (g <= 0f) return@drawBehind
                    // The dot swells up during the first bit of the way, already moving.
                    val dotSize = DotSize.toPx() * (g / DOT_PART).coerceAtMost(1f)
                    val open = opened(g)
                    val tall = lerp(dotSize, size.height, open)
                    val wide = lerp(dotSize, size.width, open)
                    val middle = center + Offset((toEdge - DotFromEdge.toPx()) * towards * (1f - g), 0f)
                    drawRoundRect(pillColor, middle - Offset(wide / 2, tall / 2), Size(wide, tall), CornerRadius(tall / 2))
                }
                .clearAndSetSemantics { if (visible) contentDescription = label },
        ) {
            Row(
                Modifier
                    // The arrows and number grow along with the pill. Drawn once as a picture and then scaled:
                    // laying the letters out again at every in-between size makes them jitter.
                    .graphicsLayer {
                        val g = grow.value.coerceAtLeast(0f)
                        compositingStrategy = CompositingStrategy.Offscreen
                        // Rolling digits never stick out of the pill.
                        shape = CircleShape
                        clip = true
                        // Too small to read at first; it comes in as the pill opens.
                        alpha = ((g - 0.2f) / 0.3f).coerceIn(0f, 1f)
                        scaleX = opened(g)
                        scaleY = scaleX
                        translationX = (toEdge - DotFromEdge.toPx()) * towards * (1f - g)
                    }
                    .height(40.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val icon = @Composable {
                    Icon(
                        if (forward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        // The arrows lean further than the pill, towards where you're going.
                        modifier = Modifier.size(20.dp).graphicsLayer { translationX = push.value * 14.dp.toPx() * towards },
                    )
                }
                if (!forward) {
                    icon()
                    Spacer(Modifier.width(6.dp))
                }
                RollingNumber(label, shown.seconds, MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"), colors.onPrimaryContainer)
                if (forward) {
                    Spacer(Modifier.width(6.dp))
                    icon()
                }
            }
        }
    }
}

/** [label] with the [number] in it, whose digits roll like a counter: only the ones that change move. */
@Composable
private fun RollingNumber(label: String, number: Int, style: TextStyle, color: Color) {
    val digits = number.toString()
    Text(label.substringBefore(digits), style = style, color = color, maxLines = 1)
    // Counted from the right, so 90 becoming 100 rolls the 9 into a 0 and adds a 1 in front.
    for (place in maxOf(3, digits.length) - 1 downTo 0) {
        key(place) {
            val digit = digits.getOrNull(digits.length - 1 - place)
            AnimatedContent(
                targetState = digit,
                transitionSpec = {
                    val up = spring<IntOffset>(dampingRatio = 0.75f, stiffness = 900f)
                    (slideInVertically(up) { it } + fadeIn(tween(90)))
                        .togetherWith(slideOutVertically(tween(120)) { -it } + fadeOut(tween(90)))
                        .using(SizeTransform(clip = false))
                },
                label = "digit",
            ) { shown ->
                if (shown != null) Text(shown.toString(), style = style, color = color, maxLines = 1)
            }
        }
    }
    Text(label.substringAfter(digits), style = style, color = color, maxLines = 1)
}

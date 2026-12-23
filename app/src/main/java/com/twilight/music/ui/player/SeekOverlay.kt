package com.twilight.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.twilight.music.R
import kotlinx.coroutines.delay

private const val STEP_MS = 10_000L

/** The dot the pill grows from, and how far its center is from the cover's edge. */
private val DotSize = 7.dp
private val DotFromEdge = 18.dp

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

    // Hide the pill shortly after the last double-tap.
    LaunchedEffect(hint?.tap) {
        if (hint != null) {
            delay(800)
            hint = null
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
    // Keep showing the last total while the pill leaves, instead of jumping back to 10.
    val last = remember { arrayOf(SeekHint(forward, 10, 0)) }
    if (hint != null) last[0] = hint
    val shown = last[0]

    val push = remember { Animatable(0f) }
    LaunchedEffect(shown.tap) {
        if (shown.seconds > 10) push.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 500f), initialVelocity = 14f)
    }

    // First the dot, on its own just long enough to be seen, then everything else at once: height, width, place.
    val dot = remember { Animatable(0f) }
    val grow = remember { Animatable(0f) }
    val visible = hint != null
    LaunchedEffect(visible) {
        if (visible) {
            dot.animateTo(1f, tween(90, easing = LinearOutSlowInEasing))
            grow.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 260f))
        } else {
            grow.animateTo(0f, tween(230, easing = FastOutSlowInEasing))
            dot.animateTo(0f, tween(90, easing = FastOutLinearInEasing))
        }
    }
    val present by remember { derivedStateOf { dot.value > 0f } }
    if (!visible && !present) return

    val colors = MaterialTheme.colorScheme
    val pillColor = colors.primaryContainer
    val shape = remember { Path() }
    val towards = if (forward) 1 else -1
    BoxWithConstraints(
        Modifier
            .align(if (forward) Alignment.CenterEnd else Alignment.CenterStart)
            .fillMaxWidth(0.5f),
        contentAlignment = Alignment.Center,
    ) {
        // From the middle of this half of the cover, where the pill ends up, to where the dot starts.
        val toEdge = (maxWidth / 2 - DotFromEdge) * towards
        val label = stringResource(if (forward) R.string.seek_forward else R.string.seek_back, shown.seconds)
        Row(
            Modifier
                .graphicsLayer {
                    scaleX = 1f + push.value * 0.35f
                    scaleY = scaleX
                }
                .height(40.dp)
                .drawWithContent {
                    val g = grow.value.coerceAtLeast(0f)
                    val dotSize = DotSize.toPx() * dot.value
                    val tall = lerp(dotSize, size.height, g)
                    val wide = lerp(dotSize, size.width, g)
                    translate(left = toEdge.toPx() * (1f - g)) {
                        shape.rewind()
                        shape.addRoundRect(RoundRect(Rect(center - Offset(wide / 2, tall / 2), Size(wide, tall)), CornerRadius(tall / 2)))
                        drawPath(shape, pillColor)
                        // The number grows along with the pill, and never sticks out of it.
                        clipPath(shape) { scale(g.coerceAtMost(1f)) { this@drawWithContent.drawContent() } }
                    }
                }
                .padding(horizontal = 14.dp)
                .clearAndSetSemantics { contentDescription = label },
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
                    val up = spring<IntOffset>(dampingRatio = 0.65f, stiffness = 600f)
                    (slideInVertically(up) { it } + fadeIn(tween(120)))
                        .togetherWith(slideOutVertically(tween(160)) { -it } + fadeOut(tween(120)))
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

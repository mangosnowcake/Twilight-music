package com.twilight.music.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * The entrance of a tab: its pieces pop in one after another, top to bottom, each growing a little past
 * full size and settling.
 *
 * One clock drives every piece, and it's read only while drawing, so the whole entrance costs a single
 * animation and never rebuilds or re-measures anything.
 */
@Stable
class PageEntrance {
    /** Milliseconds since the page appeared. */
    internal val clock = Animatable(0f)
    /** Deliberately not observed: finishing must not make every row rebuild. */
    internal var done = false
        private set
    private var pieces = 0

    /** The next piece's turn. Pieces are built top to bottom, so this is also their order on screen. */
    internal fun nextTurn(): Int = (pieces++).coerceAtMost(MAX_TURNS)

    internal suspend fun play() {
        clock.animateTo(TOTAL_MS, tween(TOTAL_MS.toInt(), easing = LinearEasing))
        done = true
    }

    internal companion object {
        const val PIECE_MS = 380f
        const val STAGGER_MS = 38f
        /** Pieces further down than this all arrive together, so a long page isn't slow to appear. */
        const val MAX_TURNS = 11
        const val TOTAL_MS = PIECE_MS + STAGGER_MS * MAX_TURNS
    }
}

/** The entrance playing on the current page; null when it should simply be there. */
private val LocalPageEntrance = staticCompositionLocalOf<PageEntrance?> { null }

/** Lets the pieces inside [content] (marked with [popIn]) pop in when the page appears, if [animate]. */
@Composable
fun PageEntranceHost(animate: Boolean, content: @Composable () -> Unit) {
    // Decided once, when the page appears.
    val entrance = remember { if (animate) PageEntrance() else null }
    if (entrance != null) LaunchedEffect(entrance) { entrance.play() }
    CompositionLocalProvider(LocalPageEntrance provides entrance, content = content)
}

/** Marks one piece of a page (a header, a row, a card) to pop in with the page. */
@Composable
fun Modifier.popIn(): Modifier {
    val entrance = LocalPageEntrance.current ?: return this
    // Rows that only scroll into view later are simply there.
    val turn = remember(entrance) { if (entrance.done) -1 else entrance.nextTurn() }
    if (turn < 0) return this
    return graphicsLayer {
        val t = ((entrance.clock.value - turn * PageEntrance.STAGGER_MS) / PageEntrance.PIECE_MS).coerceIn(0f, 1f)
        val scale = 0.8f + 0.2f * overshoot(t)
        scaleX = scale
        scaleY = scale
        translationY = (1f - overshoot(t)) * 36.dp.toPx()
        alpha = (t * 2.5f).coerceAtMost(1f)
    }
}

/** 0 → 1, running a little past 1 before settling (the classic "back" ease-out). */
private fun overshoot(t: Float): Float {
    val s = 1.9f
    val u = t - 1f
    return u * u * ((s + 1f) * u + s) + 1f
}

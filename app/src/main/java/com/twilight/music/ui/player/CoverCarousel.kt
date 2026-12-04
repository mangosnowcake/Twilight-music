package com.twilight.music.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.util.lerp
import com.twilight.music.data.Song
import com.twilight.music.data.artworkFor
import com.twilight.music.ui.components.Artwork
import com.twilight.music.ui.components.LocalCovers
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** How far (as a share of the cover's width) you must drag before letting go changes the song. */
private const val COMMIT_FRACTION = 0.33f

/** How far a drag goes when there is no song on that side (it only stretches a little). */
private const val EDGE_RESISTANCE = 0.25f

/**
 * The covers' glide after a swipe is released (or a button is pressed): a critically damped
 * spring that starts at the finger's speed. Position is computed from real elapsed time since the
 * release, so the very first frame already moves and a slow frame can't make it pause.
 *
 * [shift] lets the glide be re-measured from a new centre (when the next song becomes current)
 * without changing its path on screen.
 */
private class Glide(val from: Float, val velocity: Float, val to: Float, val startNanos: Long) {
    var shift = 0f
    private val w = kotlin.math.sqrt(GLIDE_STIFFNESS)

    /** Position (without [shift]) at frame time [nanos], and whether it has settled. */
    fun at(nanos: Long): Pair<Float, Boolean> {
        val t = ((nanos - startNanos) / 1e9f).coerceAtLeast(0f)
        val d0 = from - to
        val pos = to + (d0 + (velocity + w * d0) * t) * kotlin.math.exp(-w * t)
        val settled = t > 0.05f && abs(pos - to) < 0.5f
        return (if (settled) to else pos) to settled
    }
}

private const val GLIDE_STIFFNESS = 420f

/** Connects the ⏮ / ⏭ buttons to the cover carousel. */
class CarouselController {
    internal var onSkip: ((direction: Int) -> Boolean)? = null

    /** Slides to the next (-1) or previous (+1) song. Returns false if it couldn't (caller falls back). */
    fun skip(direction: Int): Boolean = onSkip?.invoke(direction) ?: false
}

private enum class Axis { Undecided, Sideways, Vertical }

/**
 * The Now Playing cover. Handles every drag that starts on it:
 *
 *  - **Sideways** changes song. The neighbouring cover slides in, and past the threshold you feel a
 *    tick; nothing changes until you let go.
 *  - **Down** closes the player, just like dragging anywhere else on the screen.
 *
 * The direction is picked by which way the finger moved most, and can still switch while the other
 * direction has barely moved: if the player has only been pulled down a little and the finger is
 * clearly going sideways, it becomes a song change (and the other way round). So a slightly crooked
 * swipe does what you meant instead of cancelling.
 *
 * @param art where the cover sits, relative to the parent.
 * @param screenOrigin where the cover currently is on screen (it moves while the player is pulled).
 * @param enabled only true when Now Playing is fully open.
 */
@Composable
fun CoverCarousel(
    art: Rect,
    screenOrigin: () -> Offset,
    shape: Shape,
    song: Song,
    previous: Song?,
    next: Song?,
    enabled: Boolean,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeek: (deltaMs: Long) -> Unit,
    onVerticalDrag: (dy: Float) -> Unit,
    onVerticalEnd: (velocityY: Float) -> Unit,
    onVerticalAbandon: () -> Unit,
    onChangeStarted: () -> Unit = {},
    onChangeCancelled: () -> Unit = {},
    /** Lets the ⏮ / ⏭ buttons play the same slide as a swipe. */
    controller: CarouselController? = null,
) {
    val density = LocalDensity.current
    val covers = LocalCovers.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val offset = remember { Animatable(0f) }
    // While a song change is animating, new swipes are ignored.
    var committing by remember { mutableStateOf(false) }
    // The song we are switching to; once it is the current song, the slide is finished.
    var pendingSongId by remember { mutableStateOf<Long?>(null) }
    // Bumped whenever the song changes, so a drag that is still going on lets go cleanly.
    var songChanges by remember { mutableIntStateOf(0) }

    val width = art.width
    val gap = with(density) { 20.dp.toPx() }
    val step = width + gap
    val threshold = width * COMMIT_FRACTION
    // A quick small swipe is enough: fairly fast, and only a short distance.
    val flingVelocity = with(density) { 350.dp.toPx() } // per second
    val minFlingDistance = with(density) { 16.dp.toPx() }
    // How far the player may already have been pulled down (or the cover moved sideways)
    // and still switch to the other direction.
    val switchLimit = with(density) { 48.dp.toPx() }

    val hasPrevious by rememberUpdatedState(previous != null)
    val hasNext by rememberUpdatedState(next != null)
    val currentStep by rememberUpdatedState(step)
    val currentThreshold by rememberUpdatedState(threshold)
    val currentEnabled by rememberUpdatedState(enabled)
    val origin by rememberUpdatedState(screenOrigin)
    val verticalDrag by rememberUpdatedState(onVerticalDrag)
    val verticalEnd by rememberUpdatedState(onVerticalEnd)
    val verticalAbandon by rememberUpdatedState(onVerticalAbandon)
    val changeCancelled by rememberUpdatedState(onChangeCancelled)
    // The gesture handler is created once and outlives song changes, so everything it uses must be
    // read fresh. Otherwise it would still think the first song's neighbours are the current ones.
    val latestPrevious by rememberUpdatedState(previous)
    val latestNext by rememberUpdatedState(next)
    val latestWidth by rememberUpdatedState(width)
    val skipNext by rememberUpdatedState(onSkipNext)
    val skipPrevious by rememberUpdatedState(onSkipPrevious)
    val changeStarted by rememberUpdatedState(onChangeStarted)

    // The song changed (our swipe landed, or it changed by itself): reset everything.
    // Which way the last released swipe went (-1 = next, +1 = previous).
    var commitDirection by remember { mutableIntStateOf(0) }

    // The running glide after a release/button press (see Glide below).
    var glide by remember { mutableStateOf<Glide?>(null) }
    var glideJob by remember { mutableStateOf<Job?>(null) }
    fun stopGlide() {
        glideJob?.cancel()
        glideJob = null
        glide = null
    }

    LaunchedEffect(song.id) {
        songChanges++
        val g = glide
        if (committing && pendingSongId == song.id && g != null) {
            // Our swipe landed. The new song's cover is the one that was sliding in beside the old one.
            // Re-measure positions from the new centre; the glide keeps going on exactly the same path.
            val shift = -commitDirection * currentStep
            g.shift += shift
            offset.snapTo(offset.value + shift)
            committing = false
            pendingSongId = null
        } else {
            // Changed some other way (end of song, queue edit): just reset.
            stopGlide()
            committing = false
            pendingSongId = null
            offset.snapTo(0f)
        }
    }

    fun springBack() {
        stopGlide()
        scope.launch { offset.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow)) }
    }

    /** Where a sideways drag of [dx] would put the cover, resisting when there is no song that way. */
    fun sidewaysTarget(current: Float, dx: Float): Float {
        val proposed = current + dx
        val blocked = (proposed > 0 && !hasPrevious) || (proposed < 0 && !hasNext)
        return if (blocked) {
            (current + dx * EDGE_RESISTANCE).coerceIn(-latestWidth * 0.15f, latestWidth * 0.15f)
        } else {
            proposed.coerceIn(-currentStep, currentStep)
        }
    }

    /** [velocity] is the finger's speed at release (px/s), so the slide continues without pausing. */
    fun commit(direction: Int, velocity: Float = 0f) {
        // direction: -1 = next (cover moves left), +1 = previous (cover moves right)
        val target = if (direction < 0) latestNext else latestPrevious
        if (target == null) {
            springBack()
            return
        }
        committing = true
        pendingSongId = target.id
        commitDirection = direction
        changeStarted()
        // Start the song change right away, as fast as the ⏮ / ⏭ buttons; the slide runs at the same time.
        if (direction < 0) skipNext() else skipPrevious()
        val changesAtCommit = songChanges
        // Glide toward the side, timed from this very moment (not from the next frame), so the covers
        // keep moving the instant you let go. Usually the new song arrives part-way through and
        // LaunchedEffect(song.id) re-centres the glide without interrupting it.
        stopGlide()
        val g = Glide(from = offset.value, velocity = velocity, to = direction * currentStep, startNanos = System.nanoTime())
        glide = g
        glideJob = scope.launch {
            while (true) {
                withFrameNanos { }
                // Real clock (not the frame's vsync stamp, which can lag behind the release moment).
                val (pos, settled) = g.at(System.nanoTime())
                offset.snapTo(pos + g.shift)
                // Finished once it has settled and the new song is in place (shift applied).
                if (settled && !committing) break
            }
            if (glide === g) glide = null
        }
        scope.launch {
            // Safety net: if the player didn't change song (e.g. queue changed meanwhile), slide back.
            delay(1500)
            if (committing && songChanges == changesAtCommit) {
                stopGlide()
                committing = false
                pendingSongId = null
                changeCancelled()
                offset.animateTo(0f)
            }
        }
    }

    // Buttons: same slide as a released swipe, starting from rest.
    SideEffect {
        controller?.onSkip = { direction ->
            val target = if (direction < 0) latestNext else latestPrevious
            if (!currentEnabled || committing || target == null) false else { commit(direction); true }
        }
    }

    // On the frame the new song arrives (before the effect above runs), draw the new cover where the
    // incoming one already was, so the hand-over is seamless.
    val landed = committing && pendingSongId != null && pendingSongId == song.id
    val x = if (landed) offset.value - commitDirection * step else offset.value

    Box(
        Modifier
            .offset { IntOffset(art.left.roundToInt(), art.top.roundToInt()) }
            .size(with(density) { art.width.toDp() }, with(density) { art.height.toDp() })
            // Keyed on Unit, not on `enabled`: pulling the player down makes `enabled` false, and
            // restarting the handler then would cut the drag off mid-way.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!currentEnabled || committing) return@awaitEachGesture
                    val startChanges = songChanges
                    val slop = viewConfiguration.touchSlop

                    // Everything in screen coordinates: the cover itself moves while the player is pulled.
                    fun screen(p: Offset) = p + origin()
                    val start = screen(down.position)
                    var last = start
                    var axis = Axis.Undecided
                    var pulledDown = 0f // how far the player has followed the finger down
                    var wasArmed = 0
                    var finished = false
                    val sideVelocity = VelocityTracker()
                    val downVelocity = VelocityTracker()
                    sideVelocity.addPosition(down.uptimeMillis, start)
                    downVelocity.addPosition(down.uptimeMillis, start)

                    fun startSideways(totalX: Float) {
                        stopGlide()
                        axis = Axis.Sideways
                        scope.launch(start = CoroutineStart.UNDISPATCHED) { offset.snapTo(sidewaysTarget(0f, totalX)) }
                    }

                    fun startVertical(totalY: Float) {
                        axis = Axis.Vertical
                        pulledDown = totalY
                        verticalDrag(totalY)
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) break
                            if (songChanges != startChanges) { finished = true; break }
                            // A second finger mid-drag: cancel cleanly.
                            if (axis != Axis.Undecided && event.changes.count { it.pressed } > 1) {
                                if (axis == Axis.Sideways) springBack() else verticalAbandon()
                                finished = true
                                break
                            }

                            val pos = screen(change.position)
                            val dx = pos.x - last.x
                            val dy = pos.y - last.y
                            last = pos
                            val totalX = pos.x - start.x
                            val totalY = pos.y - start.y
                            sideVelocity.addPosition(change.uptimeMillis, pos)
                            downVelocity.addPosition(change.uptimeMillis, pos)

                            when (axis) {
                                Axis.Undecided -> {
                                    // Claim the gesture early (before the screen-wide swipe-down handler reaches
                                    // its own threshold), but not on tiny jitters, so double-taps still work.
                                    if (max(abs(totalX), abs(totalY)) > slop * 0.5f) change.consume()
                                    if (max(abs(totalX), abs(totalY)) > slop) {
                                        if (abs(totalX) > abs(totalY)) startSideways(totalX) else startVertical(totalY)
                                    }
                                }

                                Axis.Sideways -> {
                                    change.consume()
                                    // Barely moved sideways but clearly pulling down: it's a close instead.
                                    if (abs(offset.value) < switchLimit && totalY > slop * 2 && totalY > abs(totalX) * 1.5f) {
                                        springBack()
                                        if (wasArmed != 0) wasArmed = 0
                                        startVertical(totalY)
                                        continue
                                    }
                                    val nextValue = sidewaysTarget(offset.value, dx)
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) { offset.snapTo(nextValue) }
                                    // A small tick when crossing the "release to change" point, either way.
                                    val armedNow = when {
                                        nextValue <= -currentThreshold && hasNext -> -1
                                        nextValue >= currentThreshold && hasPrevious -> 1
                                        else -> 0
                                    }
                                    if (armedNow != wasArmed) {
                                        haptics.performHapticFeedback(
                                            if (armedNow != 0) HapticFeedbackType.SegmentTick else HapticFeedbackType.SegmentFrequentTick,
                                        )
                                        wasArmed = armedNow
                                    }
                                }

                                Axis.Vertical -> {
                                    change.consume()
                                    // Player pulled down only a little, but the finger is clearly going sideways:
                                    // put the player back and change song instead of cancelling.
                                    if (pulledDown < switchLimit && abs(totalX) > slop * 2 && abs(totalX) > abs(totalY) * 1.5f) {
                                        verticalAbandon()
                                        startSideways(totalX)
                                        continue
                                    }
                                    pulledDown += dy
                                    verticalDrag(dy)
                                }
                            }
                        }

                        if (!finished) {
                            finished = true
                            when (axis) {
                                Axis.Sideways -> {
                                    val x0 = offset.value
                                    val vx = sideVelocity.calculateVelocity().x
                                    val direction = when {
                                        x0 <= -currentThreshold && hasNext -> -1
                                        x0 >= currentThreshold && hasPrevious -> 1
                                        // A quick small flick counts too, in the direction the cover moved.
                                        vx < -flingVelocity && x0 < -minFlingDistance && hasNext -> -1
                                        vx > flingVelocity && x0 > minFlingDistance && hasPrevious -> 1
                                        else -> 0
                                    }
                                    if (direction != 0) commit(direction, vx) else springBack()
                                }

                                Axis.Vertical -> verticalEnd(downVelocity.calculateVelocity().y)
                                Axis.Undecided -> Unit
                            }
                        }
                    } finally {
                        // Gesture cancelled from outside: never leave the cover or the player half-way.
                        if (!finished) {
                            when (axis) {
                                Axis.Sideways -> if (!committing) springBack()
                                Axis.Vertical -> verticalEnd(0f)
                                Axis.Undecided -> Unit
                            }
                        }
                    }
                }
            },
    ) {
        // The covers: previous, current and next, each tied to its song (key) so the same cover keeps
        // its loaded picture when it becomes the current song mid-slide. How each one looks depends
        // only on where it is on screen, so nothing jumps when the song switches during the slide.
        // Side covers stay composed (invisible at rest), so their pictures are ready before you swipe.
        val slots = listOfNotNull(previous?.let { it to -1 }, song to 0, next?.let { it to 1 })
        slots.forEach { (s, slot) ->
            key(s.id) {
                val itemX = x + slot * step
                // 0 = centred, 1 = one full slot to the side.
                val d = (abs(itemX) / step).coerceIn(0f, 1f)
                Box(
                    Modifier
                        .fillMaxSize()
                        // The cover nearer the centre is always drawn on top.
                        .zIndex(1f - d)
                        .graphicsLayer {
                            translationX = itemX
                            val sc = lerp(1f, 0.86f, d)
                            scaleX = sc
                            scaleY = sc
                            alpha = (1f - d * d).coerceIn(0f, 1f)
                        }
                        .clip(shape),
                ) {
                    Artwork(covers.artworkFor(s), Modifier.fillMaxSize(), shape, loadSizePx = 1024)
                }
            }
        }

        // Double-tap left/right half to skip back/forward 10 s. Stays put while covers slide.
        // zIndex above the covers (which use up to 1f), or the bubble would be hidden under the cover.
        Box(Modifier.fillMaxSize().zIndex(2f).clip(shape)) {
            DoubleTapSeek(enabled = enabled && x == 0f && !committing, onSeek = onSeek)
        }
    }
}

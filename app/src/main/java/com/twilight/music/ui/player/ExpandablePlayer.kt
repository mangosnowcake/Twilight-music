package com.twilight.music.ui.player

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.ui.res.stringResource
import com.twilight.music.R
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.twilight.music.container
import com.twilight.music.data.formatDuration
import com.twilight.music.playback.SleepTimerState
import androidx.compose.ui.graphics.Color
import com.twilight.music.ui.components.glass
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.util.lerp
import com.twilight.music.data.Library
import com.twilight.music.data.Song
import com.twilight.music.data.artworkFor
import com.twilight.music.playback.PlayerConnection
import com.twilight.music.playback.PlayerState
import com.twilight.music.ui.components.Artwork
import com.twilight.music.ui.components.LocalCovers
import com.twilight.music.ui.components.MiniArtSize
import com.twilight.music.ui.components.MiniArtStart
import com.twilight.music.ui.components.MiniArtTop
import com.twilight.music.ui.components.MiniPlayerContent
import com.twilight.music.ui.components.MiniPlayerHorizontalMargin
import com.twilight.music.ui.components.MiniPlayerVerticalMargin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * How open the player is: 0 = mini player pill, 1 = full Now Playing screen.
 * Every way of opening or closing (tap, swipe, close button, back gesture) moves this one value.
 * Taps always move at the same pace; a swipe carries on at the speed of the finger.
 */
@Stable
class PlayerSheetState internal constructor(private val scope: CoroutineScope) {
    // Bounded, so a fast flick stops cleanly at the end instead of running past it.
    internal val progress = Animatable(0f).apply { updateBounds(0f, 1f) }

    /** Where the player is heading: 0f closed or 1f open. */
    var target by mutableFloatStateOf(0f)
        private set

    val fraction: Float get() = progress.value
    val isOpen: Boolean get() = target == 1f

    fun expand() = animateTo(1f)
    fun collapse() = animateTo(0f)

    fun snapClosed() {
        target = 0f
        scope.launch { progress.snapTo(0f) }
    }

    internal fun animateTo(value: Float) {
        target = value
        scope.launch { progress.animateTo(value, Motion) }
    }

    /**
     * Finishes a swipe at the pace of the finger: a quick flick snaps to the end, a slow drag glides there.
     * [velocity] is in screens per second (positive = opening).
     */
    private fun fling(value: Float, velocity: Float) {
        target = value
        // Only speed towards where it's heading counts; a swipe that's being undone returns gently.
        val speed = (if (value == 1f) velocity else -velocity).coerceIn(0f, MAX_SPEED)
        // How long a spring takes depends on the square root of its stiffness, so this makes the time
        // shrink evenly as the finger gets faster.
        val pace = SLOW_PACE + PACE_PER_SPEED * speed
        scope.launch {
            progress.animateTo(
                value,
                spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = pace * pace, visibilityThreshold = 0.001f),
                initialVelocity = velocity,
            )
        }
    }

    /** Follows a finger or back gesture directly, without animation. */
    internal fun follow(value: Float) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) { progress.snapTo(value.coerceIn(0f, 1f)) }
    }

    /** Finishes a swipe: fast flicks win; otherwise go to whichever end is closer. */
    /**
     * Finishes a swipe. [startedOpen] is where the swipe began; [velocity] is in "screens per second"
     * (positive = opening).
     *
     * A short, deliberate pull is enough (about an eighth of the way), and a quick flick in the same
     * direction always counts. Only a clearly strong flick back the other way cancels, so the small
     * wiggle your finger makes when lifting off can't undo the swipe.
     */
    internal fun settle(velocity: Float, startedOpen: Boolean) {
        val p = progress.value
        val to = if (startedOpen) {
            val pulledDown = 1f - p
            when {
                velocity < -FLICK && pulledDown > MIN_FLICK_DISTANCE -> 0f // quick small flick down
                velocity > STRONG_FLICK_BACK -> 1f                     // clearly pushed back up
                pulledDown > COMMIT_DISTANCE -> 0f                     // pulled far enough
                else -> 1f
            }
        } else {
            when {
                velocity > FLICK && p > MIN_FLICK_DISTANCE -> 1f
                velocity < -STRONG_FLICK_BACK -> 0f
                p > COMMIT_DISTANCE -> 1f
                else -> 0f
            }
        }
        fling(to, velocity)
    }

    private companion object {
        const val COMMIT_DISTANCE = 0.12f
        const val FLICK = 0.4f
        const val MIN_FLICK_DISTANCE = 0.02f
        const val STRONG_FLICK_BACK = 3f

        /** Speeds are in screens per second. A slow drag settles in about 0.6 s, a fast flick in under 0.3 s. */
        const val MAX_SPEED = 7f
        const val SLOW_PACE = 12f
        const val PACE_PER_SPEED = 6f
        val Motion = spring<Float>(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.001f)
    }
}

@Composable
fun rememberPlayerSheetState(): PlayerSheetState {
    val scope = rememberCoroutineScope()
    return remember { PlayerSheetState(scope) }
}

/** Remembers the two layouts we measure, so the big cover position can be worked out. */
private class ArtTracker {
    var layer: LayoutCoordinates? = null
    var art: LayoutCoordinates? = null
    var bounds by mutableStateOf<Rect?>(null)

    fun update() {
        val l = layer
        val a = art
        if (l != null && a != null && l.isAttached && a.isAttached) {
            val r = l.localBoundingBoxOf(a, clipBounds = false)
            if (r != bounds) bounds = r
        }
    }
}

/**
 * The mini player and the Now Playing screen as one surface that grows and shrinks.
 *
 * As it opens: the pill's background stretches to fill the screen, the small cover flies to the
 * big cover's spot, the pill's text and buttons fade out and Now Playing fades in.
 *
 * @param slot where the bottom bar reserved space for the pill, in root coordinates.
 */
@Composable
fun ExpandablePlayer(
    sheet: PlayerSheetState,
    slot: Rect,
    hazeState: HazeState,
    song: Song,
    library: Library,
    playerState: PlayerState,
    connection: PlayerConnection,
    onArtist: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
) {
    // System back gesture: shrink along with the finger, then finish closing the same way the
    // close button does. Cancelling the gesture springs back open.
    PredictiveBackHandler(enabled = sheet.isOpen) { events ->
        try {
            events.collect { e -> sheet.follow(1f - e.progress * 0.5f) }
            sheet.collapse()
        } catch (e: CancellationException) {
            sheet.expand()
        }
    }

    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val covers = LocalCovers.current
    val tracker = remember { ArtTracker() }
    val carousel = remember { CarouselController() }
    val sleepState by LocalContext.current.container.sleepTimer.state.collectAsStateWithLifecycle()

    // True from the moment a cover swipe is released until the new song has arrived,
    // so the title can start blurring together with the sliding covers.
    var songChanging by remember { mutableStateOf(false) }
    LaunchedEffect(song.id) { songChanging = false }
    // Never leave the title blurred: give up waiting after a moment, whatever happened.
    LaunchedEffect(songChanging) {
        if (songChanging) {
            delay(2500)
            songChanging = false
        }
    }

    // The pill's glass look (Pixel-style): strong blur, faint tint, a touch of grain.
    val glassTint = colors.surfaceContainerHighest.copy(alpha = 0.55f)
    // The pages have no background of their own (the app window paints it), so the blur needs
    // this solid base color, or the sharp page would show straight through the glass.
    val glassBase = colors.surface
    val glassStyle = remember(glassTint, glassBase) {
        HazeBlurStyle {
            backgroundColor(glassBase)
            blurRadius(28.dp)
            noiseFactor(0.08f)
            colorEffects(listOf(HazeColorEffect.tint(glassTint)))
        }
    }

    // Runs once each time the mini player appears (e.g. you start music after nothing was playing).
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow))
    }


    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenW = constraints.maxWidth
        val screenH = constraints.maxHeight
        val px = { d: androidx.compose.ui.unit.Dp -> with(density) { d.toPx() } }

        val pill = Rect(
            slot.left + px(MiniPlayerHorizontalMargin),
            slot.top + px(MiniPlayerVerticalMargin),
            slot.right - px(MiniPlayerHorizontalMargin),
            slot.bottom - px(MiniPlayerVerticalMargin),
        )
        val full = Rect(0f, 0f, screenW.toFloat(), screenH.toFloat())
        // The spring may overshoot a touch past 0 or 1; geometry must stay in range (negative corners crash).
        val p = sheet.fraction.coerceIn(0f, 1f)

        // Background shape: pill -> whole screen.
        val box = lerp(pill, full, p)
        val pillCorner = px(36.dp)
        val corner = lerp(pillCorner, 0f, p)

        // Cover: small square in the pill -> the big cover's spot on Now Playing.
        val miniArt = Rect(Offset(pill.left + px(MiniArtStart), pill.top + px(MiniArtTop)), Size(px(MiniArtSize), px(MiniArtSize)))
        val bigArt = tracker.bounds ?: Rect(Offset(screenW * 0.06f, screenH * 0.12f), Size(screenW * 0.88f, screenW * 0.88f))
        val art = lerp(miniArt, bigArt, p)
        val artCorner = lerp(px(24.dp), px(36.dp), p)

        // Fades: the pill's content leaves quickly, Now Playing arrives in the second half.
        val miniAlpha = (1f - p / 0.25f).coerceIn(0f, 1f)
        val fullAlpha = ((p - 0.35f) / 0.5f).coerceIn(0f, 1f)

        // Drag: work in screen coordinates (the surface itself moves under the finger).
        val currentPill by rememberUpdatedState(pill)
        val liveMiniArt by rememberUpdatedState(miniArt)
        val liveBigArt by rememberUpdatedState(bigArt)
        val dragRange by rememberUpdatedState(max(pill.top, 1f))

        Box(
            Modifier
                .offset { IntOffset(box.left.roundToInt(), box.top.roundToInt()) }
                .size(with(density) { box.width.toDp() }, with(density) { box.height.toDp() })
                // Pop-up when the mini player first appears: rises, grows and fades in with a little bounce.
                .graphicsLayer {
                    val a = appear.value
                    alpha = a.coerceIn(0f, 1f)
                    val scale = 0.82f + 0.18f * a
                    scaleX = scale
                    scaleY = scale
                    translationY = (1f - a) * 48.dp.toPx()
                }
                .clip(RoundedCornerShape(with(density) { corner.toDp() }))
                .border(1.dp, colors.onSurface.copy(alpha = 0.08f * (1f - p)), RoundedCornerShape(with(density) { corner.toDp() }))
                .pointerInput(sheet) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        fun surfaceTop() = lerp(currentPill.top, 0f, sheet.fraction)
                        fun surfaceLeft() = lerp(currentPill.left, 0f, sheet.fraction)
                        var lastY = down.position.y + surfaceTop()
                        var totalX = 0f
                        var totalY = 0f
                        var lastX = down.position.x + surfaceLeft()
                        var dragging = false
                        var startedOpen = sheet.isOpen
                        val velocity = VelocityTracker()
                        velocity.addPosition(down.uptimeMillis, Offset(0f, lastY))
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val y = change.position.y + surfaceTop()
                            val x = change.position.x + surfaceLeft()
                            val dy = y - lastY
                            val dx = x - lastX
                            lastY = y
                            lastX = x
                            if (!dragging) {
                                if (change.isConsumed) break // a child (e.g. the seek bar) took this gesture
                                totalX += dx
                                totalY += dy
                                val slop = viewConfiguration.touchSlop
                                // Only give up when it's clearly sideways (the cover swipe uses the same rule);
                                // a slightly diagonal pull still counts as up/down.
                                if (abs(totalX) > slop && abs(totalX) > abs(totalY) * 1.2f) break
                                if (abs(totalY) > slop && abs(totalY) >= abs(totalX) * 0.8f) {
                                    dragging = true
                                    startedOpen = sheet.isOpen
                                }
                            }
                            if (dragging) {
                                change.consume()
                                velocity.addPosition(change.uptimeMillis, Offset(0f, y))
                                sheet.follow(sheet.fraction - dy / dragRange)
                            }
                        }
                        if (dragging) sheet.settle(-velocity.calculateVelocity().y / dragRange, startedOpen)
                    }
                }
                .then(
                    if (p == 0f) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { sheet.expand() }
                    } else {
                        Modifier
                    },
                ),
        ) {
            // Frosted glass: blur whatever scrolls behind the pill, with a light see-through tint. As it opens
            // into Now Playing a solid background fades in over it; fully open, the blur isn't needed at all.
            Box(
                Modifier
                    .matchParentSize()
                    .then(if (p < 1f) Modifier.hazeBlur(HazeInput.Sources(hazeState), glassStyle) else Modifier)
                    .background(colors.surface.copy(alpha = p)),
            )

            // Now Playing, laid out at full-screen size. Kept off-screen while closed so it can't be tapped,
            // but still measured so we always know where the big cover goes.
            Box(
                Modifier
                    .layout { measurable, c ->
                        val placeable = measurable.measure(Constraints.fixed(screenW, screenH))
                        layout(c.maxWidth, c.maxHeight) {
                            placeable.place(0, if (p > 0f) 0 else screenH * 2)
                        }
                    }
                    .onGloballyPositioned { tracker.layer = it; tracker.update() }
                    .graphicsLayer { alpha = fullAlpha },
            ) {
                NowPlayingScreen(
                    library = library,
                    playerState = playerState,
                    onCollapse = sheet::collapse,
                    onArtist = onArtist,
                    onAddToPlaylist = onAddToPlaylist,
                    onArtworkPlaced = { tracker.art = it; tracker.update() },
                    songChanging = songChanging,
                    visible = p > 0f,
                    onNextClick = { if (!carousel.skip(-1)) connection.next() },
                    onPreviousClick = {
                        // Like most players: past 3 s, ⏮ restarts the song instead of going back.
                        if (connection.currentPositionMs > 3000 || !carousel.skip(1)) connection.previous()
                    },
                )
            }

            if (miniAlpha > 0f) {
                MiniPlayerContent(
                    song = song,
                    state = playerState,
                    connection = connection,
                    modifier = Modifier
                        .size(with(density) { pill.width.toDp() }, with(density) { pill.height.toDp() })
                        .graphicsLayer { alpha = miniAlpha },
                )
            }

            // The flying cover, on top of everything. Once fully open it can be swiped sideways
            // to change song (see CoverCarousel).
            val artShape = RoundedCornerShape(with(density) { artCorner.toDp() })
            CoverCarousel(
                art = art.translate(-box.left, -box.top),
                shape = artShape,
                song = song,
                previous = playerState.previousSongId?.let { library.songsById[it] },
                next = playerState.nextSongId?.let { library.songsById[it] },
                enabled = p == 1f && sheet.isOpen,
                onSkipNext = connection::skipToNextSong,
                onSkipPrevious = connection::skipToPreviousSong,
                onChangeStarted = { songChanging = true },
                onChangeCancelled = { songChanging = false },
                controller = carousel,
                onSeek = connection::seekBy,
                // Where the cover is on screen right now (it moves while the player is pulled down).
                screenOrigin = {
                    val f = sheet.fraction.coerceIn(0f, 1f)
                    Offset(lerp(liveMiniArt.left, liveBigArt.left, f), lerp(liveMiniArt.top, liveBigArt.top, f))
                },
                // Pulling down on the cover closes the player, exactly like anywhere else.
                onVerticalDrag = { dy -> sheet.follow(sheet.fraction - dy / dragRange) },
                onVerticalEnd = { vy -> sheet.settle(-vy / dragRange, startedOpen = true) },
                onVerticalAbandon = { sheet.expand() },
            )
        }

        // Sleep timer badge: a small frosted-amber pill just above the mini player's right end
        // (with a gap, so it never covers the mini player itself).
        // Shown whenever a timer runs. It is NOT hidden while the player is open: it just fades with the
        // mini player's contents (alpha below), so collapsing never restarts its entrance animation.
        val timerVisible = sleepState != SleepTimerState.Off
        // The pill's real height. Its container must be exactly this tall: while fading, the pill is drawn
        // into a layer the size of the container, and anything taller would be cut off.
        val badgeHeight = 36.dp
        Box(
            Modifier
                // Always drawn above the player surface, and attached to its top edge: while Now Playing
                // shrinks into the mini player the surface is taller than the pill, so a fixed spot would
                // be covered (cut off). Riding on the edge keeps it fully visible the whole way.
                .zIndex(1f)
                .offset {
                    IntOffset(box.left.roundToInt(), (box.top - px(badgeHeight) - px(8.dp)).roundToInt())
                }
                .size(with(density) { (box.width - px(6.dp)).toDp() }, badgeHeight)
                .graphicsLayer {
                    val a = appear.value
                    alpha = miniAlpha * a.coerceIn(0f, 1f)
                    translationY = (1f - a) * 48.dp.toPx()
                },
            contentAlignment = Alignment.CenterEnd,
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = timerVisible,
                // Fade only. Scaling a frosted-glass element makes its blur draw out of place (clipped).
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(180)),
            ) {
                val remaining = rememberSleepRemaining(sleepState)
                // Don't let the tap target stretch the pill to 48dp (the tap area is still comfortable).
                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                Surface(
                    onClick = { sheet.expand() },
                    shape = CircleShape,
                    // Transparent surface: the glass below provides the (amber-tinted, blurred) fill.
                    color = Color.Transparent,
                    contentColor = colors.onTertiaryContainer,
                    modifier = Modifier
                        .clip(CircleShape)
                        .glass(hazeState, tint = colors.tertiaryContainer.copy(alpha = 0.72f))
                        .border(1.dp, colors.tertiary.copy(alpha = 0.55f), CircleShape),
                ) {
                    Row(
                        Modifier.height(badgeHeight).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Bedtime, contentDescription = stringResource(R.string.sleep_timer), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            when (sleepState) {
                                is SleepTimerState.Running -> formatDuration(remaining)
                                else -> stringResource(R.string.end_of_song)
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                }
            }
        }
    }
}

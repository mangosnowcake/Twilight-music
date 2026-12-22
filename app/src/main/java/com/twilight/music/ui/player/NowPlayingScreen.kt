package com.twilight.music.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.res.stringResource
import com.twilight.music.R
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.material3.IconButton
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.animation.Crossfade
import com.twilight.music.ui.components.BlurredBackdrop
import com.twilight.music.ui.components.supportsBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.State
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.TransformOrigin
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.twilight.music.container
import com.twilight.music.data.Library
import com.twilight.music.data.Song
import com.twilight.music.data.artworkFor
import com.twilight.music.data.formatDuration
import com.twilight.music.playback.PlayerState
import com.twilight.music.playback.SleepTimerState
import com.twilight.music.ui.components.Artwork
import com.twilight.music.ui.components.LocalCovers
import com.twilight.music.ui.components.PlayPauseButton
import com.twilight.music.ui.components.WavySeekBar
import com.twilight.music.ui.components.rememberPlaybackPosition

@Composable
fun NowPlayingScreen(
    library: Library,
    playerState: PlayerState,
    onCollapse: () -> Unit,
    onArtist: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    /**
     * Reports where the big cover belongs. The cover itself is drawn by [ExpandablePlayer],
     * so it can fly between the mini player and this spot.
     */
    onArtworkPlaced: (LayoutCoordinates) -> Unit = {},
    /** A cover swipe was released and the next song is on its way: start blurring the text. */
    songChanging: Boolean = false,
    /** ⏮ / ⏭ actions; ExpandablePlayer routes them through the cover carousel. */
    onPreviousClick: () -> Unit = {},
    onNextClick: () -> Unit = {},
    /** False while the player is closed. It stays built (so opening is instant) but stops animating. */
    visible: Boolean = true,
) {
    val context = LocalContext.current
    val container = context.container
    val player = container.player
    val song = playerState.currentSongId?.let { library.songsById[it] }
    val covers = LocalCovers.current
    val colors = MaterialTheme.colorScheme

    // Leave this screen if playback stops entirely (e.g. queue cleared).
    LaunchedEffect(song == null, library.loaded) { if (song == null && library.loaded && playerState.connected) onCollapse() }
    if (song == null) return

    val artwork = covers.artworkFor(song)

    // Tint the background with the main color of the cover.
    var accent by remember { mutableStateOf<Color?>(null) }
    // What the blurred background shows: the cover, or null when the song has none (then a gradient).
    // Only changes once the new cover has loaded (or failed), so two songs without covers in a row
    // keep the gradient instead of flashing empty in between.
    var backdropArt by remember { mutableStateOf<Any?>(artwork) }
    LaunchedEffect(artwork) {
        val result = context.imageLoader.execute(
            ImageRequest.Builder(context).data(artwork).size(128).allowHardware(false).build(),
        )
        backdropArt = if (result is SuccessResult) artwork else null
        val bitmap = (result as? SuccessResult)?.image?.toBitmap()
        // Off the main thread, so a song change never costs a frame.
        accent = withContext(Dispatchers.Default) {
            bitmap?.let { bmp ->
                val palette = Palette.from(bmp).generate()
                val swatch = palette.vibrantSwatch ?: palette.dominantSwatch
                swatch?.rgb?.let { Color(it) }
            }
        }
    }
    val tint by animateColorAsState(accent ?: colors.primary, tween(600), label = "accent")

    val sleepState by container.sleepTimer.state.collectAsStateWithLifecycle()
    var showQueue by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }

    val position = rememberPlaybackPosition(player, playerState, visible)
    val duration = playerState.durationMs.takeIf { it > 0 } ?: song.durationMs

    Box(
        Modifier
            .fillMaxSize()
            .background(colors.surface),
    ) {
        // Backdrop: the cover, enlarged and heavily blurred (Android 12+), under a theme-colored scrim
        // that keeps text readable. Older phones get the cover's main color as a soft wash instead.
        if (supportsBlur) {
            Crossfade(targetState = backdropArt, animationSpec = tween(600), label = "backdrop") { art ->
                // Songs without a cover get a soft gradient of the theme's colors instead.
                if (art == null) DefaultBackdrop(Modifier.fillMaxSize())
                else BlurredBackdrop(art, Modifier.fillMaxSize(), blur = 90.dp, alpha = 0.75f, scale = 1.4f)
            }
            // The scrim is lighter over the theme gradient: there's no busy picture to calm down, and the
            // gradient's soft colors would mostly disappear under the full scrim.
            val scrim by animateFloatAsState(if (backdropArt != null) 1f else 0.35f, tween(600), label = "scrim")
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to colors.surface.copy(alpha = 0.35f * scrim),
                            0.45f to colors.surface.copy(alpha = 0.55f * scrim),
                            1f to colors.surface.copy(alpha = 0.92f * scrim),
                        ),
                    ),
            )
        } else if (backdropArt == null) {
            DefaultBackdrop(Modifier.fillMaxSize())
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.45f), tint.copy(alpha = 0.08f), Color.Transparent))),
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCollapse) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = stringResource(R.string.close_player), modifier = Modifier.size(30.dp))
                }
                // Fixed heights everywhere around the cover: Japanese, Chinese, Korean or emoji text uses
                // fonts with taller lines, which would otherwise squeeze the cover and shift it up.
                Column(Modifier.weight(1f).height(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    FixedLineText(stringResource(R.string.playing_from), MaterialTheme.typography.labelSmall, colors.onSurfaceVariant, 16.dp)
                    SongText(song.album, songChanging, MaterialTheme.typography.labelLarge, LocalContentColor.current, 24.dp)
                }
                // Mirrors the close button on the left.
                IconButton(onClick = { onAddToPlaylist(song) }) {
                    Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = stringResource(R.string.action_add_to_playlist))
                }
            }

            // Artwork: takes the free space.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val side = minOf(maxWidth, maxHeight)
                // Empty placeholder: the cover is drawn on top by ExpandablePlayer.
                Box(Modifier.size(side).onGloballyPositioned(onArtworkPlaced))
            }

            Spacer(Modifier.height(28.dp))

            // Title + artist, lined up with the cover and seek bar, and the like button at the end of the line.
            val liked by container.likes.liked.collectAsStateWithLifecycle()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SongText(song.title, songChanging, MaterialTheme.typography.headlineSmall, LocalContentColor.current, 36.dp, alignStart = true)
                    // Tap the artist to open their page.
                    SongText(
                        song.artist, songChanging, MaterialTheme.typography.titleMedium, colors.onSurfaceVariant, 28.dp,
                        alignStart = true,
                        textModifier = Modifier.clickable(onClickLabel = stringResource(R.string.action_go_to_artist)) { onArtist(song) },
                    )
                }
                Spacer(Modifier.width(8.dp))
                LikeButton(liked = song.id in liked, onClick = { container.likes.toggle(song.id) })
            }

            Spacer(Modifier.height(20.dp))

            WavySeekBar(
                progress = { if (duration > 0) position.value.toFloat() / duration else 0f },
                playing = playerState.isPlaying,
                onSeek = { player.seekTo((it * duration).toLong()) },
                visible = visible,
            )
            Row(Modifier.fillMaxWidth()) {
                PositionText(position)
                Spacer(Modifier.weight(1f))
                Text(formatDuration(duration), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }

            Spacer(Modifier.height(12.dp))

            // Main controls
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModeToggle(
                    icon = Icons.Rounded.Shuffle,
                    label = stringResource(R.string.shuffle),
                    on = playerState.shuffle,
                    onClick = player::toggleShuffle,
                )

                IconButton(onClick = onPreviousClick, modifier = Modifier.size(64.dp), shapes = IconButtonDefaults.shapes()) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.previous), modifier = Modifier.size(40.dp))
                }

                PlayPauseButton(playerState.isPlaying, player::togglePlayPause, 84.dp)

                IconButton(onClick = onNextClick, modifier = Modifier.size(64.dp), shapes = IconButtonDefaults.shapes()) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.next), modifier = Modifier.size(40.dp))
                }

                ModeToggle(
                    icon = if (playerState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    label = stringResource(R.string.repeat),
                    on = playerState.repeatMode != Player.REPEAT_MODE_OFF,
                    onClick = player::cycleRepeat,
                )
            }

            Spacer(Modifier.height(24.dp))

            // Secondary actions: sleep timer + queue, kept quiet so the controls above stand out.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val sleepActive = sleepState != SleepTimerState.Off
                // As plain text it's nudged out so its icon lines up with the title above; as the amber pill
                // it moves back in so the pill itself lines up instead.
                val sleepShift by animateDpAsState(if (sleepActive) 0.dp else (-12).dp, tween(400), label = "sleepShift")
                SleepTimerButton(
                    active = sleepActive,
                    visible = visible,
                    label = sleepLabel(sleepState),
                    onClick = { showSleep = true },
                    modifier = Modifier.height(44.dp).offset(x = sleepShift),
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = { showQueue = true },
                    modifier = Modifier.height(44.dp).offset(x = 12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, Modifier.size(20.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.queue))
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showQueue) QueueSheet(library, playerState, onDismiss = { showQueue = false })
    if (showSleep) SleepTimerSheet(onDismiss = { showSleep = false })
}

/** The elapsed time under the seek bar. Its own small composable, so a tick redraws only this text. */
@Composable
private fun PositionText(position: State<Long>) {
    Text(formatDuration(position.value), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** stringResource(R.string.sleep_timer), "12:34" or stringResource(R.string.end_of_song). */
@Composable
private fun sleepLabel(state: SleepTimerState): String {
    val remaining = rememberSleepRemaining(state)
    return when (state) {
        SleepTimerState.Off -> stringResource(R.string.sleep_timer)
        SleepTimerState.EndOfTrack -> stringResource(R.string.end_of_song)
        is SleepTimerState.Running -> formatDuration(remaining)
    }
}

/**
 * One line of scrolling text in a box of fixed height, so any language or font
 * takes exactly the same room.
 */
@Composable
private fun FixedLineText(
    text: String,
    style: TextStyle,
    color: Color,
    height: Dp,
    textModifier: Modifier = Modifier,
    alignStart: Boolean = false,
) {
    Box(
        Modifier.fillMaxWidth().height(height).clipToBounds(),
        contentAlignment = if (alignStart) Alignment.CenterStart else Alignment.Center,
    ) {
        Text(
            text,
            style = style,
            color = color,
            maxLines = 1,
            textAlign = if (alignStart) TextAlign.Start else TextAlign.Center,
            modifier = textModifier.basicMarquee(),
        )
    }
}

/**
 * Song text that changes smoothly: the old text blurs and fades out while the new one comes in
 * from a blur. While [changing] (a cover swipe is landing) the current text already starts to blur,
 * so the text and the sliding covers move together.
 */
@Composable
private fun SongText(
    text: String,
    changing: Boolean,
    style: TextStyle,
    color: Color,
    height: Dp,
    /** Applied to the text itself (e.g. to make it tappable). */
    textModifier: Modifier = Modifier,
    alignStart: Boolean = false,
) {
    val preBlur by animateDpAsState(if (changing) 8.dp else 0.dp, tween(180), label = "preBlur")
    val preAlpha by animateFloatAsState(if (changing) 0.35f else 1f, tween(180), label = "preAlpha")
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            fadeIn(tween(260, delayMillis = 90)) togetherWith fadeOut(tween(160)) using SizeTransform(clip = false)
        },
        label = "songText",
    ) { shown ->
        // Blur in from 10dp to sharp (and out the same way). Blur needs Android 12+; older phones just fade.
        val blur by transition.animateDp(
            transitionSpec = { tween(if (targetState == EnterExitState.Visible) 300 else 160) },
            label = "blur",
        ) { state -> if (state == EnterExitState.Visible) 0.dp else 10.dp }
        val isCurrent = shown == text
        Box(
            Modifier
                .graphicsLayer { alpha = if (isCurrent) preAlpha else 1f }
                .blur(if (isCurrent) maxOf(blur, preBlur) else blur, BlurredEdgeTreatment.Unbounded),
        ) {
            FixedLineText(shown, style, color, height, textModifier, alignStart)
        }
    }
}

/**
 * The heart, with a little show each way.
 * Liking: it squashes, then springs up past full size with a wobble, while a ring and a burst of
 * colored dots fly out. Unliking: it deflates (wide and flat), tilts and droops, then settles back
 * while a few grey crumbs fall away.
 */
@Composable
private fun LikeButton(liked: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val scaleX = remember { Animatable(1f) }
    val scaleY = remember { Animatable(1f) }
    val tilt = remember { Animatable(0f) }
    val droop = remember { Animatable(0f) }
    // 0 → 1 while the particles fly; at 1 nothing is drawn.
    val burst = remember { Animatable(1f) }
    var burstIsLike by remember { mutableStateOf(true) }
    val tint by animateColorAsState(if (liked) colors.primary else colors.onSurfaceVariant, tween(250), label = "heart")

    fun like() {
        burstIsLike = true
        val bouncy = spring<Float>(dampingRatio = 0.3f, stiffness = Spring.StiffnessMediumLow)
        scope.launch { scaleX.snapTo(0.55f); scaleX.animateTo(1f, bouncy) }
        scope.launch { scaleY.snapTo(0.45f); scaleY.animateTo(1f, bouncy) }
        scope.launch { tilt.snapTo(-22f); tilt.animateTo(0f, spring(dampingRatio = 0.25f, stiffness = Spring.StiffnessLow)) }
        scope.launch { burst.snapTo(0f); burst.animateTo(1f, tween(650, easing = LinearOutSlowInEasing)) }
    }

    fun unlike() {
        burstIsLike = false
        val settle = spring<Float>(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium)
        scope.launch { scaleX.animateTo(1.3f, tween(100)); scaleX.animateTo(1f, settle) }
        scope.launch { scaleY.animateTo(0.65f, tween(100)); scaleY.animateTo(1f, settle) }
        scope.launch { tilt.animateTo(16f, tween(100)); tilt.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = Spring.StiffnessMediumLow)) }
        scope.launch { droop.animateTo(1f, tween(100)); droop.animateTo(0f, settle) }
        scope.launch { burst.snapTo(0f); burst.animateTo(1f, tween(550, easing = LinearOutSlowInEasing)) }
    }

    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        // The particles, drawn around (and past the edges of) the button.
        val dotA = colors.primary
        val dotB = colors.tertiary
        val crumb = colors.onSurfaceVariant
        Canvas(Modifier.matchParentSize()) {
            val p = burst.value
            if (p >= 1f) return@Canvas
            val fade = 1f - p
            if (burstIsLike) {
                drawCircle(
                    dotA,
                    radius = size.minDimension * (0.25f + 0.5f * p),
                    alpha = fade * 0.5f,
                    style = Stroke(width = 3.dp.toPx() * fade),
                )
                // Dots start just outside the heart and fly out, alternating long and short throws,
                // quickly fading in so they don't appear as a ring of beads.
                val appear = (p / 0.12f).coerceAtMost(1f)
                repeat(8) { i ->
                    val angle = Math.toRadians(i * 45.0 + 22.5)
                    val reach = if (i % 2 == 0) 0.75f else 0.5f
                    val dist = size.minDimension * (0.4f + reach * p)
                    drawCircle(
                        if (i % 2 == 0) dotA else dotB,
                        radius = (if (i % 2 == 0) 3.5f else 2.5f).dp.toPx() * fade + 0.5.dp.toPx(),
                        center = center + Offset((cos(angle) * dist).toFloat(), (sin(angle) * dist).toFloat()),
                        alpha = fade * appear,
                    )
                }
            } else {
                repeat(4) { i ->
                    val spread = (i - 1.5f) * 5.dp.toPx() * (1f + p)
                    val fall = 8.dp.toPx() + p * (16 + 6 * (i % 2)).dp.toPx()
                    drawCircle(crumb, radius = 3.dp.toPx() * fade + 0.5.dp.toPx(), center = center + Offset(spread, fall), alpha = fade)
                }
            }
        }
        IconButton(
            onClick = {
                if (liked) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    unlike()
                } else {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    like()
                }
                onClick()
            },
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (liked) stringResource(R.string.unlike) else stringResource(R.string.like),
                tint = tint,
                modifier = Modifier
                    .size(28.dp)
                    .graphicsLayer {
                        this.scaleX = scaleX.value
                        this.scaleY = scaleY.value
                        rotationZ = tilt.value
                        translationY = droop.value * 4.dp.toPx()
                        // Squash from the bottom, like the heart is sitting on something.
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    },
            )
        }
    }
}

/**
 * Shuffle / repeat: a plain icon that turns the theme color when on, with a small dot underneath
 * so "on" doesn't rely on color alone.
 */
@Composable
private fun ModeToggle(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tint by animateColorAsState(if (on) colors.primary else colors.onSurfaceVariant, tween(200), label = "modeTint")
    val dot by animateFloatAsState(if (on) 1f else 0f, tween(200), label = "modeDot")
    val state = stringResource(if (on) R.string.state_on else R.string.state_off)
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .semantics {
                stateDescription = state
            },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, tint = tint)
            Box(
                Modifier
                    .offset(y = 16.dp)
                    .size(4.dp)
                    .graphicsLayer { alpha = dot; scaleX = dot; scaleY = dot }
                    .clip(CircleShape)
                    .background(colors.primary),
            )
        }
    }
}

/**
 * The Sleep timer button. While a timer is running it fills with a slowly flowing gradient of the
 * theme's colors (amber into the main color and back), so it's clear at a glance that it's on.
 */
@Composable
private fun SleepTimerButton(active: Boolean, visible: Boolean, label: String, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val content by animateColorAsState(if (active) colors.onTertiary else colors.onSurfaceVariant, tween(400), label = "sleepFg")
    val fill by animateFloatAsState(if (active) 1f else 0f, tween(400), label = "sleepFill")
    // 0 → 1 over and over: how far the gradient has flowed along the button.
    // Only runs while there's a timer to show.
    val flow = if (active && visible) {
        rememberInfiniteTransition(label = "sleepFlow").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Restart),
            label = "flow",
        )
    } else {
        null
    }
    val gradient = listOf(colors.tertiary, colors.primary, colors.tertiary)
    TextButton(
        onClick = onClick,
        modifier = modifier
            .clip(CircleShape)
            .drawBehind {
                if (fill > 0f) {
                    // A gradient twice the button's width, sliding along; mirrored so it loops seamlessly.
                    val w = size.width
                    val shift = (flow?.value ?: 0f) * 2 * w
                    drawRect(
                        Brush.linearGradient(
                            gradient,
                            start = Offset(shift - w, 0f),
                            end = Offset(shift + w, size.height),
                            tileMode = TileMode.Mirror,
                        ),
                        alpha = fill,
                    )
                }
            },
        colors = ButtonDefaults.textButtonColors(contentColor = content),
        contentPadding = PaddingValues(horizontal = 12.dp),
    ) {
        Icon(Icons.Rounded.Bedtime, null, Modifier.size(20.dp))
        Spacer(Modifier.size(8.dp))
        Text(label)
    }
}

/**
 * Now Playing's background for songs without a cover: soft glows of the theme's colors (main color at
 * the top left, amber at the bottom right, the secondary color across the middle). Follows the palette
 * and light/dark, like the tab pages.
 */
@Composable
private fun DefaultBackdrop(modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val top = colors.primaryContainer.copy(alpha = if (dark) 0.75f else 0.95f)
    val middle = colors.secondaryContainer.copy(alpha = if (dark) 0.5f else 0.7f)
    val bottom = colors.tertiaryContainer.copy(alpha = if (dark) 0.65f else 0.9f)
    Box(
        modifier.drawBehind {
            val w = size.width
            val h = size.height
            drawRect(Brush.radialGradient(listOf(top, Color.Transparent), center = Offset(w * 0.1f, h * 0.08f), radius = h * 0.6f))
            drawRect(Brush.radialGradient(listOf(middle, Color.Transparent), center = Offset(w * 0.9f, h * 0.45f), radius = h * 0.45f))
            drawRect(Brush.radialGradient(listOf(bottom, Color.Transparent), center = Offset(w * 0.2f, h * 0.95f), radius = h * 0.55f))
        },
    )
}

package com.bloom.music.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.bloom.music.ui.components.BlurredBackdrop
import com.bloom.music.ui.components.supportsBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import com.bloom.music.container
import com.bloom.music.data.Library
import com.bloom.music.data.Song
import com.bloom.music.data.artworkFor
import com.bloom.music.data.formatDuration
import com.bloom.music.playback.PlayerState
import com.bloom.music.playback.SleepTimerState
import com.bloom.music.ui.components.Artwork
import com.bloom.music.ui.components.LocalCovers
import com.bloom.music.ui.components.PlayPauseButton
import com.bloom.music.ui.components.WavySeekBar
import com.bloom.music.ui.components.rememberPlaybackPosition

@Composable
fun NowPlayingScreen(
    library: Library,
    playerState: PlayerState,
    onCollapse: () -> Unit,
    onEditCover: (Song) -> Unit,
    onAlbum: (Song) -> Unit,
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
    LaunchedEffect(artwork) {
        val result = context.imageLoader.execute(
            ImageRequest.Builder(context).data(artwork).size(128).allowHardware(false).build(),
        )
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

    val position = rememberPlaybackPosition(player, playerState)
    val duration = playerState.durationMs.takeIf { it > 0 } ?: song.durationMs

    Box(
        Modifier
            .fillMaxSize()
            .background(colors.surface),
    ) {
        // Backdrop: the cover, enlarged and heavily blurred (Android 12+), under a theme-colored scrim
        // that keeps text readable. Older phones get the cover's main color as a soft wash instead.
        if (supportsBlur) {
            Crossfade(targetState = artwork, animationSpec = tween(600), label = "backdrop") { art ->
                BlurredBackdrop(art, Modifier.fillMaxSize(), blur = 90.dp, alpha = 0.75f, scale = 1.4f)
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to colors.surface.copy(alpha = 0.35f),
                            0.45f to colors.surface.copy(alpha = 0.55f),
                            1f to colors.surface.copy(alpha = 0.92f),
                        ),
                    ),
            )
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
                FilledTonalIconButton(onClick = onCollapse) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close player")
                }
                // Fixed heights everywhere around the cover: Japanese, Chinese, Korean or emoji text uses
                // fonts with taller lines, which would otherwise squeeze the cover and shift it up.
                Column(Modifier.weight(1f).height(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    FixedLineText("PLAYING FROM", MaterialTheme.typography.labelSmall, colors.onSurfaceVariant, 16.dp)
                    SongText(song.album, songChanging, MaterialTheme.typography.labelLarge, LocalContentColor.current, 24.dp)
                }
                var menu by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = "More") }
                    DropdownMenu(menu, onDismissRequest = { menu = false }, shape = MaterialTheme.shapes.large) {
                        DropdownMenuItem(
                            text = { Text("Edit song cover") },
                            leadingIcon = { Icon(Icons.Rounded.Image, null) },
                            onClick = { menu = false; onEditCover(song) },
                        )
                        DropdownMenuItem(
                            text = { Text("Add to playlist") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null) },
                            onClick = { menu = false; onAddToPlaylist(song) },
                        )
                        DropdownMenuItem(
                            text = { Text("Go to album") },
                            leadingIcon = { Icon(Icons.Rounded.Album, null) },
                            onClick = { menu = false; onAlbum(song) },
                        )
                        DropdownMenuItem(
                            text = { Text("Go to artist") },
                            leadingIcon = { Icon(Icons.Rounded.Person, null) },
                            onClick = { menu = false; onArtist(song) },
                        )
                    }
                }
            }

            // Artwork: takes the free space.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val side = minOf(maxWidth, maxHeight)
                // Empty placeholder: the cover is drawn on top by ExpandablePlayer.
                Box(Modifier.size(side).onGloballyPositioned(onArtworkPlaced))
            }

            Spacer(Modifier.height(24.dp))

            // Title + artist
            SongText(song.title, songChanging, MaterialTheme.typography.headlineMedium, LocalContentColor.current, 44.dp)
            SongText(song.artist, songChanging, MaterialTheme.typography.titleMedium, colors.onSurfaceVariant, 28.dp)

            Spacer(Modifier.height(16.dp))

            WavySeekBar(
                progress = if (duration > 0) position.toFloat() / duration else 0f,
                playing = playerState.isPlaying,
                onSeek = { player.seekTo((it * duration).toLong()) },
            )
            Row(Modifier.fillMaxWidth()) {
                Text(formatDuration(position), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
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
                FilledIconToggleButton(
                    checked = playerState.shuffle,
                    onCheckedChange = { player.toggleShuffle() },
                    modifier = Modifier.size(48.dp),
                ) { Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle") }

                FilledTonalIconButton(
                    onClick = onPreviousClick,
                    modifier = Modifier.size(64.dp),
                    shapes = IconButtonDefaults.shapes(),
                ) { Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(32.dp)) }

                PlayPauseButton(playerState.isPlaying, player::togglePlayPause, 88.dp)

                FilledTonalIconButton(
                    onClick = onNextClick,
                    modifier = Modifier.size(64.dp),
                    shapes = IconButtonDefaults.shapes(),
                ) { Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(32.dp)) }

                FilledIconToggleButton(
                    checked = playerState.repeatMode != Player.REPEAT_MODE_OFF,
                    onCheckedChange = { player.cycleRepeat() },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        if (playerState.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat",
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // Secondary actions: sleep timer + queue
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SleepTimerButton(
                    active = sleepState != SleepTimerState.Off,
                    label = sleepLabel(sleepState),
                    onClick = { showSleep = true },
                    modifier = Modifier.weight(1f).height(52.dp),
                )
                FilledTonalButton(onClick = { showQueue = true }, modifier = Modifier.weight(1f).height(52.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, Modifier.size(20.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Queue")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showQueue) QueueSheet(library, playerState, onDismiss = { showQueue = false })
    if (showSleep) SleepTimerSheet(onDismiss = { showSleep = false })
}

/** "Sleep timer", "12:34" or "End of song". */
@Composable
private fun sleepLabel(state: SleepTimerState): String {
    val remaining = rememberSleepRemaining(state)
    return when (state) {
        SleepTimerState.Off -> "Sleep timer"
        SleepTimerState.EndOfTrack -> "End of song"
        is SleepTimerState.Running -> formatDuration(remaining)
    }
}

/**
 * One line of scrolling text in a box of fixed height, so any language or font
 * takes exactly the same room.
 */
@Composable
private fun FixedLineText(text: String, style: TextStyle, color: Color, height: Dp) {
    Box(Modifier.fillMaxWidth().height(height).clipToBounds(), contentAlignment = Alignment.Center) {
        Text(
            text,
            style = style,
            color = color,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier.basicMarquee(),
        )
    }
}

/**
 * Song text that changes smoothly: the old text blurs and fades out while the new one comes in
 * from a blur. While [changing] (a cover swipe is landing) the current text already starts to blur,
 * so the text and the sliding covers move together.
 */
@Composable
private fun SongText(text: String, changing: Boolean, style: TextStyle, color: Color, height: Dp) {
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
            FixedLineText(shown, style, color, height)
        }
    }
}

/**
 * The Sleep timer button. While a timer is running it turns amber (the theme's tertiary color)
 * and a soft glow of the same color slowly pulses around it.
 */
@Composable
private fun SleepTimerButton(active: Boolean, label: String, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(if (active) colors.tertiary else colors.secondaryContainer, tween(400), label = "sleepBg")
    val content by animateColorAsState(if (active) colors.onTertiary else colors.onSecondaryContainer, tween(400), label = "sleepFg")
    val glowStrength by animateFloatAsState(if (active) 1f else 0f, tween(400), label = "sleepGlow")
    val pulse by rememberInfiniteTransition(label = "sleepPulse").animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600), RepeatMode.Reverse),
        label = "pulse",
    )
    val glowColor = colors.tertiary
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.drawBehind {
            // Soft glow: a few stacked, growing, fading rounded outlines around the button.
            val strength = glowStrength * pulse
            if (strength > 0f) {
                val radius = size.height / 2
                for (i in 1..6) {
                    val spread = i * 3.dp.toPx()
                    drawRoundRect(
                        color = glowColor.copy(alpha = 0.16f * strength * (1f - i / 7f)),
                        topLeft = Offset(-spread, -spread),
                        size = Size(size.width + spread * 2, size.height + spread * 2),
                        cornerRadius = CornerRadius(radius + spread),
                    )
                }
            }
        },
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = container, contentColor = content),
    ) {
        Icon(Icons.Rounded.Bedtime, null, Modifier.size(20.dp))
        Spacer(Modifier.size(8.dp))
        Text(label)
    }
}

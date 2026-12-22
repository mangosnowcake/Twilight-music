package com.twilight.music.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.State
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.res.stringResource
import com.twilight.music.R
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.twilight.music.data.Song
import com.twilight.music.data.artworkFor
import com.twilight.music.data.formatDuration

/** Opens the Now Playing screen; provided once at the top of the UI tree. */
val LocalOpenPlayer = staticCompositionLocalOf<() -> Unit> { {} }

/** Actions offered in a song's "more" menu. Pass null to hide an action. */
data class SongActions(
    val onPlayNext: ((Song) -> Unit)? = null,
    val onAddToQueue: ((Song) -> Unit)? = null,
    val onAddToPlaylist: ((Song) -> Unit)? = null,
    val onEditCover: ((Song) -> Unit)? = null,
    val onGoToAlbum: ((Song) -> Unit)? = null,
    val onGoToArtist: ((Song) -> Unit)? = null,
    /** e.g. "Remove from playlist"; only shown where it makes sense. */
    val onRemove: ((Song) -> Unit)? = null,
    @StringRes val removeLabel: Int = R.string.remove,
)

@Composable
fun SongRow(
    song: Song,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    actions: SongActions,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    /** Long-press action. By default it opens the song's actions panel (same as ⋮). */
    onLongClick: (() -> Unit)? = null,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val covers = LocalCovers.current
    val openPlayer = LocalOpenPlayer.current
    val haptics = LocalHapticFeedback.current
    // The playing song's highlight fades in and out instead of switching at once. The "off" color is
    // the same tint made see-through, so the fade doesn't pass through grey.
    val highlight by animateColorAsState(
        if (isCurrent) colors.secondaryContainer else colors.secondaryContainer.copy(alpha = 0f),
        tween(HIGHLIGHT_MS),
        label = "rowHighlight",
    )
    val titleColor by animateColorAsState(
        if (isCurrent) colors.onSecondaryContainer else colors.onSurface,
        tween(HIGHLIGHT_MS),
        label = "rowTitle",
    )
    val overlay by animateFloatAsState(if (isCurrent) 1f else 0f, tween(HIGHLIGHT_MS), label = "rowOverlay")
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(MaterialTheme.shapes.large)
            .drawBehind { drawRect(highlight) }
            // The song already playing (or paused) opens Now Playing instead of restarting.
            .combinedClickable(
                onClick = if (isCurrent) openPlayer else onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (onLongClick != null) onLongClick() else menuOpen = true
                },
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
        } else {
            Box(contentAlignment = Alignment.Center) {
                Artwork(covers.artworkFor(song), Modifier.size(52.dp), MaterialTheme.shapes.medium)
                if (overlay > 0f) {
                    Box(
                        Modifier
                            .size(52.dp)
                            .graphicsLayer { alpha = overlay }
                            .clip(MaterialTheme.shapes.medium)
                            .background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center,
                    ) { EqualizerBars(animate = isPlaying, color = Color.White) }
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.title,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${song.artist} • ${formatDuration(song.durationMs)}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SongMenu(song, actions, open = menuOpen, onOpenChange = { menuOpen = it })
    }
}

/** How long the playing song's highlight takes to fade in or out. */
internal const val HIGHLIGHT_MS = 350

/** The ⋮ button and the actions panel it opens (also opened by long-pressing the row). */
@Composable
fun SongMenu(song: Song, actions: SongActions, open: Boolean, onOpenChange: (Boolean) -> Unit) {
    IconButton(onClick = { onOpenChange(true) }) { Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.more_options)) }
    // Opens as a frosted bottom panel, like the queue and sleep timer.
    if (open) SongActionsSheet(song, actions, onDismiss = { onOpenChange(false) })
}

/**
 * True while Now Playing covers the pages completely. Pages then stop drawing and animating: nobody can
 * see them, and every frame they'd draw would also redo the frosted glass on top of them.
 */
val LocalPageCovered = staticCompositionLocalOf<State<Boolean>> { mutableStateOf(false) }

/**
 * Three little bouncing bars that show which song is playing. The animation only exists while it can be
 * seen moving, and is read only while drawing, so it never rebuilds or re-measures the row.
 */
@Composable
fun EqualizerBars(animate: Boolean, color: Color, modifier: Modifier = Modifier) {
    val moving = animate && !LocalPageCovered.current.value
    val heights = if (moving) {
        val transition = rememberInfiniteTransition(label = "eq")
        listOf(0, 180, 360).map { offset ->
            transition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(420, delayMillis = offset), RepeatMode.Reverse),
                label = "bar",
            )
        }
    } else {
        null
    }
    Canvas(modifier.size(18.dp)) {
        val bar = 4.dp.toPx()
        val step = 7.dp.toPx()
        repeat(3) { i ->
            val h = size.height * (heights?.get(i)?.value ?: 0.35f)
            drawRoundRect(color, Offset(i * step, size.height - h), Size(bar, h), CornerRadius(bar / 2))
        }
    }
}

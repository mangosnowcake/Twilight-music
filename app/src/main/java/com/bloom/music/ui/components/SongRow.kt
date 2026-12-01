package com.bloom.music.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AddToQueue
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RemoveCircleOutline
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
import androidx.compose.ui.unit.dp
import com.bloom.music.data.Song
import com.bloom.music.data.artworkFor
import com.bloom.music.data.formatDuration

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
    val removeLabel: String = "Remove",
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
    /** Optional long-press action (e.g. start editing a playlist). */
    onLongClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val covers = LocalCovers.current
    val openPlayer = LocalOpenPlayer.current
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(MaterialTheme.shapes.large)
            .background(if (isCurrent) colors.secondaryContainer else Color.Transparent)
            // The song already playing (or paused) opens Now Playing instead of restarting.
            .combinedClickable(
                onClick = if (isCurrent) openPlayer else onClick,
                onLongClick = onLongClick?.let { action -> { haptics.performHapticFeedback(HapticFeedbackType.LongPress); action() } },
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
        } else {
            Box(contentAlignment = Alignment.Center) {
                Artwork(covers.artworkFor(song), Modifier.size(52.dp), MaterialTheme.shapes.medium)
                if (isCurrent) {
                    Box(
                        Modifier
                            .size(52.dp)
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
                color = if (isCurrent) colors.onSecondaryContainer else colors.onSurface,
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
        SongMenu(song, actions)
    }
}

@Composable
fun SongMenu(song: Song, actions: SongActions) {
    val menu = rememberGlassMenu()
    IconButton(
        onClick = {
            menu.open(
                buildList {
                    actions.onPlayNext?.let { add(GlassMenuItem("Play next", Icons.AutoMirrored.Rounded.QueueMusic) { it(song) }) }
                    actions.onAddToQueue?.let { add(GlassMenuItem("Add to queue", Icons.Rounded.AddToQueue) { it(song) }) }
                    actions.onAddToPlaylist?.let { add(GlassMenuItem("Add to playlist", Icons.AutoMirrored.Rounded.PlaylistAdd) { it(song) }) }
                    actions.onEditCover?.let { add(GlassMenuItem("Edit cover", Icons.Rounded.Image) { it(song) }) }
                    actions.onGoToAlbum?.let { add(GlassMenuItem("Go to album", Icons.Rounded.Album) { it(song) }) }
                    actions.onGoToArtist?.let { add(GlassMenuItem("Go to artist", Icons.Rounded.Person) { it(song) }) }
                    actions.onRemove?.let {
                        add(GlassMenuItem(actions.removeLabel, Icons.Rounded.RemoveCircleOutline, destructive = true) { it(song) })
                    }
                },
            )
        },
        modifier = Modifier.glassMenuAnchor(menu),
    ) { Icon(Icons.Rounded.MoreVert, contentDescription = "More options") }
}

/** Three little bouncing bars that show which song is playing. */
@Composable
fun EqualizerBars(animate: Boolean, color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "eq")
    val heights = listOf(0, 180, 360).map { offset ->
        transition.animateFloat(
            initialValue = 0.3f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(420, delayMillis = offset), RepeatMode.Reverse),
            label = "bar",
        )
    }
    Row(modifier.height(18.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
        heights.forEach { h ->
            Box(
                Modifier
                    .width(4.dp)
                    .fillMaxHeightFraction(if (animate) h.value else 0.35f)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color),
            )
        }
    }
}

private fun Modifier.fillMaxHeightFraction(fraction: Float) =
    this.then(Modifier.height((18 * fraction).dp))

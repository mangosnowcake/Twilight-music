package com.twilight.music.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.res.stringResource
import com.twilight.music.R
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.twilight.music.data.Song
import com.twilight.music.data.artworkFor
import com.twilight.music.playback.PlayerConnection
import com.twilight.music.playback.PlayerState
import kotlinx.coroutines.delay

/**
 * Polls the player's position a few times a second while music plays.
 *
 * Returns the State itself rather than its value: read `.value` only where it's drawn (the seek bar,
 * the time label). Reading it higher up would redraw the whole screen four times a second.
 */
@Composable
fun rememberPlaybackPosition(connection: PlayerConnection, state: PlayerState, visible: Boolean = true): State<Long> {
    val position = remember { mutableLongStateOf(connection.currentPositionMs) }
    // Re-read after a seek too, so the bar and time update while paused.
    LaunchedEffect(state.isPlaying, state.currentSongId, state.positionJumps, visible) {
        position.longValue = connection.currentPositionMs
        while (state.isPlaying && visible) {
            delay(250)
            position.longValue = connection.currentPositionMs
        }
    }
    return position
}

/** Play/pause button that is a circle while paused and a rounded square while playing. */
@Composable
fun PlayPauseButton(
    playing: Boolean,
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val corner by animateDpAsState(
        if (playing) size * 0.3f else size / 2,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "corner",
    )
    FilledIconButton(
        onClick = onClick,
        modifier = modifier.size(size),
        shape = RoundedCornerShape(corner),
    ) {
        Icon(
            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (playing) stringResource(R.string.pause) else stringResource(R.string.play),
            modifier = Modifier.size(size * 0.45f),
        )
    }
}

/** Height of the mini player including its outer margin; the bottom bar keeps this space reserved. */
val MiniPlayerSlotHeight = 100.dp

/** Margins between the reserved slot and the pill itself. */
val MiniPlayerHorizontalMargin = 12.dp
val MiniPlayerVerticalMargin = 6.dp

/** Where the small cover sits inside the pill (the cover is drawn by ExpandablePlayer). */
val MiniArtStart = 14.dp
val MiniArtTop = 12.dp
val MiniArtSize = 48.dp

/**
 * Everything inside the mini player pill except the pill shape and the cover:
 * title, artist, play/pause, next and the wavy progress line.
 */
@Composable
fun MiniPlayerContent(
    song: Song,
    state: PlayerState,
    connection: PlayerConnection,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val position = rememberPlaybackPosition(connection, state)

    Column(
        modifier.fillMaxSize().padding(start = MiniArtStart, end = 10.dp, top = MiniArtTop, bottom = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(MiniArtSize)) // the cover flies in here
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(song.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            PlayPauseButton(state.isPlaying, connection::togglePlayPause, 48.dp)
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = connection::next) { Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.next)) }
        }
        LinearWavyProgressIndicator(
            // Read the position only here, while drawing, so the rest of the pill isn't rebuilt every tick.
            progress = { if (state.durationMs > 0) (position.value.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp).height(10.dp),
            amplitude = { if (state.isPlaying) 1f else 0f },
            // No dot at the end of the track: the pill is too small for it.
            stopSize = 0.dp,
        )
    }
}

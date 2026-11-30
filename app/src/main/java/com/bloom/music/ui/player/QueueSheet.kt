package com.bloom.music.ui.player

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.bloom.music.container
import com.bloom.music.data.Library
import com.bloom.music.data.artworkFor
import com.bloom.music.playback.PlayerState
import com.bloom.music.ui.components.Artwork
import com.bloom.music.ui.components.EqualizerBars
import com.bloom.music.ui.components.LocalCovers
import com.bloom.music.ui.components.dragHandle
import com.bloom.music.ui.components.rememberReorderState

/**
 * One row of the queue. [position] is where it was in the player's queue when the list was last
 * read; it doubles as a unique key (the same song can be in the queue twice).
 */
private data class QueueEntry(val position: Int, val songId: Long)

@Composable
fun QueueSheet(library: Library, playerState: PlayerState, onDismiss: () -> Unit) {
    val player = LocalContext.current.container.player
    val covers = LocalCovers.current
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        if (playerState.currentIndex > 0) listState.scrollToItem(playerState.currentIndex)
    }

    // The order shown. Follows the player's queue, except while a song is being dragged.
    val entries = remember { mutableStateListOf<QueueEntry>() }
    val reorder = rememberReorderState(
        listState = listState,
        isMovable = { true },
        onMove = { from, to ->
            val a = entries.indexOfFirst { it.position == from }
            val b = entries.indexOfFirst { it.position == to }
            if (a >= 0 && b >= 0) entries.add(b, entries.removeAt(a))
        },
        onDrop = { key ->
            // Tell the player where the dragged song ended up; the list then refreshes from the queue.
            val from = key as Int
            val to = entries.indexOfFirst { it.position == from }
            if (to >= 0 && to != from) player.moveInQueue(from, to)
        },
    )
    LaunchedEffect(playerState.queueIds) {
        if (reorder.draggingKey == null) {
            entries.clear()
            entries.addAll(playerState.queueIds.mapIndexed { i, id -> QueueEntry(i, id) })
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Text(
            "Up next",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 24.dp, bottom = 4.dp),
        )
        Text(
            "${playerState.queueIds.size} songs in queue • drag ≡ to reorder",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, bottom = 12.dp),
        )
        LazyColumn(state = listState, modifier = Modifier.navigationBarsPadding(), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(entries, key = { it.position }) { entry ->
                val song = library.songsById[entry.songId] ?: return@items
                val current = entry.position == playerState.currentIndex
                val held = reorder.draggingKey == entry.position
                val colors = MaterialTheme.colorScheme
                val lift by animateDpAsState(if (held) 8.dp else 0.dp, label = "lift")
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        // The held row follows the finger and floats above the rest; the others slide aside.
                        .then(if (held) Modifier.zIndex(1f) else Modifier.animateItem())
                        .graphicsLayer { translationY = reorder.offsetOf(entry.position) },
                    shape = MaterialTheme.shapes.large,
                    color = when {
                        held -> colors.secondaryContainer
                        current -> colors.secondaryContainer
                        else -> colors.surfaceContainerLow
                    },
                    shadowElevation = lift,
                ) {
                    Row(
                        Modifier
                            .clickable { player.skipToQueueIndex(entry.position) }
                            .padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Artwork(covers.artworkFor(song), Modifier.size(44.dp), MaterialTheme.shapes.medium)
                        Spacer(Modifier.width(12.dp))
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
                        if (current) {
                            EqualizerBars(playerState.isPlaying, colors.primary, Modifier.padding(horizontal = 12.dp))
                        } else {
                            IconButton(onClick = { player.removeFromQueue(entry.position) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove from queue")
                            }
                        }
                        // The grab bar: press and drag up or down to move this song.
                        Box(Modifier.dragHandle(reorder, entry.position).size(48.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.DragHandle, contentDescription = "Drag to reorder", tint = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

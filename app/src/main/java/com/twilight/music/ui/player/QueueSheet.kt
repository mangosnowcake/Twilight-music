package com.twilight.music.ui.player

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import com.twilight.music.R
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.twilight.music.ui.components.GlassBottomSheet
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.height
import com.twilight.music.ui.components.KeepAliveWhileHeld
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import com.twilight.music.ui.components.HIGHLIGHT_MS
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.twilight.music.container
import com.twilight.music.data.Library
import com.twilight.music.data.artworkFor
import com.twilight.music.playback.PlayerState
import com.twilight.music.ui.components.Artwork
import com.twilight.music.ui.components.EqualizerBars
import com.twilight.music.ui.components.LocalCovers
import com.twilight.music.ui.components.dragHandle
import com.twilight.music.ui.components.rememberReorderState

/**
 * One row of the queue. [uid] stays the same while the row exists (through moves and removals of other
 * rows), so the list can animate changes instead of rebuilding. [position] is where it is in the player's
 * queue; the same song can be in the queue twice, so the song id alone isn't enough.
 */
private data class QueueEntry(val uid: Long, val position: Int, val songId: Long)

/**
 * Matches the player's new queue to the rows already shown, keeping each surviving row's [QueueEntry.uid]:
 * every song takes the first unused earlier row of the same song, in order. New songs get new uids.
 */
private fun syncEntries(old: List<QueueEntry>, newIds: List<Long>, nextUid: () -> Long): List<QueueEntry> {
    val unused = old.toMutableList()
    return newIds.mapIndexed { i, id ->
        val match = unused.firstOrNull { it.songId == id }
        if (match != null) unused.remove(match)
        QueueEntry(match?.uid ?: nextUid(), i, id)
    }
}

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
    var uidCounter by remember { mutableLongStateOf(0L) }
    val reorder = rememberReorderState(
        listState = listState,
        isMovable = { true },
        onMove = { from, to ->
            val a = entries.indexOfFirst { it.uid == from }
            val b = entries.indexOfFirst { it.uid == to }
            if (a >= 0 && b >= 0) entries.add(b, entries.removeAt(a))
        },
        onDrop = { key ->
            // Tell the player where the dragged song ended up; the list then refreshes from the queue.
            val index = entries.indexOfFirst { it.uid == key }
            val from = entries.getOrNull(index)?.position ?: return@rememberReorderState
            if (index != from) player.moveInQueue(from, index)
        },
    )
    LaunchedEffect(playerState.queueIds) {
        if (reorder.draggingKey == null) {
            val synced = syncEntries(entries.toList(), playerState.queueIds) { ++uidCounter }
            // Update in place: rows that stay keep their key, so only real changes animate.
            if (synced != entries.toList()) {
                entries.clear()
                entries.addAll(synced)
            }
        }
    }

    // The list's height is fixed when the panel opens, so removing or moving songs never makes the panel
    // jump. It fits the queue again the next time you open it.
    val density = LocalDensity.current
    var listHeight by remember { mutableStateOf<Dp?>(null) }

    // While a song is held, the sheet ignores drags, so moving a song down never pulls the sheet down.
    GlassBottomSheet(onDismissRequest = onDismiss, gesturesEnabled = reorder.draggingKey == null) {
        Text(
            stringResource(R.string.up_next),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 24.dp, bottom = 4.dp),
        )
        Text(
            pluralStringResource(R.plurals.queue_summary, playerState.queueIds.size, playerState.queueIds.size),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, bottom = 12.dp),
        )
        LazyColumn(
            state = listState,
            modifier = Modifier
                .navigationBarsPadding()
                .then(listHeight?.let { Modifier.height(it) } ?: Modifier)
                .onSizeChanged {
                    if (listHeight == null && entries.isNotEmpty() && it.height > 0) {
                        listHeight = with(density) { it.height.toDp() }
                    }
                },
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            items(entries, key = { it.uid }) { entry ->
                val song = library.songsById[entry.songId] ?: return@items
                val current = entry.position == playerState.currentIndex
                val held = reorder.draggingKey == entry.uid
                KeepAliveWhileHeld(held)
                val colors = MaterialTheme.colorScheme
                val lift by animateDpAsState(if (held) 8.dp else 0.dp, label = "lift")
                // The playing song's highlight fades in and out when the song changes.
                val rowColor by animateColorAsState(
                    if (held || current) colors.secondaryContainer else colors.surfaceContainerLow,
                    tween(HIGHLIGHT_MS),
                    label = "queueHighlight",
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        // The held row follows the finger and floats above the rest; the others slide aside.
                        .then(if (held) Modifier.zIndex(1f) else Modifier.animateItem())
                        .graphicsLayer { translationY = reorder.offsetOf(entry.uid) },
                    shape = MaterialTheme.shapes.large,
                    color = rowColor,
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
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.remove_from_queue))
                            }
                        }
                        // The grab bar: press and drag up or down to move this song.
                        Box(Modifier.dragHandle(reorder, entry.uid).size(48.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.DragHandle, contentDescription = stringResource(R.string.drag_to_reorder), tint = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

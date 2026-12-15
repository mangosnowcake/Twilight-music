package com.twilight.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.ui.res.stringResource
import com.twilight.music.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.twilight.music.data.Song
import com.twilight.music.data.artworkFor
import kotlinx.coroutines.launch

/**
 * A song's actions (from its ⋮ button), in a frosted bottom panel like the queue and sleep timer:
 * the song at the top, then one row per action.
 */
@Composable
fun SongActionsSheet(song: Song, actions: SongActions, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // Slide the panel away first, then act (so e.g. stringResource(R.string.action_add_to_playlist) opens its own panel cleanly).
    fun run(action: (Song) -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            action(song)
        }
    }

    val items = buildList {
        actions.onPlayNext?.let { add(Triple(stringResource(R.string.action_play_next), Icons.AutoMirrored.Rounded.QueueMusic, it)) }
        actions.onAddToQueue?.let { add(Triple(stringResource(R.string.action_add_to_queue), Icons.Rounded.AddToQueue, it)) }
        actions.onAddToPlaylist?.let { add(Triple(stringResource(R.string.action_add_to_playlist), Icons.AutoMirrored.Rounded.PlaylistAdd, it)) }
        actions.onEditCover?.let { add(Triple(stringResource(R.string.action_edit_cover), Icons.Rounded.Image, it)) }
        actions.onGoToAlbum?.let { add(Triple(stringResource(R.string.action_go_to_album), Icons.Rounded.Album, it)) }
        actions.onGoToArtist?.let { add(Triple(stringResource(R.string.action_go_to_artist), Icons.Rounded.Person, it)) }
    }

    GlassBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
            // The song these actions are for.
            val covers = LocalCovers.current
            Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Artwork(covers.artworkFor(song), Modifier.size(56.dp), MaterialTheme.shapes.medium)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${song.artist} • ${song.album}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            items.forEach { (label, icon, action) -> ActionRow(label, icon, destructive = false) { run(action) } }
            actions.onRemove?.let { action -> ActionRow(stringResource(actions.removeLabel), Icons.Rounded.RemoveCircleOutline, destructive = true) { run(action) } }
        }
    }
}

@Composable
private fun ActionRow(label: String, icon: ImageVector, destructive: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (destructive) colors.errorContainer.copy(alpha = 0.8f) else colors.primaryContainer.copy(alpha = 0.8f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = if (destructive) colors.onErrorContainer else colors.onPrimaryContainer, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = if (destructive) colors.error else colors.onSurface)
    }
}

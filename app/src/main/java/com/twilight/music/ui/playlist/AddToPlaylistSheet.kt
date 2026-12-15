package com.twilight.music.ui.playlist

import android.widget.Toast
import androidx.compose.ui.res.stringResource
import com.twilight.music.R
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import com.twilight.music.ui.components.GlassBottomSheet
import androidx.compose.ui.unit.dp
import com.twilight.music.container
import com.twilight.music.data.Library
import com.twilight.music.data.Playlist
import com.twilight.music.data.Song
import com.twilight.music.data.songsIn
import com.twilight.music.ui.library.plural
import kotlinx.coroutines.launch

/** Bottom sheet listing playlists; tapping one adds [song] to it. */
@Composable
fun AddToPlaylistSheet(
    song: Song,
    playlists: List<Playlist>,
    library: Library,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val container = context.container
    var creating by rememberSaveable { mutableStateOf(false) }

    fun added(name: String, count: Int) {
        val text = context.getString(if (count > 0) R.string.added_to else R.string.already_in, name)
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding()) {
            Text(stringResource(R.string.action_add_to_playlist), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 24.dp))
            Text(
                song.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
            )
            LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                item {
                    SheetRow(onClick = { creating = true }) {
                        Box(
                            Modifier
                                .size(52.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                        Spacer(Modifier.width(16.dp))
                        Text(stringResource(R.string.new_playlist), style = MaterialTheme.typography.titleMedium)
                    }
                }
                items(playlists, key = { it.id }) { playlist ->
                    val contains = song.id in playlist.songIds
                    SheetRow(onClick = {
                        container.appScope.launch {
                            val count = container.playlists.addSongs(playlist.id, listOf(song.id))
                            added(playlist.name, count)
                        }
                        onDismiss()
                    }) {
                        PlaylistCover(playlist, library, Modifier.size(52.dp), MaterialTheme.shapes.medium)
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(playlist.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                plural(playlist.songsIn(library).size, R.plurals.songs),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (contains) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = stringResource(R.string.already_added), tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    if (creating) {
        NameDialog(
            title = stringResource(R.string.new_playlist),
            initial = "",
            confirmLabel = stringResource(R.string.create),
            onDismiss = { creating = false },
            onConfirm = { name ->
                creating = false
                container.appScope.launch {
                    container.playlists.create(name, listOf(song.id))
                    added(name.trim(), 1)
                }
                onDismiss()
            },
        )
    }
}

@Composable
private fun SheetRow(onClick: () -> Unit, content: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

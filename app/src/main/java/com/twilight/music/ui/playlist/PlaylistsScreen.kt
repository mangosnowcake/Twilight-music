package com.twilight.music.ui.playlist

import androidx.compose.foundation.background
import com.twilight.music.ui.components.popIn
import androidx.compose.ui.res.stringResource
import com.twilight.music.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.twilight.music.container
import com.twilight.music.data.CoverTarget
import com.twilight.music.data.Library
import com.twilight.music.data.Playlist
import com.twilight.music.data.artworkFor
import com.twilight.music.data.songsIn
import com.twilight.music.ui.components.Artwork
import com.twilight.music.ui.components.LocalCovers
import com.twilight.music.ui.library.LibraryHeader
import com.twilight.music.ui.library.ignoreHorizontalPadding
import com.twilight.music.ui.library.plural
import com.twilight.music.ui.library.listBottomPadding
import kotlinx.coroutines.launch

@Composable
fun PlaylistsScreen(
    playlists: List<Playlist>,
    library: Library,
    onPlaylist: (Long) -> Unit,
    onSearch: () -> Unit,
) {
    val container = LocalContext.current.container
    val scope = rememberCoroutineScope()
    var creating by rememberSaveable { mutableStateOf(false) }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(160.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = listBottomPadding()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                LibraryHeader(
                    stringResource(R.string.tab_playlists),
                    if (playlists.isEmpty()) stringResource(R.string.your_mixes) else plural(playlists.size, R.plurals.playlists),
                    onSearch,
                    Modifier.ignoreHorizontalPadding(16.dp),
                )
                Button(
                    onClick = { creating = true },
                    modifier = Modifier.popIn().padding(start = 4.dp, top = 4.dp, bottom = 4.dp).height(48.dp),
                ) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.new_playlist))
                }
            }
        }
        if (playlists.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { EmptyPlaylists() }
        }
        items(playlists, key = { it.id }) { playlist ->
            PlaylistCard(playlist, library, onClick = { onPlaylist(playlist.id) }, modifier = Modifier.popIn())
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
                scope.launch {
                    val id = container.playlists.create(name)
                    onPlaylist(id)
                }
            },
        )
    }
}

@Composable
private fun EmptyPlaylists() {
    Column(
        Modifier.popIn().fillMaxWidth().padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(120.dp)
                .clip(MaterialShapes.Clover4Leaf.toShape())
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.PlaylistPlay,
                null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(52.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.no_playlists), style = MaterialTheme.typography.titleLarge)
        Text(
            stringResource(R.string.no_playlists_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun PlaylistCard(playlist: Playlist, library: Library, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val count = remember(playlist, library) { playlist.songsIn(library).size }
    Column(
        modifier
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .padding(6.dp),
    ) {
        PlaylistCover(playlist, library, Modifier.fillMaxWidth().aspectRatio(1f), MaterialTheme.shapes.extraLarge)
        Spacer(Modifier.height(8.dp))
        Text(playlist.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            plural(count, R.plurals.songs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The playlist's custom cover if it has one. Otherwise a 2×2 mosaic of its first four songs,
 * or just the first song's picture for short playlists.
 */
@Composable
fun PlaylistCover(playlist: Playlist, library: Library, modifier: Modifier, shape: Shape) {
    val covers = LocalCovers.current
    val custom = covers[CoverTarget.ForPlaylist(playlist.id).key]
    val songs = remember(playlist, library) { playlist.songsIn(library) }
    val mosaic = remember(songs, covers) { songs.asSequence().map { covers.artworkFor(it) }.distinct().take(4).toList() }
    if (custom == null && mosaic.size == 4) {
        Column(modifier.clip(shape)) {
            mosaic.chunked(2).forEach { row ->
                Row(Modifier.weight(1f)) {
                    row.forEach { art ->
                        Artwork(art, Modifier.weight(1f).fillMaxSize(), androidx.compose.ui.graphics.RectangleShape)
                    }
                }
            }
        }
    } else {
        Artwork(covers.artworkFor(playlist, library), modifier, shape)
    }
}

/** A small dialog asking for a playlist name. Used for creating and renaming. */
@Composable
fun NameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                placeholder = { Text(stringResource(R.string.playlist_name)) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank()) onConfirm(name) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

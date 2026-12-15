package com.twilight.music.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.res.stringResource
import com.twilight.music.R
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.twilight.music.container
import com.twilight.music.data.Library
import com.twilight.music.playback.PlayerState
import com.twilight.music.ui.components.SongActions
import com.twilight.music.ui.components.SongRow

@Composable
fun SearchScreen(
    library: Library,
    playerState: PlayerState,
    actions: SongActions,
    onAlbum: (Long) -> Unit,
    onArtist: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val player = LocalContext.current.container.player
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    val q = query.trim().lowercase()
    val songs = remember(q, library) {
        if (q.isEmpty()) emptyList() else library.songs.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) || it.album.lowercase().contains(q)
        }
    }
    val albums = remember(q, library) {
        if (q.isEmpty()) emptyList() else library.albums.filter { it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) }
    }
    val artists = remember(q, library) {
        if (q.isEmpty()) emptyList() else library.artists.filter { it.name.lowercase().contains(q) }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = listBottomPadding())) {
        item {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back)) }
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.clear)) }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                )
            }
        }
        if (q.isNotEmpty() && songs.isEmpty() && albums.isEmpty() && artists.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.search_none, query), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (artists.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.tab_artists)) }
            items(artists.take(5), key = { "artist${it.id}" }) { ArtistRow(it, onClick = { onArtist(it.id) }) }
        }
        if (albums.isNotEmpty()) {
            item {
                SectionTitle(stringResource(R.string.tab_albums))
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(albums, key = { it.id }) { album ->
                        AlbumCard(album, onClick = { onAlbum(album.id) }, modifier = Modifier.width(140.dp))
                    }
                }
            }
        }
        if (songs.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.tab_songs)) }
            items(songs, key = { "song${it.id}" }) { song ->
                SongRow(
                    song = song,
                    isCurrent = song.id == playerState.currentSongId,
                    // Only the current row cares about play/pause, so the others skip redrawing.
                    isPlaying = playerState.isPlaying && song.id == playerState.currentSongId,
                    onClick = { player.playSongs(songs, songs.indexOf(song)) },
                    actions = actions,
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 8.dp))
}

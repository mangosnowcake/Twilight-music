package com.bloom.music.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloom.music.container
import com.bloom.music.data.AppSettings
import com.bloom.music.data.Library
import com.bloom.music.data.SongSort
import com.bloom.music.playback.PlayerState
import com.bloom.music.ui.components.SongActions
import com.bloom.music.ui.components.SongRow
import kotlinx.coroutines.launch

@Composable
fun SongsScreen(
    library: Library,
    playerState: PlayerState,
    actions: SongActions,
    onSearch: () -> Unit,
) {
    val container = LocalContext.current.container
    // Already loaded at app start, so the list shows in your chosen order straight away
    // (instead of default order first, then re-sorting).
    val settings by container.currentSettings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val sort = settings.songSort
    val songs = remember(library.songs, sort) {
        when (sort) {
            SongSort.Title -> library.songs
            SongSort.Artist -> library.songs.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
            SongSort.Album -> library.songs.sortedWith(compareBy({ it.album.lowercase() }, { it.trackNumber }))
            SongSort.RecentlyAdded -> library.songs.sortedByDescending { it.dateAdded }
            SongSort.Duration -> library.songs.sortedByDescending { it.durationMs }
        }
    }

    if (songs.isEmpty()) {
        Box(Modifier.fillMaxSize()) {
            LibraryHeader("Songs", "Your library", onSearch)
            LoadingOrEmpty(library.loaded)
        }
        return
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = listBottomPadding())) {
        item(key = "header") {
            LibraryHeader("Songs", plural(songs.size, "song"), onSearch)
        }
        item(key = "actions") {
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { container.player.playSongs(songs, shuffle = true) },
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Rounded.Shuffle, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Shuffle all")
                }
                var sortOpen by remember { mutableStateOf(false) }
                Box {
                    FilledTonalButton(onClick = { sortOpen = true }, modifier = Modifier.height(48.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(sort.label)
                    }
                    DropdownMenu(sortOpen, onDismissRequest = { sortOpen = false }, shape = MaterialTheme.shapes.large) {
                        SongSort.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                trailingIcon = { if (option == sort) Icon(Icons.Rounded.Check, null) },
                                onClick = {
                                    sortOpen = false
                                    scope.launch { container.settings.setSongSort(option) }
                                },
                            )
                        }
                    }
                }
            }
        }
        items(songs, key = { it.id }) { song ->
            SongRow(
                song = song,
                isCurrent = song.id == playerState.currentSongId,
                isPlaying = playerState.isPlaying,
                onClick = { container.player.playSongs(songs, songs.indexOf(song)) },
                actions = actions,
            )
        }
    }
}

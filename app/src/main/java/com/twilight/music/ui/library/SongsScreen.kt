package com.twilight.music.ui.library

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
import com.twilight.music.ui.components.GlassMenuItem
import com.twilight.music.ui.components.glassMenuAnchor
import com.twilight.music.ui.components.rememberGlassMenu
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
import com.twilight.music.container
import com.twilight.music.data.AppSettings
import com.twilight.music.data.Library
import com.twilight.music.data.SongSort
import com.twilight.music.playback.PlayerState
import com.twilight.music.ui.components.SongActions
import com.twilight.music.ui.components.SongRow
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

    // Liked songs (newest like first), skipping any that are no longer in the library.
    val likedIds by container.likes.liked.collectAsStateWithLifecycle()
    val likedSongs = remember(likedIds, library.songsById) { likedIds.mapNotNull { library.songsById[it] } }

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
        if (likedSongs.isNotEmpty()) {
            item(key = "liked") {
                LikedSection(
                    songs = likedSongs,
                    currentSongId = playerState.currentSongId,
                    isPlaying = playerState.isPlaying,
                    onPlay = { container.player.playSongs(likedSongs, it) },
                    modifier = Modifier.animateItem(),
                )
            }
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
                val sortMenu = rememberGlassMenu()
                FilledTonalButton(
                    onClick = {
                        sortMenu.open(
                            SongSort.entries.map { option ->
                                GlassMenuItem(option.label, selected = option == sort) {
                                    scope.launch { container.settings.setSongSort(option) }
                                }
                            },
                        )
                    },
                    modifier = Modifier.height(48.dp).glassMenuAnchor(sortMenu),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Sort, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(sort.label)
                }
            }
        }
        items(songs, key = { it.id }) { song ->
            SongRow(
                song = song,
                isCurrent = song.id == playerState.currentSongId,
                // Only the current row cares about play/pause, so the others skip redrawing.
                isPlaying = playerState.isPlaying && song.id == playerState.currentSongId,
                onClick = { container.player.playSongs(songs, songs.indexOf(song)) },
                actions = actions,
            )
        }
    }
}

package com.twilight.music.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.res.stringResource
import com.twilight.music.R
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import com.twilight.music.ui.components.BlurredBackdrop
import androidx.compose.foundation.layout.requiredSize
import com.twilight.music.ui.components.CoverGlow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.twilight.music.container
import com.twilight.music.data.Album
import com.twilight.music.data.Artist
import com.twilight.music.data.Song
import com.twilight.music.data.artworkFor
import com.twilight.music.data.formatDuration
import com.twilight.music.playback.PlayerState
import com.twilight.music.ui.components.Artwork
import com.twilight.music.ui.components.EqualizerBars
import com.twilight.music.ui.components.LocalCovers
import com.twilight.music.ui.components.SongActions
import com.twilight.music.ui.components.SongRow

@Composable
internal fun BackRow(onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.zIndex(1f).fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back)) }
        Spacer(Modifier.weight(1f))
        trailing()
    }
}

@Composable
internal fun PlayShuffleButtons(songs: List<Song>) {
    val player = LocalContext.current.container.player
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = { player.playSongs(songs) }, modifier = Modifier.height(56.dp).widthIn(min = 140.dp)) {
            Icon(Icons.Rounded.PlayArrow, null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.play), style = MaterialTheme.typography.titleMedium)
        }
        FilledTonalButton(onClick = { player.playSongs(songs, shuffle = true) }, modifier = Modifier.height(56.dp).widthIn(min = 140.dp)) {
            Icon(Icons.Rounded.Shuffle, null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.shuffle), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun AlbumDetailScreen(
    album: Album,
    playerState: PlayerState,
    actions: SongActions,
    onEditCover: () -> Unit,
    onArtist: () -> Unit,
    onBack: () -> Unit,
) {
    val covers = LocalCovers.current
    val player = LocalContext.current.container.player
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = listBottomPadding())) {
        item {
            BackRow(onBack) {
                FilledTonalIconButton(onClick = onEditCover) { Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.edit_album_cover)) }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    // Soft colored glow of the cover behind it.
                    Box(Modifier.size(260.dp)) { CoverGlow(covers.artworkFor(album)) }
                    Artwork(covers.artworkFor(album), Modifier.size(260.dp), MaterialTheme.shapes.extraLarge)
                }
                Spacer(Modifier.height(20.dp))
                Text(album.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                TextButton(onClick = onArtist) {
                    Text(album.artist, style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    listOfNotNull(
                        album.year.takeIf { it > 0 }?.toString(),
                        plural(album.songs.size, R.plurals.songs),
                        formatDuration(album.durationMs),
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(20.dp))
                PlayShuffleButtons(album.songs)
                Spacer(Modifier.height(16.dp))
            }
        }
        itemsIndexed(album.songs, key = { _, s -> s.id }) { index, song ->
            val current = song.id == playerState.currentSongId
            SongRow(
                song = song,
                isCurrent = current,
                // Only the current row cares about play/pause, so the others skip redrawing.
                isPlaying = playerState.isPlaying && current,
                onClick = { player.playSongs(album.songs, index) },
                actions = actions.copy(onGoToAlbum = null),
                leading = {
                    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                        if (current) {
                            EqualizerBars(playerState.isPlaying, MaterialTheme.colorScheme.primary)
                        } else {
                            Text(
                                if (song.trackNumber > 0) song.trackNumber.toString() else "•",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
            )
        }
    }
}

@Composable
fun ArtistDetailScreen(
    artist: Artist,
    playerState: PlayerState,
    actions: SongActions,
    onAlbum: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val covers = LocalCovers.current
    val player = LocalContext.current.container.player
    val songs = artist.songs
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = listBottomPadding())) {
        item { BackRow(onBack) }
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val art = artist.albums.firstOrNull()?.let { covers.artworkFor(it) } ?: covers.artworkFor(songs.first())
                Artwork(art, Modifier.size(200.dp), artistShape(artist.id))
                Spacer(Modifier.height(20.dp))
                Text(artist.name, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Text(
                    "${plural(artist.albums.size, R.plurals.albums)} • ${plural(songs.size, R.plurals.songs)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(20.dp))
                PlayShuffleButtons(songs)
                Spacer(Modifier.height(8.dp))
            }
        }
        if (artist.albums.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.tab_albums),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 8.dp),
                )
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(artist.albums, key = { it.id }) { album ->
                        AlbumCard(album, onClick = { onAlbum(album.id) }, modifier = Modifier.width(150.dp))
                    }
                }
            }
        }
        item {
            Text(
                stringResource(R.string.tab_songs),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 8.dp),
            )
        }
        items(songs, key = { it.id }) { song ->
            SongRow(
                song = song,
                isCurrent = song.id == playerState.currentSongId,
                // Only the current row cares about play/pause, so the others skip redrawing.
                isPlaying = playerState.isPlaying && song.id == playerState.currentSongId,
                onClick = { player.playSongs(songs, songs.indexOf(song)) },
                actions = actions.copy(onGoToArtist = null),
            )
        }
    }
}


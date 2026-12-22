package com.twilight.music.ui.library

import androidx.compose.foundation.clickable
import com.twilight.music.ui.components.popIn
import androidx.compose.ui.res.stringResource
import com.twilight.music.R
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.twilight.music.data.Album
import com.twilight.music.data.Artist
import com.twilight.music.data.Library
import com.twilight.music.data.artworkFor
import com.twilight.music.ui.components.Artwork
import com.twilight.music.ui.components.LocalCovers

/** Fun shapes for artist pictures, picked per artist so the list feels lively but stable. */
private val artistShapes = listOf(
    MaterialShapes.Cookie9Sided, MaterialShapes.Circle, MaterialShapes.Clover4Leaf,
    MaterialShapes.Cookie6Sided, MaterialShapes.Sunny, MaterialShapes.Pill,
)

@Composable
fun artistShape(artistId: Long) = artistShapes[(artistId.mod(artistShapes.size.toLong())).toInt()].toShape()

@Composable
fun AlbumsScreen(library: Library, onAlbum: (Long) -> Unit, onSearch: () -> Unit) {
    if (library.albums.isEmpty()) {
        Box(Modifier.fillMaxSize()) {
            LibraryHeader(stringResource(R.string.tab_albums), stringResource(R.string.your_library), onSearch)
            LoadingOrEmpty(library.loaded)
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(160.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = listBottomPadding()),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            LibraryHeader(stringResource(R.string.tab_albums), plural(library.albums.size, R.plurals.albums), onSearch, Modifier.ignoreHorizontalPadding(16.dp))
        }
        items(library.albums, key = { it.id }) { album ->
            AlbumCard(album, onClick = { onAlbum(album.id) }, modifier = Modifier.popIn())
        }
    }
}

@Composable
fun AlbumCard(album: Album, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val covers = LocalCovers.current
    Column(
        modifier
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .padding(6.dp),
    ) {
        Artwork(
            covers.artworkFor(album),
            Modifier.fillMaxWidth().aspectRatio(1f),
            MaterialTheme.shapes.extraLarge,
        )
        Spacer(Modifier.height(8.dp))
        Text(album.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            album.artist,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ArtistsScreen(library: Library, onArtist: (Long) -> Unit, onSearch: () -> Unit) {
    if (library.artists.isEmpty()) {
        Box(Modifier.fillMaxSize()) {
            LibraryHeader(stringResource(R.string.tab_artists), stringResource(R.string.your_library), onSearch)
            LoadingOrEmpty(library.loaded)
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = listBottomPadding())) {
        item { LibraryHeader(stringResource(R.string.tab_artists), plural(library.artists.size, R.plurals.artists), onSearch) }
        items(library.artists, key = { it.id }) { artist ->
            ArtistRow(artist, onClick = { onArtist(artist.id) }, modifier = Modifier.popIn())
        }
    }
}

@Composable
fun ArtistRow(artist: Artist, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val covers = LocalCovers.current
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val art = artist.albums.firstOrNull()?.let { covers.artworkFor(it) }
            ?: covers.artworkFor(artist.songs.first())
        Artwork(art, Modifier.size(60.dp), artistShape(artist.id))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(artist.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${plural(artist.albums.size, R.plurals.albums)} • ${plural(artist.songs.size, R.plurals.songs)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

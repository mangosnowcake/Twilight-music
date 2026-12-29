package com.twilight.music.ui.library

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.twilight.music.R
import com.twilight.music.container
import com.twilight.music.data.Library
import com.twilight.music.data.SongFolder
import com.twilight.music.data.artworkFor
import com.twilight.music.data.formatDuration
import com.twilight.music.data.sortedFor
import com.twilight.music.playback.PlayerState
import com.twilight.music.ui.components.Artwork
import com.twilight.music.ui.components.LocalCovers
import com.twilight.music.ui.components.SongActions
import com.twilight.music.ui.components.SongRow
import com.twilight.music.ui.components.SortButton
import com.twilight.music.ui.components.popIn
import kotlinx.coroutines.launch

/** A folder's outline, with its tab at the top left. Best on something a little wider than tall. */
private val FolderShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val r = h * 0.17f
    val lip = h * 0.15f
    moveTo(0f, r)
    quadraticTo(0f, 0f, r, 0f)
    lineTo(w * 0.34f, 0f)
    cubicTo(w * 0.42f, 0f, w * 0.42f, lip, w * 0.5f, lip)
    lineTo(w - r, lip)
    quadraticTo(w, lip, w, lip + r)
    lineTo(w, h - r)
    quadraticTo(w, h, w - r, h)
    lineTo(r, h)
    quadraticTo(0f, h, 0f, h - r)
    close()
}

/** The folder's own name, or "Phone storage" for songs that aren't in any folder. */
@Composable
private fun SongFolder.label(): String = name ?: stringResource(R.string.phone_storage)

@Composable
fun FoldersScreen(library: Library, onFolder: (String) -> Unit, onSearch: () -> Unit) {
    if (library.folders.isEmpty()) {
        Box(Modifier.fillMaxSize()) {
            LibraryHeader(stringResource(R.string.tab_folders), stringResource(R.string.your_library), onSearch)
            LoadingOrEmpty(library.loaded)
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = listBottomPadding())) {
        item { LibraryHeader(stringResource(R.string.tab_folders), plural(library.folders.size, R.plurals.folders), onSearch) }
        items(library.folders, key = { it.path }) { folder ->
            FolderRow(folder, onClick = { onFolder(folder.path) }, modifier = Modifier.popIn())
        }
    }
}

@Composable
private fun FolderRow(folder: SongFolder, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(LocalCovers.current.artworkFor(folder.songs.first()), Modifier.size(64.dp, 54.dp), FolderShape)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(folder.label(), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                // Where the folder is, when it's inside another one: tells folders with the same name apart.
                listOfNotNull(plural(folder.songs.size, R.plurals.songs), folder.parent).joinToString(" • "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun FolderDetailScreen(folder: SongFolder, playerState: PlayerState, actions: SongActions, onBack: () -> Unit) {
    val container = LocalContext.current.container
    val player = container.player
    val scope = rememberCoroutineScope()
    val settings by container.currentSettings.collectAsStateWithLifecycle()
    val sort = settings.folderSort
    val songs = remember(folder, sort) { folder.songs.sortedFor(sort) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = listBottomPadding())) {
        item {
            BackRow(onBack) {
                if (songs.size > 1) {
                    SortButton(sort, ownOrder = false, onSort = { if (it != null) scope.launch { container.settings.setFolderSort(it) } })
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Artwork(LocalCovers.current.artworkFor(folder.songs.first()), Modifier.size(224.dp, 188.dp), FolderShape)
                Spacer(Modifier.height(20.dp))
                Text(folder.label(), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                folder.parent?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                Text(
                    "${plural(songs.size, R.plurals.songs)} • ${formatDuration(folder.durationMs)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(20.dp))
                PlayShuffleButtons(songs)
                Spacer(Modifier.height(16.dp))
            }
        }
        itemsIndexed(songs, key = { _, s -> s.id }) { index, song ->
            val current = song.id == playerState.currentSongId
            SongRow(
                song = song,
                isCurrent = current,
                // Only the current row cares about play/pause, so the others skip redrawing.
                isPlaying = playerState.isPlaying && current,
                onClick = { player.playSongs(songs, index) },
                actions = actions,
                modifier = Modifier.animateItem(),
            )
        }
    }
}

package com.twilight.music.ui.playlist

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import com.twilight.music.ui.components.BlurredBackdrop
import androidx.compose.foundation.layout.requiredSize
import com.twilight.music.ui.components.CoverGlow
import com.twilight.music.ui.components.KeepAliveWhileHeld
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.twilight.music.container
import com.twilight.music.data.CoverTarget
import com.twilight.music.data.Library
import com.twilight.music.data.Playlist
import com.twilight.music.data.Song
import com.twilight.music.data.artworkFor
import com.twilight.music.data.formatDuration
import com.twilight.music.data.songsIn
import com.twilight.music.playback.PlayerState
import com.twilight.music.ui.components.Artwork
import com.twilight.music.ui.components.LocalCovers
import com.twilight.music.ui.components.SongActions
import com.twilight.music.ui.components.SongRow
import com.twilight.music.ui.components.dragHandle
import com.twilight.music.ui.components.rememberReorderState
import com.twilight.music.ui.library.plural
import com.twilight.music.ui.library.listBottomPadding
import kotlinx.coroutines.launch

@Composable
fun PlaylistDetailScreen(
    playlist: Playlist,
    library: Library,
    playerState: PlayerState,
    actions: SongActions,
    onEditCover: () -> Unit,
    onBack: () -> Unit,
) {
    val container = LocalContext.current.container
    val player = container.player
    val scope = rememberCoroutineScope()
    val songs = remember(playlist, library) { playlist.songsIn(library) }

    var editing by rememberSaveable { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    // The order shown while editing. It follows the saved playlist, except while a song is held.
    val order = remember { mutableStateListOf<Long>() }
    val listState = rememberLazyListState()
    val reorder = rememberReorderState(
        listState = listState,
        isMovable = { it is Long },
        onMove = { from, to ->
            val a = order.indexOf(from as Long)
            val b = order.indexOf(to as Long)
            if (a >= 0 && b >= 0) order.add(b, order.removeAt(a))
        },
        onDrop = { scope.launch { container.playlists.setOrder(playlist.id, order.toList()) } },
    )
    LaunchedEffect(songs) {
        if (reorder.draggingKey == null) {
            order.clear()
            order.addAll(songs.map { it.id })
        }
    }
    val songsById = remember(songs) { songs.associateBy { it.id } }
    val shown = if (editing) order.mapNotNull { songsById[it] } else songs

    val rowActions = actions.copy(
        onAddToPlaylist = null,
        onRemove = { song -> scope.launch { container.playlists.removeSong(playlist.id, song.id) } },
        removeLabel = "Remove from playlist",
    )

    LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = listBottomPadding())) {
        item(key = "top") {
            Row(
                Modifier.zIndex(1f).fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                Spacer(Modifier.weight(1f))
                AnimatedContent(
                    targetState = editing,
                    transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith (fadeOut() + scaleOut(targetScale = 0.8f)) },
                    label = "editButton",
                ) { isEditing ->
                    if (isEditing) {
                        Button(onClick = { editing = false }) {
                            Icon(Icons.Rounded.Check, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Done")
                        }
                    } else {
                        // Pen button: turns on edit mode (cover, name, order, remove songs, delete).
                        FilledTonalIconButton(onClick = { editing = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit playlist")
                        }
                    }
                }
            }
        }
        item(key = "header") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // In edit mode the cover and the name can be tapped to change them.
                Box(contentAlignment = Alignment.Center) {
                // Soft colored glow of the cover behind it.
                Box(Modifier.size(240.dp)) { CoverGlow(LocalCovers.current.artworkFor(playlist, library)) }
                Box(
                    Modifier
                        .size(240.dp)
                        .clip(MaterialTheme.shapes.extraLarge)
                        .then(if (editing) Modifier.clickable(onClick = onEditCover) else Modifier),
                ) {
                    PlaylistCover(playlist, library, Modifier.fillMaxSize(), MaterialTheme.shapes.extraLarge)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = editing,
                        enter = fadeIn() + scaleIn(initialScale = 0.8f),
                        exit = fadeOut() + scaleOut(targetScale = 0.8f),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                    ) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Image, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Edit", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                }
                Spacer(Modifier.height(20.dp))
                Row(
                    Modifier
                        .clip(MaterialTheme.shapes.large)
                        .then(if (editing) Modifier.clickable { renaming = true } else Modifier)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        playlist.name,
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (editing) {
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            Icons.Rounded.DriveFileRenameOutline,
                            contentDescription = "Rename playlist",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(
                    "${plural(songs.size, "song")} • ${formatDuration(songs.sumOf { it.durationMs })}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(20.dp))
                if (editing) {
                    Text(
                        "Tap the cover or name to change them • drag ≡ to reorder",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.height(56.dp).padding(top = 16.dp),
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { player.playSongs(songs) },
                            enabled = songs.isNotEmpty(),
                            modifier = Modifier.height(56.dp).widthIn(min = 140.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Play", style = MaterialTheme.typography.titleMedium)
                        }
                        FilledTonalButton(
                            onClick = { player.playSongs(songs, shuffle = true) },
                            enabled = songs.isNotEmpty(),
                            modifier = Modifier.height(56.dp).widthIn(min = 140.dp),
                        ) {
                            Icon(Icons.Rounded.Shuffle, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Shuffle", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
        if (songs.isEmpty()) {
            item(key = "empty") {
                Text(
                    "This playlist is empty. Add songs from any song's ⋮ menu or from the Now Playing screen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                )
            }
        }
        itemsIndexed(shown, key = { _, s -> s.id }) { index, song ->
            if (editing) {
                val held = reorder.draggingKey == song.id
                KeepAliveWhileHeld(held)
                EditableSongRow(
                    song = song,
                    held = held,
                    onRemove = { scope.launch { container.playlists.removeSong(playlist.id, song.id) } },
                    handle = Modifier.dragHandle(reorder, song.id),
                    modifier = Modifier
                        // The held row follows the finger and floats above the others;
                        // the rest slide out of its way.
                        .then(if (held) Modifier.zIndex(1f) else Modifier.animateItem())
                        .graphicsLayer { translationY = reorder.offsetOf(song.id) },
                )
            } else {
                SongRow(
                    song = song,
                    isCurrent = song.id == playerState.currentSongId,
                    // Only the current row cares about play/pause, so the others skip redrawing.
                    isPlaying = playerState.isPlaying && song.id == playerState.currentSongId,
                    onClick = { player.playSongs(songs, index) },
                    actions = rowActions,
                    // Long-press opens the song's actions (the pen button edits the playlist).
                    modifier = Modifier.animateItem(),
                )
            }
        }
        if (editing) {
            item(key = "delete") {
                Box(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
                    OutlinedButton(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        modifier = Modifier.height(52.dp),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Delete playlist")
                    }
                }
            }
        }
    }

    if (renaming) {
        NameDialog(
            title = "Rename playlist",
            initial = playlist.name,
            confirmLabel = "Rename",
            onDismiss = { renaming = false },
            onConfirm = { name ->
                renaming = false
                scope.launch { container.playlists.rename(playlist.id, name) }
            },
        )
    }
    if (confirmDelete) {
        HoldToDeleteDialog(
            name = playlist.name,
            onDismiss = { confirmDelete = false },
            onDelete = {
                confirmDelete = false
                onBack()
                container.appScope.launch {
                    container.covers.remove(CoverTarget.ForPlaylist(playlist.id))
                    container.playlists.delete(playlist.id)
                }
            },
        )
    }
}

/**
 * Asks before deleting. The delete button must be held down until it fills up (about 1.5 s),
 * so a stray tap can never delete a playlist. Letting go early empties it again.
 */
@Composable
private fun HoldToDeleteDialog(name: String, onDismiss: () -> Unit, onDelete: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val progress = remember { Animatable(0f) }
    var holding by remember { mutableStateOf(false) }
    val currentDelete by rememberUpdatedState(onDelete)
    LaunchedEffect(holding) {
        if (holding) {
            progress.animateTo(1f, tween(((1f - progress.value) * 1500).toInt(), easing = LinearEasing))
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            currentDelete()
        } else {
            progress.animateTo(0f, tween(250))
        }
    }
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.DeleteOutline, null, tint = colors.error) },
        title = { Text("Delete “$name”?", textAlign = TextAlign.Center) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "The playlist and its custom cover will be removed. Your songs stay on your phone.",
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                // Hold-to-delete button: fills with red while pressed.
                BoxWithConstraints(
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(CircleShape)
                        .background(colors.errorContainer)
                        .pointerInput(Unit) {
                            detectTapGestures(onPress = {
                                holding = true
                                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                                tryAwaitRelease()
                                holding = false
                            })
                        }
                        .semantics { contentDescription = "Hold to delete playlist" },
                    contentAlignment = Alignment.Center,
                ) {
                    // Label drawn twice: once on the empty part, once in the fill (clipped to it),
                    // so the text stays readable on both colors at every point of the fill.
                    val label = if (holding) "Keep holding…" else "Hold to delete"
                    HoldLabel(label, colors.onErrorContainer, Modifier.fillMaxSize())
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxHeight()
                            .fillMaxWidth(progress.value)
                            .clipToBounds()
                            .background(colors.error),
                    ) {
                        HoldLabel(label, colors.onError, Modifier.fillMaxHeight().wrapContentWidth(Alignment.Start, unbounded = true).width(this@BoxWithConstraints.maxWidth))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun HoldLabel(text: String, color: Color, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.DeleteOutline, null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, color = color)
    }
}

/** A song row in edit mode: remove button on the left, ≡ grab bar on the right. */
@Composable
private fun EditableSongRow(
    song: Song,
    held: Boolean,
    onRemove: () -> Unit,
    handle: Modifier,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val elevation by animateDpAsState(if (held) 8.dp else 0.dp, label = "lift")
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
        shape = MaterialTheme.shapes.large,
        color = if (held) colors.secondaryContainer else colors.surface,
        shadowElevation = elevation,
    ) {
        Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onRemove) {
                Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = "Remove ${song.title}", tint = colors.error)
            }
            Artwork(LocalCovers.current.artworkFor(song), Modifier.size(48.dp), MaterialTheme.shapes.medium)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    song.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // The grab bar: press and drag up or down.
            Box(handle.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.DragHandle, contentDescription = "Drag to reorder", tint = colors.onSurfaceVariant)
            }
        }
    }
}

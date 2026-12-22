package com.twilight.music.ui.library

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.twilight.music.data.Song
import com.twilight.music.data.artworkFor
import com.twilight.music.ui.components.Artwork
import com.twilight.music.ui.components.EqualizerBars
import com.twilight.music.ui.components.LocalCovers
import com.twilight.music.ui.components.LocalOpenPlayer

/**
 * stringResource(R.string.liked_songs) at the top of the Songs page: a sideways row of covers, newest like first.
 * Tapping one plays your liked songs from there; the button plays them all.
 */
@Composable
fun LikedSection(
    songs: List<Song>,
    currentSongId: Long?,
    isPlaying: Boolean,
    onPlay: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val covers = LocalCovers.current
    val openPlayer = LocalOpenPlayer.current
    Column(modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Row(
            Modifier.popIn().fillMaxWidth().padding(start = 24.dp, end = 20.dp, top = 4.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(36.dp).clip(MaterialTheme.shapes.medium).background(colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Favorite, null, tint = colors.onPrimaryContainer, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.liked_songs), style = MaterialTheme.typography.titleLarge)
                Text(plural(songs.size, R.plurals.songs), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            FilledTonalIconButton(onClick = { onPlay(0) }) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.play_liked))
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                val isCurrent = song.id == currentSongId
                Column(
                    Modifier
                        .animateItem()
                        .popIn()
                        .width(132.dp)
                        .clip(MaterialTheme.shapes.large)
                        // The song already playing opens Now Playing instead of restarting.
                        .clickable { if (isCurrent) openPlayer() else onPlay(index) }
                        .padding(bottom = 6.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Artwork(covers.artworkFor(song), Modifier.size(132.dp), MaterialTheme.shapes.large)
                        if (isCurrent) {
                            Box(
                                Modifier.size(132.dp).clip(MaterialTheme.shapes.large).background(Color.Black.copy(alpha = 0.35f)),
                                contentAlignment = Alignment.Center,
                            ) { EqualizerBars(animate = isPlaying, color = Color.White) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        song.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    Text(
                        song.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}

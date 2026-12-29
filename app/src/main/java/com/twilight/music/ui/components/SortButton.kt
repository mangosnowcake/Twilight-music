package com.twilight.music.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.twilight.music.R
import com.twilight.music.data.SongSort

/**
 * The round sort button at the top of a folder or playlist. Opens a menu with the ways to sort its songs.
 * @param ownOrder also offer "My order" (null), for lists you can arrange yourself.
 */
@Composable
fun SortButton(sort: SongSort?, ownOrder: Boolean, onSort: (SongSort?) -> Unit) {
    val menu = rememberGlassMenu()
    val context = LocalContext.current
    FilledTonalIconButton(
        onClick = {
            val options = if (ownOrder) listOf(null) + SongSort.entries else SongSort.entries
            menu.open(
                options.map { option ->
                    GlassMenuItem(context.getString(option?.labelRes ?: R.string.sort_my_order), selected = option == sort) { onSort(option) }
                },
            )
        },
        modifier = Modifier.glassMenuAnchor(menu),
    ) {
        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = stringResource(R.string.sort_songs))
    }
}

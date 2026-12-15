package com.twilight.music.ui.settings

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import com.twilight.music.ui.components.GlassBottomSheet
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.twilight.music.container
import com.twilight.music.data.AppSettings
import com.twilight.music.ui.library.plural
import kotlinx.coroutines.launch

/** Lists every folder that contains music, each with a switch to include or leave it out. */
@Composable
fun MusicFoldersSheet(onDismiss: () -> Unit) {
    val container = LocalContext.current.container
    val folders by container.music.folders.collectAsStateWithLifecycle()
    val settings by container.settings.settings.collectAsStateWithLifecycle(AppSettings())
    val excluded = settings.excludedFolders
    val scope = rememberCoroutineScope()

    @Suppress("DEPRECATION")
    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding()) {
            Text(stringResource(R.string.music_folders), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 24.dp))
            Text(
                stringResource(R.string.music_folders_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            Row(
                Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(onClick = { scope.launch { container.settings.setExcludedFolders(emptySet()) } }) {
                    Text(stringResource(R.string.select_all))
                }
                OutlinedButton(onClick = {
                    scope.launch { container.settings.setExcludedFolders(folders.map { it.path }.toSet()) }
                }) { Text(stringResource(R.string.select_none)) }
            }
            if (folders.isEmpty()) {
                Text(
                    stringResource(R.string.no_folders_yet),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
                items(folders, key = { it.path }) { folder ->
                    val included = folder.path !in excluded
                    val toggle = { scope.launch { container.settings.setFolderIncluded(folder.path, !included) } }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                            .clip(MaterialTheme.shapes.large)
                            .clickable { toggle() }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(44.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(
                                    if (included) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (included) Icons.Rounded.Folder else Icons.Rounded.FolderOff,
                                contentDescription = null,
                                tint = if (included) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(folder.name ?: stringResource(R.string.phone_storage), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${folder.path.ifEmpty { "/" }} • ${plural(folder.songCount, R.plurals.songs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(checked = included, onCheckedChange = { toggle() })
                    }
                }
            }
        }
    }
}

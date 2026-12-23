package com.twilight.music.ui.settings

import android.app.Activity
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.twilight.music.R
import com.twilight.music.container
import com.twilight.music.data.AppLanguage
import com.twilight.music.data.BackupError
import com.twilight.music.data.BackupState
import com.twilight.music.ui.components.GlassBottomSheet
import com.twilight.music.ui.library.plural
import java.text.DateFormat
import java.time.LocalDate
import java.util.Date

/** Settings › Backup: the two buttons, or the progress while one of them is at work. */
@Composable
fun BackupSection() {
    val backup = LocalContext.current.container.backup
    val state by backup.state.collectAsStateWithLifecycle()
    var choosing by remember { mutableStateOf(false) }
    var warning by remember { mutableStateOf(false) }
    // Saved, because Android may restart the screen while the file picker is open.
    var withMusic by rememberSaveable { mutableStateOf(false) }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) backup.export(uri, withMusic)
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) backup.open(uri)
    }
    fun pickPlace(music: Boolean) {
        withMusic = music
        save.launch("Twilight-${LocalDate.now()}${if (music) "-music" else ""}.zip")
    }

    val working = state as? BackupState.Working
    if (working != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (working.importing) R.string.importing else R.string.exporting),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Text("${working.percent}%", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(progress = { working.percent / 100f }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = backup::cancel) { Text(stringResource(R.string.cancel)) }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilledTonalButton(onClick = { choosing = true }) {
                Icon(Icons.Rounded.FileUpload, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.backup_export))
            }
            // Some file apps label zip files differently; the file itself is checked after picking.
            FilledTonalButton(onClick = { open.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }) {
                Icon(Icons.Rounded.FileDownload, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.backup_import))
            }
        }
    }

    if (choosing) {
        ExportSheet(
            onSettings = { choosing = false; pickPlace(music = false) },
            onEverything = { choosing = false; warning = true },
            onDismiss = { choosing = false },
        )
    }
    if (warning) {
        AlertDialog(
            onDismissRequest = { warning = false },
            icon = { Icon(Icons.Rounded.LibraryMusic, null) },
            title = { Text(stringResource(R.string.backup_warn_title)) },
            text = { Text(stringResource(R.string.backup_warn_body)) },
            confirmButton = { Button(onClick = { warning = false; pickPlace(music = true) }) { Text(stringResource(R.string.backup_continue)) } },
            dismissButton = { TextButton(onClick = { warning = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun ExportSheet(onSettings: () -> Unit, onEverything: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val container = context.container
    val library by container.music.library.collectAsStateWithLifecycle()
    var bytes by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(library) { bytes = container.backup.musicBytes() }
    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.backup_what), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 8.dp))
            Choice(Icons.Rounded.Tune, stringResource(R.string.backup_settings), stringResource(R.string.backup_settings_desc), true, onSettings)
            Choice(
                Icons.Rounded.LibraryMusic,
                stringResource(R.string.backup_all),
                stringResource(
                    R.string.backup_all_desc,
                    plural(library.songs.size, R.plurals.songs),
                    bytes?.let { Formatter.formatShortFileSize(context, it) } ?: "…",
                ),
                library.songs.isNotEmpty(),
                onEverything,
            )
        }
    }
}

@Composable
private fun Choice(icon: ImageVector, title: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(colors.surfaceContainerHighest.copy(alpha = 0.6f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = colors.primary)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(2.dp))
            Text(description, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}

/** The questions and results, shown on whatever screen you're on, since a long backup may end while you're elsewhere. */
@Composable
fun BackupDialogs() {
    val context = LocalContext.current
    val backup = context.container.backup
    val state by backup.state.collectAsStateWithLifecycle()
    val language by backup.importedLanguage.collectAsStateWithLifecycle()

    LaunchedEffect(language) {
        val imported = language ?: return@LaunchedEffect
        backup.importedLanguage.value = null
        if (imported.tag != AppLanguage.current(context)) (context as? Activity)?.let { AppLanguage.set(it, imported.tag) }
    }

    when (val s = state) {
        BackupState.Idle, is BackupState.Working -> Unit
        is BackupState.Confirm -> {
            val locale = context.resources.configuration.locales[0]
            val date = remember(s, locale) { DateFormat.getDateInstance(DateFormat.LONG, locale).format(Date(s.info.createdAt)) }
            AlertDialog(
                onDismissRequest = backup::dismiss,
                icon = { Icon(Icons.Rounded.FileDownload, null) },
                title = { Text(stringResource(R.string.backup_confirm_title)) },
                text = {
                    Lines(
                        stringResource(R.string.backup_made_on, date),
                        stringResource(R.string.backup_confirm_body),
                        if (s.info.songs == 0) null
                        else stringResource(R.string.backup_confirm_music, plural(s.info.songs, R.plurals.songs), Formatter.formatShortFileSize(context, s.info.songBytes)),
                    )
                },
                confirmButton = { Button(onClick = { backup.import(s.info) }) { Text(stringResource(R.string.backup_import)) } },
                dismissButton = { TextButton(onClick = backup::dismiss) { Text(stringResource(R.string.cancel)) } },
            )
        }
        is BackupState.Exported -> Result(Icons.Rounded.Check, stringResource(R.string.backup_exported), backup::dismiss) {
            Lines(
                stringResource(R.string.backup_exported_body),
                if (s.unreadable > 0) stringResource(R.string.backup_unreadable, s.unreadable) else null,
            )
        }
        is BackupState.Imported -> Result(Icons.Rounded.Check, stringResource(R.string.backup_imported), backup::dismiss) {
            Lines(
                stringResource(R.string.backup_imported_body),
                if (s.added > 0) stringResource(R.string.backup_songs_added, s.added) else null,
                if (s.alreadyHere > 0) stringResource(R.string.backup_songs_skipped, s.alreadyHere) else null,
                if (s.missing > 0) stringResource(R.string.backup_songs_missing, s.missing) else null,
            )
        }
        is BackupState.Failed -> Result(
            Icons.Rounded.ErrorOutline,
            stringResource(if (s.importing) R.string.backup_import_failed else R.string.backup_export_failed),
            backup::dismiss,
        ) {
            Lines(
                stringResource(
                    when (s.error) {
                        BackupError.NotABackup -> R.string.backup_error_not
                        BackupError.TooNew -> R.string.backup_error_new
                        BackupError.NoSpace -> R.string.backup_error_space
                        BackupError.Other -> R.string.backup_error_other
                    },
                ),
            )
        }
    }
}

@Composable
private fun Result(icon: ImageVector, title: String, onDismiss: () -> Unit, text: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(icon, null) },
        title = { Text(title) },
        text = text,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } },
    )
}

@Composable
private fun Lines(vararg lines: String?) {
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        lines.filterNotNull().forEach { Text(it) }
    }
}

package com.twilight.music.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import com.twilight.music.ui.theme.colorCode
import com.twilight.music.ui.theme.parseColorCode
import androidx.compose.ui.graphics.drawscope.Stroke
import com.twilight.music.ui.components.popIn
import android.app.Activity
import com.twilight.music.data.AppLanguage
import com.twilight.music.ui.components.GlassBottomSheet
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.res.stringResource
import com.twilight.music.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Check
import com.twilight.music.ui.theme.TwilightPalette
import androidx.compose.foundation.Canvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Person
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.twilight.music.container
import com.twilight.music.data.ThemeMode
import com.twilight.music.ui.library.LibraryHeader
import com.twilight.music.ui.library.plural
import com.twilight.music.ui.library.listBottomPadding
import com.twilight.music.ui.theme.supportsDynamicColor
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val container = context.container
    val repo = container.settings
    val settings by container.currentSettings.collectAsStateWithLifecycle()
    val library by container.music.library.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = listBottomPadding(24.dp)),
    ) {
        LibraryHeader(stringResource(R.string.tab_settings), subtitle = null, onSearch = null)

        // ---- Appearance ----
        Section(stringResource(R.string.appearance)) {
            Text(stringResource(R.string.theme), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            ThemePicker(settings.themeMode) { mode -> scope.launch { repo.setThemeMode(mode) } }
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.color_palette), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            PalettePicker(
                selected = if (settings.dynamicColor && supportsDynamicColor) null else settings.palette,
                recentColors = settings.recentColors,
                onPalette = { scope.launch { repo.setPalette(it.name) } },
                onColor = { scope.launch { repo.setCustomColor(it) } },
            )
            if (supportsDynamicColor) {
                Spacer(Modifier.height(16.dp))
                SwitchRow(
                    icon = Icons.Rounded.Palette,
                    title = stringResource(R.string.colors_from_wallpaper),
                    checked = settings.dynamicColor,
                    onChange = { scope.launch { repo.setDynamicColor(it) } },
                )
            }
        }

        // ---- Language ----
        Section(stringResource(R.string.language)) {
            LanguageRow()
        }

        // ---- Sleep timer ----
        Section(stringResource(R.string.sleep_timer)) {
            CustomSleepTime(settings.customSleepMinutes) { scope.launch { repo.setCustomSleepMinutes(it) } }
            Spacer(Modifier.height(16.dp))
            SwitchRow(
                icon = Icons.AutoMirrored.Rounded.VolumeDown,
                title = stringResource(R.string.fade_out),
                checked = settings.sleepFadeOut,
                onChange = { scope.launch { repo.setSleepFadeOut(it) } },
            )
        }

        // ---- Bottom bar ----
        Section(stringResource(R.string.tabs)) {
            SwitchRow(
                icon = Icons.Rounded.Album,
                title = stringResource(R.string.tab_albums),
                checked = settings.showAlbumsTab,
                enabled = settings.showAlbumsTab || !settings.tabsFull,
                onChange = { scope.launch { repo.setShowAlbumsTab(it) } },
            )
            Spacer(Modifier.height(16.dp))
            SwitchRow(
                icon = Icons.Rounded.Person,
                title = stringResource(R.string.tab_artists),
                checked = settings.showArtistsTab,
                enabled = settings.showArtistsTab || !settings.tabsFull,
                onChange = { scope.launch { repo.setShowArtistsTab(it) } },
            )
            Spacer(Modifier.height(16.dp))
            SwitchRow(
                icon = Icons.Rounded.Folder,
                title = stringResource(R.string.tab_folders),
                checked = settings.showFoldersTab,
                enabled = settings.showFoldersTab || !settings.tabsFull,
                onChange = { scope.launch { repo.setShowFoldersTab(it) } },
            )
            if (settings.tabsFull) {
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(R.string.tabs_full),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // ---- Library ----
        Section(stringResource(R.string.library)) {
            Text(
                "${plural(library.songs.size, R.plurals.songs)} • ${plural(library.albums.size, R.plurals.albums)} • ${plural(library.artists.size, R.plurals.artists)}",
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(12.dp))
            var scanning by remember { mutableStateOf(false) }
            FilledTonalButton(
                onClick = {
                    scanning = true
                    scope.launch { container.music.refresh(); scanning = false }
                },
                enabled = !scanning,
            ) {
                Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (scanning) stringResource(R.string.scanning) else stringResource(R.string.rescan))
            }
        }

        // ---- Music folders ----
        val folders by container.music.folders.collectAsStateWithLifecycle()
        var showFolders by remember { mutableStateOf(false) }
        Section(stringResource(R.string.music_folders)) {
            val included = folders.count { it.path !in settings.excludedFolders }
            Text(
                if (folders.isEmpty()) stringResource(R.string.no_folders)
                else stringResource(R.string.folders_included, included, plural(folders.size, R.plurals.folders)),
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = { showFolders = true }, enabled = folders.isNotEmpty()) {
                Icon(Icons.Rounded.FolderOpen, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.choose_folders))
            }
        }
        if (showFolders) MusicFoldersSheet(onDismiss = { showFolders = false })

        // ---- Backup ----
        Section(stringResource(R.string.backup)) { BackupSection() }

        // The installed version, e.g. "Twilight 1.1".
        val version = remember(context) { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
        Text(
            "Twilight $version",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, top = 8.dp),
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.popIn().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.extraLarge)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(20.dp),
        ) { content() }
    }
}

@Composable
private fun ThemePicker(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val options = listOf(
        Triple(ThemeMode.System, stringResource(R.string.theme_auto), Icons.Rounded.BrightnessAuto),
        Triple(ThemeMode.Light, stringResource(R.string.theme_light), Icons.Rounded.LightMode),
        Triple(ThemeMode.Dark, stringResource(R.string.theme_dark), Icons.Rounded.DarkMode),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { index, (mode, label, icon) ->
            ToggleButton(
                checked = selected == mode,
                onCheckedChange = { onSelect(mode) },
                modifier = Modifier.weight(1f).height(56.dp),
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) {
                Icon(icon, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(label)
            }
        }
    }
}

/** The palettes as circles split into their two tones, then your own recent colors, then "+" to pick another. */
@Composable
private fun PalettePicker(
    selected: String?,
    recentColors: List<String>,
    onPalette: (TwilightPalette) -> Unit,
    onColor: (String) -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TwilightPalette.entries.forEach { palette ->
            val (main, partner) = remember(palette) { palette.tones() }
            val name = stringResource(palette.labelRes)
            Swatch(main, partner, palette.name == selected, stringResource(R.string.palette_desc, name), stringResource(R.string.palette_use, name)) {
                onPalette(palette)
            }
        }
        recentColors.forEach { code ->
            key(code) {
                val color = remember { parseColorCode(code) }
                if (color != null) {
                    Swatch(color, color, code == selected, stringResource(R.string.custom_color) + " " + code, stringResource(R.string.palette_use, code)) {
                        onColor(code)
                    }
                }
            }
        }
        FilledTonalIconButton(onClick = { picking = true }, modifier = Modifier.padding(3.dp).size(SwatchSize - 6.dp)) {
            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.custom_color))
        }
    }
    if (picking) {
        ColorPickerSheet(
            // Start from the color in use, so it can be fine-tuned.
            initial = selected?.let(::parseColorCode) ?: MaterialTheme.colorScheme.primary,
            onPick = { onColor(colorCode(it)) },
            onDismiss = { picking = false },
        )
    }
}

private val SwatchSize = 56.dp

@Composable
private fun Swatch(main: Color, partner: Color, isSelected: Boolean, description: String, clickLabel: String, onClick: () -> Unit) {
    // Keeps a pale circle visible on a background of nearly the same color (Dusk on its own beige).
    val outline = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    val ring = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(SwatchSize)
            .clip(CircleShape)
            .then(if (isSelected) Modifier.border(3.dp, ring, CircleShape) else Modifier)
            .clickable(onClickLabel = clickLabel, onClick = onClick)
            .semantics {
                contentDescription = description
                this.selected = isSelected
            }
            .padding(if (isSelected) 7.dp else 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // Two halves, split on the diagonal.
            drawCircle(partner)
            if (main != partner) drawArc(main, startAngle = 135f, sweepAngle = 180f, useCenter = true)
            val line = 1.dp.toPx()
            drawCircle(outline, radius = (size.minDimension - line) / 2, style = Stroke(line))
        }
        if (isSelected) {
            Box(
                Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Check, null, tint = ring, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

/** Pick the "Custom" sleep timer length: slider for big moves, +/- for single minutes. */
@Composable
private fun CustomSleepTime(minutes: Int, onChange: (Int) -> Unit) {
    var value by remember { mutableFloatStateOf(minutes.toFloat()) }
    LaunchedEffect(minutes) { value = minutes.toFloat() }
    val shown = value.roundToInt()

    Text(stringResource(R.string.custom_timer_length), style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = { onChange((shown - 1).coerceAtLeast(1)) }) {
            Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.one_minute_less))
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Text(
                if (shown >= 60) stringResource(R.string.hours_minutes, shown / 60, shown % 60) else stringResource(R.string.minutes, shown),
                style = MaterialTheme.typography.headlineMedium,
            )
        }
        FilledTonalIconButton(onClick = { onChange((shown + 1).coerceAtMost(MAX_MINUTES)) }) {
            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.one_minute_more))
        }
    }
    Slider(
        value = value,
        onValueChange = { value = it },
        onValueChangeFinished = { onChange(value.roundToInt().coerceIn(1, MAX_MINUTES)) },
        valueRange = 1f..MAX_MINUTES.toFloat(),
    )
}

private const val MAX_MINUTES = 180

/** The app's language: shows the current choice; tapping opens the list. */
@Composable
private fun LanguageRow() {
    val context = LocalContext.current
    val current = remember { AppLanguage.current(context) }
    val currentOption = AppLanguage.options.firstOrNull { it.tag == current } ?: AppLanguage.options.first()
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable { open = true }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Language, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Text(optionLabel(currentOption), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) {
        LanguageSheet(
            selected = current,
            onSelect = { tag ->
                open = false
                if (tag != current) (context as? Activity)?.let { AppLanguage.set(it, tag) }
            },
            onDismiss = { open = false },
        )
    }
}

/** The language list, in a frosted bottom panel. Each language is written in its own language. */
@Composable
private fun LanguageSheet(selected: String?, onSelect: (String?) -> Unit, onDismiss: () -> Unit) {
    GlassBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            Text(
                stringResource(R.string.language),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
            )
            AppLanguage.options.forEach { option ->
                val isSelected = option.tag == selected
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(MaterialTheme.shapes.large)
                        .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(option.tag) }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = isSelected, onClick = null)
                    Spacer(Modifier.width(16.dp))
                    Text(optionLabel(option), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/** A language's name; "Device default" is shown in the phone's language rather than the app's. */
@Composable
private fun optionLabel(option: AppLanguage.Option): String {
    val context = LocalContext.current
    return if (option.tag == null) remember(context) { AppLanguage.phoneDefaultLabel(context) } else stringResource(option.label)
}

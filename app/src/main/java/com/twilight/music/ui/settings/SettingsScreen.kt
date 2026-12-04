package com.twilight.music.ui.settings

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Check
import androidx.compose.ui.graphics.luminance
import com.twilight.music.ui.theme.TwilightPalette
import androidx.compose.foundation.Canvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.twilight.music.container
import com.twilight.music.data.AppSettings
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
    val settings by repo.settings.collectAsStateWithLifecycle(AppSettings())
    val library by container.music.library.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = listBottomPadding(24.dp)),
    ) {
        LibraryHeader("Settings", "Make Twilight yours", onSearch = null)

        // ---- Appearance ----
        Section("Appearance") {
            Text("Theme", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            ThemePicker(settings.themeMode) { mode -> scope.launch { repo.setThemeMode(mode) } }
            Spacer(Modifier.height(20.dp))
            Text("Color palette", style = MaterialTheme.typography.titleMedium)
            Text(
                if (settings.dynamicColor && supportsDynamicColor) "Picking one turns off wallpaper colors"
                else "Soft colors for the whole app",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            PalettePicker(
                selected = if (settings.dynamicColor && supportsDynamicColor) null else settings.palette,
                onSelect = { scope.launch { repo.setPalette(it.name) } },
            )
            if (supportsDynamicColor) {
                Spacer(Modifier.height(16.dp))
                SwitchRow(
                    icon = Icons.Rounded.Palette,
                    title = "Colors from wallpaper",
                    subtitle = "Use your phone's Material You colors instead of Twilight's",
                    checked = settings.dynamicColor,
                    onChange = { scope.launch { repo.setDynamicColor(it) } },
                )
            }
        }

        // ---- Sleep timer ----
        Section("Sleep timer") {
            CustomSleepTime(settings.customSleepMinutes) { scope.launch { repo.setCustomSleepMinutes(it) } }
            Spacer(Modifier.height(16.dp))
            SwitchRow(
                icon = Icons.AutoMirrored.Rounded.VolumeDown,
                title = "Fade out",
                subtitle = "Lower the volume over the last 30 seconds",
                checked = settings.sleepFadeOut,
                onChange = { scope.launch { repo.setSleepFadeOut(it) } },
            )
        }

        // ---- Library ----
        Section("Library") {
            Text(
                "${plural(library.songs.size, "song")} • ${plural(library.albums.size, "album")} • ${plural(library.artists.size, "artist")}",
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
                Text(if (scanning) "Scanning…" else "Rescan music")
            }
        }

        // ---- Music folders ----
        val folders by container.music.folders.collectAsStateWithLifecycle()
        var showFolders by remember { mutableStateOf(false) }
        Section("Music folders") {
            val included = folders.count { it.path !in settings.excludedFolders }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.FolderOpen, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Folders to scan", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (folders.isEmpty()) "No music folders found"
                        else "$included of ${plural(folders.size, "folder")} included",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = { showFolders = true }, enabled = folders.isNotEmpty()) {
                Text("Choose folders")
            }
        }
        if (showFolders) MusicFoldersSheet(onDismiss = { showFolders = false })

        Text(
            "Twilight 1.0",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, top = 8.dp),
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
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
        Triple(ThemeMode.System, "Auto", Icons.Rounded.BrightnessAuto),
        Triple(ThemeMode.Light, "Light", Icons.Rounded.LightMode),
        Triple(ThemeMode.Dark, "Dark", Icons.Rounded.DarkMode),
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

/** A row of palette swatches: a circle split like a pie chart into the palette's three colors. */
@Composable
private fun PalettePicker(selected: String?, onSelect: (TwilightPalette) -> Unit) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val ring = MaterialTheme.colorScheme.primary
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(TwilightPalette.entries) { palette ->
            val isSelected = palette.name == selected
            val colors = palette.swatch(dark)
            Box(
                Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .then(if (isSelected) Modifier.border(3.dp, ring, CircleShape) else Modifier)
                    .clickable(onClickLabel = "Use ${palette.label} colors") { onSelect(palette) }
                    .semantics {
                        contentDescription = "${palette.label} palette"
                        this.selected = isSelected
                    }
                    .padding(if (isSelected) 7.dp else 3.dp),
                contentAlignment = Alignment.Center,
            ) {
                // Pie: the main color takes half, the two accents a quarter each.
                Canvas(Modifier.fillMaxSize()) {
                    val sweeps = listOf(180f, 90f, 90f)
                    var start = -90f
                    colors.forEachIndexed { i, c ->
                        drawArc(c, startAngle = start, sweepAngle = sweeps[i], useCenter = true)
                        start += sweeps[i]
                    }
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
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Pick the "Custom" sleep timer length: slider for big moves, +/- for single minutes. */
@Composable
private fun CustomSleepTime(minutes: Int, onChange: (Int) -> Unit) {
    var value by remember { mutableFloatStateOf(minutes.toFloat()) }
    LaunchedEffect(minutes) { value = minutes.toFloat() }
    val shown = value.roundToInt()

    Text("Custom timer length", style = MaterialTheme.typography.titleMedium)
    Text(
        "Shown as the \"Custom\" option in the sleep timer",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = { onChange((shown - 1).coerceAtLeast(1)) }) {
            Icon(Icons.Rounded.Remove, contentDescription = "One minute less")
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Text(
                if (shown >= 60) "${shown / 60} h ${shown % 60} min" else "$shown min",
                style = MaterialTheme.typography.headlineMedium,
            )
        }
        FilledTonalIconButton(onClick = { onChange((shown + 1).coerceAtMost(MAX_MINUTES)) }) {
            Icon(Icons.Rounded.Add, contentDescription = "One minute more")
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

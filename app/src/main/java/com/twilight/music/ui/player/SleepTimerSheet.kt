package com.twilight.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.res.stringResource
import com.twilight.music.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.twilight.music.ui.components.GlassBottomSheet
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.twilight.music.container
import com.twilight.music.data.AppSettings
import com.twilight.music.data.formatDuration
import com.twilight.music.playback.SleepTimer
import com.twilight.music.playback.SleepTimerState
import kotlinx.coroutines.delay

/** Milliseconds left on a running timer, updated every second. */
@Composable
fun rememberSleepRemaining(state: SleepTimerState): Long {
    var remaining by remember(state) {
        mutableLongStateOf((state as? SleepTimerState.Running)?.remainingMs ?: 0L)
    }
    LaunchedEffect(state) {
        while (state is SleepTimerState.Running) {
            remaining = state.remainingMs
            delay(1000)
        }
    }
    return remaining
}

@Composable
fun SleepTimerSheet(onDismiss: () -> Unit) {
    val container = LocalContext.current.container
    val timer = container.sleepTimer
    val state by timer.state.collectAsStateWithLifecycle()
    val settings by container.settings.settings.collectAsStateWithLifecycle(AppSettings())

    // Turning the timer off slides the panel closed (rather than leaving it open on the picker).
    // The timer is cancelled only once the panel is gone: cancelling first would swap the panel's
    // content to the picker (a different height) halfway through the slide, which looks broken.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    // Slide the panel away, then change the timer (picking a time works the same way).
    fun closeThen(action: () -> Unit) {
        if (closing) return
        closing = true
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            action()
            onDismiss()
        }
    }
    val turnOff = { closeThen { timer.cancel() } }

    GlassBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        AnimatedContent(targetState = state, contentKey = { it::class }, label = "sleep") { shown ->
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(72.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = MaterialShapes.Cookie7Sided.toShape(),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.size(72.dp),
                    ) {}
                    Icon(Icons.Rounded.Bedtime, null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(32.dp))
                }
                Spacer(Modifier.height(12.dp))

                when (val s = shown) {
                    is SleepTimerState.Running -> RunningTimer(s, timer, onTurnOff = turnOff)
                    SleepTimerState.EndOfTrack -> {
                        Text(stringResource(R.string.sleep_stops_after_song), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(24.dp))
                        Button(onClick = turnOff, modifier = Modifier.height(52.dp)) { Text(stringResource(R.string.sleep_turn_off_timer)) }
                    }
                    SleepTimerState.Off -> {
                        Text(stringResource(R.string.sleep_timer), style = MaterialTheme.typography.headlineSmall)
                        Text(
                            stringResource(if (settings.sleepFadeOut) R.string.sleep_pauses_fade else R.string.sleep_pauses),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(20.dp))
                        PresetGrid(
                            onPreset = { m -> closeThen { timer.start(m) } },
                            customMinutes = settings.customSleepMinutes,
                            onEndOfTrack = { closeThen { timer.startEndOfTrack() } },
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            stringResource(R.string.sleep_change_custom),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RunningTimer(state: SleepTimerState.Running, timer: SleepTimer, onTurnOff: () -> Unit) {
    val remaining = rememberSleepRemaining(state)
    Text(stringResource(R.string.sleep_stops_in), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(formatDuration(remaining), style = MaterialTheme.typography.displayLarge)
    Spacer(Modifier.height(12.dp))
    LinearWavyProgressIndicator(
        progress = { if (state.totalMs > 0) remaining.toFloat() / state.totalMs else 0f },
        modifier = Modifier.fillMaxWidth().height(14.dp),
    )
    Spacer(Modifier.height(24.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledTonalButton(onClick = { timer.extend(5) }, modifier = Modifier.weight(1f).height(52.dp)) { Text(stringResource(R.string.sleep_add_5)) }
        FilledTonalButton(onClick = { timer.extend(15) }, modifier = Modifier.weight(1f).height(52.dp)) { Text(stringResource(R.string.sleep_add_15)) }
        Button(onClick = onTurnOff, modifier = Modifier.weight(1f).height(52.dp)) { Text(stringResource(R.string.turn_off)) }
    }
}

private data class SleepOption(val label: String, val icon: ImageVector?, val highlight: Boolean, val onClick: () -> Unit)

@Composable
private fun PresetGrid(onPreset: (Int) -> Unit, customMinutes: Int, onEndOfTrack: () -> Unit) {
    // A short row of common lengths, then your own time and "end of song" on a row of their own.
    val presets = SleepTimer.PRESET_MINUTES.map { m ->
        SleepOption(if (m < 60 || m % 60 != 0) stringResource(R.string.minutes, m) else stringResource(R.string.hours, m / 60), null, false) { onPreset(m) }
    }
    val specials = listOf(
        SleepOption(stringResource(R.string.sleep_custom, customMinutes), Icons.Rounded.Tune, true) { onPreset(customMinutes) },
        SleepOption(stringResource(R.string.end_of_song), Icons.Rounded.MusicNote, true) { onEndOfTrack() },
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(presets, specials).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { option -> OptionTile(option, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun OptionTile(option: SleepOption, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.height(64.dp),
        shape = MaterialTheme.shapes.large,
        color = if (option.highlight) colors.tertiaryContainer else colors.secondaryContainer,
        contentColor = if (option.highlight) colors.onTertiaryContainer else colors.onSecondaryContainer,
    ) {
        Row(
            Modifier.fillMaxSize().clickable(onClick = option.onClick).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            option.icon?.let { Icon(it, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)) }
            Text(option.label, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

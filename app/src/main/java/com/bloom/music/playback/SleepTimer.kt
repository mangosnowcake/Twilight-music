package com.bloom.music.playback

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.bloom.music.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

sealed interface SleepTimerState {
    data object Off : SleepTimerState

    /** Stops at [endsAtElapsed], a [SystemClock.elapsedRealtime] timestamp. */
    data class Running(val endsAtElapsed: Long, val totalMs: Long) : SleepTimerState {
        val remainingMs: Long get() = (endsAtElapsed - SystemClock.elapsedRealtime()).coerceAtLeast(0)
    }

    /** Stops when the current song finishes. */
    data object EndOfTrack : SleepTimerState
}

/** Pauses playback after a chosen time, optionally fading the volume out first. */
@OptIn(UnstableApi::class)
class SleepTimer(
    private val scope: CoroutineScope,
    private val settings: SettingsRepository,
) {
    private val _state = MutableStateFlow<SleepTimerState>(SleepTimerState.Off)
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    private var player: ExoPlayer? = null
    private var job: Job? = null

    private val endOfTrackListener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM &&
                _state.value == SleepTimerState.EndOfTrack
            ) {
                cancel()
            }
        }
    }

    fun attach(player: ExoPlayer) {
        this.player = player
        player.addListener(endOfTrackListener)
    }

    fun detach() {
        cancel()
        player?.removeListener(endOfTrackListener)
        player = null
    }

    fun start(minutes: Int) {
        cancel()
        val total = minutes * 60_000L
        val running = SleepTimerState.Running(SystemClock.elapsedRealtime() + total, total)
        _state.value = running
        job = scope.launch {
            val fade = settings.settings.first().sleepFadeOut
            val fadeMs = if (fade) minOf(FADE_MS, total) else 0L
            delay(running.remainingMs - fadeMs)
            if (fadeMs > 0) {
                val steps = 50
                repeat(steps) { i ->
                    player?.volume = 1f - (i + 1).toFloat() / steps
                    delay(fadeMs / steps)
                }
            }
            player?.pause()
            player?.volume = 1f
            _state.value = SleepTimerState.Off
        }
    }

    fun startEndOfTrack() {
        cancel()
        player?.pauseAtEndOfMediaItems = true
        _state.value = SleepTimerState.EndOfTrack
    }

    /** Adds time to a running timer, e.g. the "+5 min" button. */
    fun extend(minutes: Int) {
        val current = _state.value as? SleepTimerState.Running ?: return
        val remainingMinutes = (current.remainingMs / 60_000.0)
        start((remainingMinutes + minutes).toInt().coerceAtLeast(1))
    }

    fun cancel() {
        job?.cancel()
        job = null
        player?.volume = 1f
        player?.pauseAtEndOfMediaItems = false
        _state.value = SleepTimerState.Off
    }

    companion object {
        val PRESET_MINUTES = listOf(5, 10, 15, 30, 45, 60, 90)
        private const val FADE_MS = 30_000L
    }
}

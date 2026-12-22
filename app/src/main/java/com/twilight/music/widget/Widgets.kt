package com.twilight.music.widget

import android.app.PendingIntent
import androidx.media3.common.Player
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.view.View
import android.widget.RemoteViews
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.twilight.music.AppContainer
import com.twilight.music.MainActivity
import com.twilight.music.R
import com.twilight.music.container
import com.twilight.music.data.AppLanguage
import com.twilight.music.data.AppSettings
import com.twilight.music.data.CoverTarget
import com.twilight.music.data.EmbeddedArt
import com.twilight.music.data.ThemeMode
import com.twilight.music.playback.NowPlaying
import com.twilight.music.playback.PlayedSong
import com.twilight.music.playback.SleepTimerState
import com.twilight.music.ui.theme.schemeFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** 4×1: the app's mini player on the home screen. */
class BarWidget : PlayerWidget()

/** 4×2: the same, plus a row with every control, and the sleep timer. */
class WideWidget : PlayerWidget()

abstract class PlayerWidget : AppWidgetProvider() {
    /** The launcher asks for this when a widget is added, after a restart, and every now and then. */
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        val container = context.container
        container.appScope.launch {
            try {
                container.widgets.update()
            } finally {
                pending.finish()
            }
        }
    }
}

/** The widgets' buttons. */
class WidgetButtons : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = context.container
        val player = container.player
        val wasConnected = player.state.value.connected
        when (intent.action) {
            PLAY_PAUSE -> player.togglePlayPause()
            NEXT -> player.next()
            PREVIOUS -> player.previous()
            SHUFFLE -> player.toggleShuffle()
            REPEAT -> player.cycleRepeat()
            SLEEP -> {
                val timer = container.sleepTimer
                if (timer.state.value == SleepTimerState.Off) timer.start(container.currentSettings.value.customSleepMinutes) else timer.cancel()
                return
            }
            else -> return
        }
        if (wasConnected) return
        // The app was closed: connecting takes a moment, so stay alive until the song is going. Only then,
        // because Android holds back the next tap for as long as this one is being handled.
        val pending = goAsync()
        container.appScope.launch {
            withTimeoutOrNull(5000) { container.lastPlayed.now.first { it.isPlaying } }
            pending.finish()
        }
    }

    companion object {
        const val PLAY_PAUSE = "com.twilight.music.widget.PLAY_PAUSE"
        const val NEXT = "com.twilight.music.widget.NEXT"
        const val PREVIOUS = "com.twilight.music.widget.PREVIOUS"
        const val SHUFFLE = "com.twilight.music.widget.SHUFFLE"
        const val REPEAT = "com.twilight.music.widget.REPEAT"

        /** Starts a sleep timer of your custom length, or turns the running one off. */
        const val SLEEP = "com.twilight.music.widget.SLEEP"
    }
}

/** Keeps the widgets on the home screen in step with the music, the sleep timer and the app's theme. */
class Widgets(private val context: Context, private val container: AppContainer) {
    private val manager = AppWidgetManager.getInstance(context)
    private val busy = Mutex()
    private var painted: Painted? = null
    private val coverSize = (COVER_DP * context.resources.displayMetrics.density).toInt()

    /** The slow part (loading and blurring the cover), kept until the song or the theme changes. */
    private class Painted(val key: Any, val cover: Bitmap?, val day: Look, val night: Look)
    private class Look(val colors: ColorScheme, val glass: Bitmap, val placeholder: Bitmap)

    fun start() {
        container.appScope.launch {
            combine(container.lastPlayed.now, container.sleepTimer.state, container.currentSettings, container.covers.covers) { now, timer, settings, covers ->
                listOf(now, timer, settings.palette, settings.dynamicColor, settings.themeMode, covers)
            }.distinctUntilChanged().collectLatest {
                delay(80) // a song change comes as several small changes: draw once
                update()
            }
        }
    }

    suspend fun update() = busy.withLock {
        val bar = manager.getAppWidgetIds(ComponentName(context, BarWidget::class.java))
        val wide = manager.getAppWidgetIds(ComponentName(context, WideWidget::class.java))
        if (bar.isEmpty() && wide.isEmpty()) {
            painted = null
            return@withLock
        }
        val now = container.lastPlayed.now.value
        val timer = container.sleepTimer.state.value
        val look = paint(now.song, container.currentSettings.value)
        if (bar.isNotEmpty()) manager.updateAppWidget(bar, build(R.layout.widget_bar, now, timer, look, wide = false))
        if (wide.isNotEmpty()) manager.updateAppWidget(wide, build(R.layout.widget_wide, now, timer, look, wide = true))
    }

    private suspend fun paint(song: PlayedSong?, settings: AppSettings): Painted {
        val art = song?.let(::artFor)
        val colors = schemes(settings)
        val key = listOf(art, colors.first.primary, colors.first.surface, colors.second.primary, colors.second.surface)
        painted?.let { if (it.key == key) return it }
        val cover = art?.let { loadCover(it) }
        return withContext(Dispatchers.Default) {
            fun look(scheme: ColorScheme) = Look(scheme, WidgetPainter.glass(cover, scheme, isDark(scheme)), WidgetPainter.placeholder(scheme, coverSize))
            val day = look(colors.first)
            Painted(key, cover, day, if (colors.first === colors.second) day else look(colors.second))
        }.also { painted = it }
    }

    /** The app's colors for day and night; the same twice when the app is set to always light or always dark. */
    private fun schemes(settings: AppSettings): Pair<ColorScheme, ColorScheme> {
        fun scheme(dark: Boolean) = when {
            !settings.dynamicColor -> schemeFor(settings.palette, dark)
            dark -> dynamicDarkColorScheme(context)
            else -> dynamicLightColorScheme(context)
        }
        return when (settings.themeMode) {
            ThemeMode.System -> scheme(false) to scheme(true)
            ThemeMode.Light -> scheme(false).let { it to it }
            ThemeMode.Dark -> scheme(true).let { it to it }
        }
    }

    private fun isDark(colors: ColorScheme) = colors.surface.red < 0.5f

    /** Same order as in the app: the song's own custom cover, its album's, then the picture in the file. */
    private fun artFor(song: PlayedSong): Any {
        val covers = container.covers.covers.value
        return covers[CoverTarget.ForSong(song.id).key] ?: covers[CoverTarget.ForAlbum(song.albumId).key] ?: EmbeddedArt(song.uri, song.albumId)
    }

    private suspend fun loadCover(art: Any): Bitmap? {
        val result = context.imageLoader.execute(ImageRequest.Builder(context).data(art).size(coverSize).allowHardware(false).build())
        val bitmap = (result as? SuccessResult)?.image?.toBitmap() ?: return null
        // Pictures cross over to the launcher, which only accepts so much: never send more than is shown.
        return withContext(Dispatchers.Default) {
            val side = minOf(bitmap.width, bitmap.height)
            val square = Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side)
            Bitmap.createScaledBitmap(square, coverSize, coverSize, true)
        }
    }

    private fun build(layout: Int, now: NowPlaying, timer: SleepTimerState, painted: Painted, wide: Boolean): RemoteViews {
        val texts = AppLanguage.localized(context)
        val day = painted.day.colors
        val night = painted.night.colors
        return RemoteViews(context.packageName, layout).apply {
            fun icon(id: Int, color: (ColorScheme) -> Color) = setColorInt(id, "setColorFilter", color(day).toArgb(), color(night).toArgb())
            fun text(id: Int, color: (ColorScheme) -> Color) = setColorInt(id, "setTextColor", color(day).toArgb(), color(night).toArgb())
            fun fill(id: Int, color: (ColorScheme) -> Color) = setColorStateList(
                id, "setBackgroundTintList", ColorStateList.valueOf(color(day).toArgb()), ColorStateList.valueOf(color(night).toArgb()),
            )
            fun picture(id: Int, bitmap: (Look) -> Bitmap) =
                setIcon(id, "setImageIcon", Icon.createWithBitmap(bitmap(painted.day)), Icon.createWithBitmap(bitmap(painted.night)))
            fun button(id: Int, action: String, label: Int) {
                setOnClickPendingIntent(id, buttonIntent(action))
                setContentDescription(id, texts.getString(label))
            }

            picture(R.id.widget_glass) { it.glass }
            setOnClickPendingIntent(android.R.id.background, openApp())

            // Cover
            if (painted.cover != null && now.song != null) {
                setImageViewBitmap(R.id.widget_cover, painted.cover)
                setViewVisibility(R.id.widget_note, View.GONE)
            } else {
                picture(R.id.widget_cover) { it.placeholder }
                setViewVisibility(R.id.widget_note, View.VISIBLE)
                icon(R.id.widget_note) { it.onPrimaryContainer.copy(alpha = 0.6f) }
            }

            // Song
            setTextViewText(R.id.widget_title, now.song?.title ?: texts.getString(R.string.widget_nothing))
            setTextViewText(R.id.widget_artist, now.song?.artist ?: texts.getString(R.string.widget_pick))
            text(R.id.widget_title) { it.onSurface }
            text(R.id.widget_artist) { lerp(it.onSurfaceVariant, it.onSurface, 0.4f) }

            // Controls: like in the app, the play button is a circle while paused and squarish while playing.
            setImageViewResource(R.id.widget_play, if (now.isPlaying) R.drawable.widget_pause else R.drawable.widget_play)
            setInt(R.id.widget_play, "setBackgroundResource", if (now.isPlaying) R.drawable.widget_button_playing else R.drawable.widget_button_paused)
            fill(R.id.widget_play) { it.primary }
            icon(R.id.widget_play) { it.onPrimary }
            button(R.id.widget_play, WidgetButtons.PLAY_PAUSE, if (now.isPlaying) R.string.pause else R.string.play)
            icon(R.id.widget_next) { it.onSurface }
            button(R.id.widget_next, WidgetButtons.NEXT, R.string.next)
            if (now.song == null) setOnClickPendingIntent(R.id.widget_play, openApp())

            if (wide) {
                icon(R.id.widget_previous) { it.onSurface }
                button(R.id.widget_previous, WidgetButtons.PREVIOUS, R.string.previous)
                // On: the theme's main color and a dot underneath, like in the app.
                val repeating = now.repeatMode != Player.REPEAT_MODE_OFF
                fun state(label: Int, on: Boolean) = "${texts.getString(label)}, ${texts.getString(if (on) R.string.state_on else R.string.state_off)}"
                setImageViewResource(R.id.widget_shuffle, if (now.shuffle) R.drawable.widget_shuffle_on else R.drawable.widget_shuffle)
                icon(R.id.widget_shuffle) { if (now.shuffle) it.primary else it.onSurfaceVariant.copy(alpha = 0.65f) }
                button(R.id.widget_shuffle, WidgetButtons.SHUFFLE, R.string.shuffle)
                setContentDescription(R.id.widget_shuffle, state(R.string.shuffle, now.shuffle))
                setImageViewResource(
                    R.id.widget_repeat,
                    when (now.repeatMode) {
                        Player.REPEAT_MODE_ONE -> R.drawable.widget_repeat_one
                        Player.REPEAT_MODE_ALL -> R.drawable.widget_repeat_on
                        else -> R.drawable.widget_repeat
                    },
                )
                icon(R.id.widget_repeat) { if (repeating) it.primary else it.onSurfaceVariant.copy(alpha = 0.65f) }
                button(R.id.widget_repeat, WidgetButtons.REPEAT, R.string.repeat)
                setContentDescription(R.id.widget_repeat, state(R.string.repeat, repeating))
                sleepTimer(timer, texts)
                val timing = timer != SleepTimerState.Off
                fill(R.id.widget_timer) { if (timing) it.tertiaryContainer.copy(alpha = 0.85f) else it.onSurface.copy(alpha = 0.08f) }
                icon(R.id.widget_timer_icon) { if (timing) it.onTertiaryContainer else it.onSurfaceVariant }
                // A timer only makes sense with music on; otherwise this opens the app like the rest of the widget.
                setOnClickPendingIntent(R.id.widget_timer, if (timing || now.isPlaying) buttonIntent(WidgetButtons.SLEEP) else openApp())
                text(R.id.widget_timer_countdown) { it.onTertiaryContainer }
                text(R.id.widget_timer_label) { it.onTertiaryContainer }
            }
        }
    }

    private fun RemoteViews.sleepTimer(timer: SleepTimerState, texts: Context) {
        val running = timer as? SleepTimerState.Running
        setViewVisibility(R.id.widget_timer_countdown, if (running != null) View.VISIBLE else View.GONE)
        setViewVisibility(R.id.widget_timer_label, if (timer == SleepTimerState.EndOfTrack) View.VISIBLE else View.GONE)
        setTextViewText(R.id.widget_timer_label, texts.getString(R.string.end_of_song))
        setContentDescription(R.id.widget_timer, texts.getString(if (timer == SleepTimerState.Off) R.string.sleep_timer else R.string.sleep_turn_off_timer))
        // The home screen counts down by itself from here, so the app doesn't have to wake up every second.
        setChronometerCountDown(R.id.widget_timer_countdown, true)
        setChronometer(R.id.widget_timer_countdown, running?.endsAtElapsed ?: 0L, null, running != null)
    }

    private fun buttonIntent(action: String): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, WidgetButtons::class.java).setAction(action).addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context, 1,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        /** The biggest the cover is shown (see widget_wide.xml). */
        const val COVER_DP = 88
    }
}

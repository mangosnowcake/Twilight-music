package com.twilight.music

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.crossfade
import com.twilight.music.data.CoverRepository
import com.twilight.music.data.EmbeddedArtFetcher
import com.twilight.music.data.EmbeddedArtKeyer
import com.twilight.music.data.LikesRepository
import com.twilight.music.data.MusicRepository
import com.twilight.music.data.PlaylistRepository
import com.twilight.music.data.SettingsRepository
import com.twilight.music.playback.PlayerConnection
import com.twilight.music.playback.SleepTimer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import com.twilight.music.data.AppSettings

/** Holds the app-wide singletons. Kept deliberately simple: no dependency-injection library. */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settings = SettingsRepository(context)
    /** Settings, loaded once at start-up and kept ready, so screens never flash the defaults first. */
    val currentSettings = settings.settings.stateIn(appScope, SharingStarted.Eagerly, AppSettings())
    val music = MusicRepository(context, appScope, settings)
    val covers = CoverRepository(context)
    val playlists = PlaylistRepository(context, appScope)
    val likes = LikesRepository(context, appScope)
    val sleepTimer = SleepTimer(appScope, settings)
    val player = PlayerConnection(context, appScope)
}

class TwilightApp : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(EmbeddedArtKeyer())
                add(EmbeddedArtFetcher.Factory(this@TwilightApp))
            }
            .crossfade(true)
            .build()
}

val Context.container: AppContainer get() = (applicationContext as TwilightApp).container

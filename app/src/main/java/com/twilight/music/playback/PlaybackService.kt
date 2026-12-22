package com.twilight.music.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.twilight.music.MainActivity
import com.twilight.music.container
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Plays music in the background. Media3 shows the notification, lock-screen controls and
 * handles headset / Bluetooth buttons for us.
 */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true) // pause when headphones are unplugged
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        session = MediaSession.Builder(this, PlayOnSkip(player))
            .setSessionActivity(openApp)
            .setCallback(Callback())
            .build()

        container.sleepTimer.attach(player)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        container.sleepTimer.detach()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    /** Media items arrive from the controller without their file URI; restore it here. */
    private class Callback : MediaSession.Callback {
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> =
            Futures.immediateFuture(
                mediaItems.map { item ->
                    val uri = item.requestMetadata.mediaUri
                    if (item.localConfiguration == null && uri != null) item.buildUpon().setUri(uri).build() else item
                }.toMutableList(),
            )
    }
}

/**
 * Next and previous always start the music, even if it was paused. Done here rather than in the app's buttons
 * so that it's the same everywhere: cover swipes, notification, lock screen, headset and car.
 */
private class PlayOnSkip(player: Player) : ForwardingPlayer(player) {
    override fun seekToNext() = skip(hasNextMediaItem()) { super.seekToNext() }
    override fun seekToNextMediaItem() = skip(hasNextMediaItem()) { super.seekToNextMediaItem() }
    override fun seekToPrevious() = skip(mediaItemCount > 0) { super.seekToPrevious() }
    override fun seekToPreviousMediaItem() = skip(hasPreviousMediaItem()) { super.seekToPreviousMediaItem() }

    /** [possible] is false at the end of the queue: pressing next there shouldn't resume the current song. */
    private inline fun skip(possible: Boolean, seek: () -> Unit) {
        seek()
        if (!possible) return
        if (playbackState == Player.STATE_IDLE) prepare()
        play()
    }
}

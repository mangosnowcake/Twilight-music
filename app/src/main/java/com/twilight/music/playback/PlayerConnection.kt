package com.twilight.music.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.twilight.music.data.EmbeddedArt
import com.twilight.music.data.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

data class PlayerState(
    val connected: Boolean = false,
    val currentSongId: Long? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val durationMs: Long = 0,
    val queueIds: List<Long> = emptyList(),
    val currentIndex: Int = -1,
    /** Goes up by one on every seek or song change, so the UI re-reads the position even when paused. */
    val positionJumps: Int = 0,
    /**
     * The songs a swipe on the cover would go to. These follow shuffle order and wrap around with
     * repeat-all; null when there is no song on that side.
     */
    val previousSongId: Long? = null,
    val nextSongId: Long? = null,
)

/**
 * The UI's handle on the [PlaybackService]. Wraps a Media3 [MediaController] and exposes its
 * state as a Flow that Compose can collect.
 */
class PlayerConnection(
    private val context: Context,
    @Suppress("unused") private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private var controller: MediaController? = null
    private var jumps = 0
    private var connecting = false
    private val pending = mutableListOf<(MediaController) -> Unit>()

    /** Looks up the cover to send to the notification / lock screen. Set by the UI layer. */
    var artworkResolver: (Song) -> Any = { EmbeddedArt(it.uri, it.albumId) }

    val currentPositionMs: Long get() = controller?.currentPosition ?: 0L

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.contains(Player.EVENT_POSITION_DISCONTINUITY)) jumps++
            publish(player, rebuildQueue = events.contains(Player.EVENT_TIMELINE_CHANGED))
        }
    }

    fun connect() {
        if (controller != null || connecting) return
        connecting = true
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            connecting = false
            val c = runCatching { future.get() }.getOrNull() ?: return@addListener
            controller = c
            c.addListener(listener)
            publish(c, rebuildQueue = true)
            pending.forEach { it(c) }
            pending.clear()
        }, ContextCompat.getMainExecutor(context))
    }

    private fun withController(action: (MediaController) -> Unit) {
        controller?.let(action) ?: run {
            pending += action
            connect()
        }
    }

    private fun publish(player: Player, rebuildQueue: Boolean) {
        val queue = if (rebuildQueue) {
            List(player.mediaItemCount) { player.getMediaItemAt(it).mediaId.toLongOrNull() ?: -1L }
        } else {
            _state.value.queueIds
        }
        _state.value = PlayerState(
            connected = true,
            currentSongId = player.currentMediaItem?.mediaId?.toLongOrNull(),
            isPlaying = player.isPlaying,
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
            shuffle = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
            durationMs = player.duration.takeIf { it > 0 } ?: 0L,
            queueIds = queue,
            currentIndex = player.currentMediaItemIndex,
            positionJumps = jumps,
            previousSongId = player.previousMediaItemIndex.takeIf { it != C.INDEX_UNSET }
                ?.let { player.getMediaItemAt(it).mediaId.toLongOrNull() },
            nextSongId = player.nextMediaItemIndex.takeIf { it != C.INDEX_UNSET }
                ?.let { player.getMediaItemAt(it).mediaId.toLongOrNull() },
        )
    }

    private fun Song.toMediaItem(): MediaItem {
        val artworkUri = when (val art = artworkResolver(this)) {
            is File -> art.toUri()
            else -> null
        }
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(uri)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setArtworkUri(artworkUri)
                    .setIsPlayable(true)
                    .setIsBrowsable(false)
                    .build(),
            )
            .build()
    }

    // ---- Commands ----

    fun playSongs(songs: List<Song>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        withController { c ->
            c.shuffleModeEnabled = shuffle
            val start = if (shuffle && startIndex == 0) songs.indices.random() else startIndex
            c.setMediaItems(songs.map { it.toMediaItem() }, start, 0L)
            c.prepare()
            c.play()
        }
    }

    fun playNext(song: Song) = withController { c ->
        if (c.mediaItemCount == 0) playSongs(listOf(song))
        else c.addMediaItem(c.currentMediaItemIndex + 1, song.toMediaItem())
    }

    fun addToQueue(song: Song) = withController { c ->
        if (c.mediaItemCount == 0) playSongs(listOf(song)) else c.addMediaItem(song.toMediaItem())
    }

    fun togglePlayPause() = withController { c -> if (c.isPlaying) c.pause() else { if (c.playbackState == Player.STATE_IDLE) c.prepare(); c.play() } }
    fun next() = withController { it.seekToNext() }
    fun previous() = withController { it.seekToPrevious() }

    /** Straight to the next / previous song (unlike [previous], never just restarts the current one). */
    fun skipToNextSong() = withController { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }
    fun skipToPreviousSong() = withController { if (it.hasPreviousMediaItem()) it.seekToPreviousMediaItem() }
    fun seekTo(positionMs: Long) = withController { it.seekTo(positionMs) }

    /** Jumps forward (positive) or back (negative) within the current song. */
    fun seekBy(deltaMs: Long) = withController { c ->
        val duration = c.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        c.seekTo((c.currentPosition + deltaMs).coerceIn(0L, duration))
    }
    fun skipToQueueIndex(index: Int) = withController { it.seekTo(index, 0L); it.play() }
    fun removeFromQueue(index: Int) = withController { it.removeMediaItem(index) }
    fun moveInQueue(from: Int, to: Int) = withController { it.moveMediaItem(from, to) }
    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }

    fun cycleRepeat() = withController {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    /** Re-sends metadata after the user changes a cover so the notification picks it up. */
    fun refreshMetadata(songsById: Map<Long, Song>) = withController { c ->
        for (i in 0 until c.mediaItemCount) {
            val item = c.getMediaItemAt(i)
            val song = songsById[item.mediaId.toLongOrNull()] ?: continue
            val updated = song.toMediaItem()
            if (updated.mediaMetadata.artworkUri != item.mediaMetadata.artworkUri) {
                c.replaceMediaItem(i, updated)
            }
        }
    }
}

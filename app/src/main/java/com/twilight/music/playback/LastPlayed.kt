package com.twilight.music.playback

import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** A song as the player knows it; enough to show it and to play it again later. */
data class PlayedSong(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val artworkUri: Uri?,
)

/** What the home screen widgets show. */
data class NowPlaying(
    val song: PlayedSong? = null,
    val isPlaying: Boolean = false,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
)

/**
 * Follows the player directly (not through the app's screens), and remembers the queue on disk. So the
 * widgets stay right while the app itself is closed, and pressing play there picks up where you left off.
 */
class LastPlayed(context: Context, private val scope: CoroutineScope) {
    private val file = File(context.filesDir, "last_queue.json")
    private val spot = context.getSharedPreferences("last_spot", Context.MODE_PRIVATE)

    private val _now = MutableStateFlow(NowPlaying())
    val now: StateFlow<NowPlaying> = _now.asStateFlow()

    private var player: Player? = null
    private var saving: Job? = null

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            publish(player)
            if (events.contains(Player.EVENT_TIMELINE_CHANGED)) saveQueue(player)
            if (events.containsAny(Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED, Player.EVENT_REPEAT_MODE_CHANGED)) saveSpot(player)
        }
    }

    init {
        scope.launch {
            val saved = withContext(Dispatchers.IO) { read() }
            // Unless something started playing meanwhile.
            if (player == null) _now.value = NowPlaying(saved.getOrNull(spot.getInt(INDEX, 0)), shuffle = spot.getBoolean(SHUFFLE, false), repeatMode = spot.getInt(REPEAT, Player.REPEAT_MODE_OFF))
        }
    }

    fun attach(player: Player) {
        this.player = player
        player.addListener(listener)
    }

    fun detach() {
        player?.let {
            saveSpot(it)
            it.removeListener(listener)
        }
        player = null
        _now.value = _now.value.copy(isPlaying = false)
    }

    /** The queue as it was, ready to hand back to [player]; null if there's nothing to resume. */
    suspend fun resume(player: Player): MediaSession.MediaItemsWithStartPosition? {
        val songs = withContext(Dispatchers.IO) { read() }
        if (songs.isEmpty()) return null
        val index = spot.getInt(INDEX, 0).coerceIn(songs.indices)
        val items = MediaSession.MediaItemsWithStartPosition(songs.map { it.toMediaItem() }, index, spot.getLong(POSITION, 0L))
        player.shuffleModeEnabled = spot.getBoolean(SHUFFLE, false)
        player.repeatMode = spot.getInt(REPEAT, Player.REPEAT_MODE_OFF)
        return items
    }

    private fun publish(player: Player) {
        val song = player.currentMediaItem?.toPlayedSong()
        // Before the first song is loaded, keep showing the last one.
        if (song == null && player.currentTimeline.isEmpty && player.playbackState == Player.STATE_IDLE) return
        // "Playing" from the listener's point of view: not flickering to paused while a song loads.
        val playing = player.playWhenReady && player.playbackState != Player.STATE_ENDED && player.playbackState != Player.STATE_IDLE
        _now.value = NowPlaying(song, playing, player.shuffleModeEnabled, player.repeatMode)
    }

    private fun saveQueue(player: Player) {
        val songs = List(player.mediaItemCount) { player.getMediaItemAt(it) }
        saving?.cancel()
        saving = scope.launch {
            delay(300) // several changes in a row (dragging songs around) are saved once
            withContext(Dispatchers.IO) {
                val json = JSONArray()
                songs.mapNotNull { it.toPlayedSong() }.forEach { s ->
                    json.put(
                        JSONObject().put("id", s.id).put("uri", s.uri.toString()).put("title", s.title).put("artist", s.artist)
                            .put("album", s.album).put("albumId", s.albumId).put("art", s.artworkUri?.toString()),
                    )
                }
                val tmp = File(file.parentFile, "${file.name}.tmp")
                tmp.writeText(json.toString())
                if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
            }
        }
    }

    private fun saveSpot(player: Player) {
        if (player.mediaItemCount == 0) return
        spot.edit().putInt(INDEX, player.currentMediaItemIndex).putLong(POSITION, player.currentPosition.coerceAtLeast(0L))
            .putBoolean(SHUFFLE, player.shuffleModeEnabled).putInt(REPEAT, player.repeatMode).apply()
    }

    private fun read(): List<PlayedSong> = runCatching {
        if (!file.exists()) return emptyList()
        val json = JSONArray(file.readText())
        List(json.length()) { i ->
            val o = json.getJSONObject(i)
            PlayedSong(
                o.getLong("id"), o.getString("uri").toUri(), o.getString("title"), o.getString("artist"),
                o.getString("album"), o.getLong("albumId"), o.optString("art").ifEmpty { null }?.toUri(),
            )
        }
    }.getOrDefault(emptyList())

    private companion object {
        const val INDEX = "index"
        const val POSITION = "position"
        const val SHUFFLE = "shuffle"
        const val REPEAT = "repeat"
    }
}

private const val ALBUM_ID = "album_id"

fun PlayedSong.toMediaItem(): MediaItem =
    MediaItem.Builder()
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
                .setExtras(Bundle().apply { putLong(ALBUM_ID, albumId) })
                .build(),
        )
        .build()

private fun MediaItem.toPlayedSong(): PlayedSong? {
    val uri = localConfiguration?.uri ?: requestMetadata.mediaUri ?: return null
    return PlayedSong(
        id = mediaId.toLongOrNull() ?: return null,
        uri = uri,
        title = mediaMetadata.title?.toString().orEmpty(),
        artist = mediaMetadata.artist?.toString().orEmpty(),
        album = mediaMetadata.albumTitle?.toString().orEmpty(),
        albumId = mediaMetadata.extras?.getLong(ALBUM_ID, C.INDEX_UNSET.toLong()) ?: C.INDEX_UNSET.toLong(),
        artworkUri = mediaMetadata.artworkUri,
    )
}

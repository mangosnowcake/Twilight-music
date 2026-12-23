package com.twilight.music.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/** What a custom cover is attached to. */
sealed interface CoverTarget {
    val key: String

    data class ForSong(val songId: Long) : CoverTarget {
        override val key get() = "song_$songId"
    }

    data class ForAlbum(val albumId: Long) : CoverTarget {
        override val key get() = "album_$albumId"
    }

    data class ForPlaylist(val playlistId: Long) : CoverTarget {
        override val key get() = "playlist_$playlistId"
    }
}

/** Embedded artwork read from the audio file itself. Loaded by [EmbeddedArtFetcher]. */
data class EmbeddedArt(val songUri: Uri, val albumId: Long)

/**
 * Stores covers the user made in the cover editor, as JPEG files in app storage.
 * Each save gets a new file name so image caches never show the old picture.
 */
class CoverRepository(context: Context) {
    private val dir = File(context.filesDir, "covers").apply { mkdirs() }

    private val _covers = MutableStateFlow(scan())
    /** Map of target key (see [CoverTarget.key]) to cover file. */
    val covers: StateFlow<Map<String, File>> = _covers.asStateFlow()

    private fun scan(): Map<String, File> =
        dir.listFiles().orEmpty()
            .filter { it.extension == "jpg" }
            .groupBy { it.name.substringBeforeLast('-') }
            .mapValues { (_, files) -> files.maxBy { it.lastModified() } }

    suspend fun save(target: CoverTarget, bitmap: Bitmap) = withContext(Dispatchers.IO) {
        val file = File(dir, "${target.key}-${System.currentTimeMillis()}.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        deleteFiles(target, except = file)
        _covers.value = _covers.value + (target.key to file)
    }

    /** Uses an existing picture, e.g. from a backup, as [target]'s cover. */
    suspend fun import(target: CoverTarget, picture: File) = withContext(Dispatchers.IO) {
        val file = File(dir, "${target.key}-${System.currentTimeMillis()}.jpg")
        picture.copyTo(file, overwrite = true)
        deleteFiles(target, except = file)
        _covers.value = _covers.value + (target.key to file)
    }

    suspend fun remove(target: CoverTarget) = withContext(Dispatchers.IO) {
        deleteFiles(target, except = null)
        _covers.value = _covers.value - target.key
    }

    private fun deleteFiles(target: CoverTarget, except: File?) {
        dir.listFiles().orEmpty()
            .filter { it.name.startsWith("${target.key}-") && it != except }
            .forEach { it.delete() }
    }
}

/** Picks the picture to show for a song: its own custom cover, then its album's, then embedded art. */
fun Map<String, File>.artworkFor(song: Song): Any =
    this[CoverTarget.ForSong(song.id).key]
        ?: this[CoverTarget.ForAlbum(song.albumId).key]
        ?: EmbeddedArt(song.uri, song.albumId)

fun Map<String, File>.artworkFor(album: Album): Any =
    this[CoverTarget.ForAlbum(album.id).key] ?: EmbeddedArt(album.artSong.uri, album.id)

/** A playlist's own cover, else its first song's picture, else null (shows the default gradient). */
fun Map<String, File>.artworkFor(playlist: Playlist, library: Library): Any? =
    this[CoverTarget.ForPlaylist(playlist.id).key]
        ?: playlist.songIds.firstNotNullOfOrNull { library.songsById[it] }?.let { artworkFor(it) }

fun Map<String, File>.hasCustomCover(target: CoverTarget): Boolean = containsKey(target.key)

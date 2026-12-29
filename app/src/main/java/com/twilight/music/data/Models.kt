package com.twilight.music.data

import android.net.Uri
import com.twilight.music.R
import androidx.annotation.StringRes

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val artistId: Long,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val trackNumber: Int,
    val year: Int,
    val dateAdded: Long,
    val uri: Uri,
    /** Folder the file is in, relative to phone storage, e.g. "Music/" or "Download/Podcasts/". */
    val folder: String = "",
)

/** A folder that contains music, for the "Music folders" setting. */
data class MusicFolder(val path: String, val songCount: Int) {
    /** Last part of the path, e.g. "Podcasts" for "Download/Podcasts/". */
    val name: String? get() = path.trimEnd('/').substringAfterLast('/').ifEmpty { null } // null: the storage root
}

/** The library's songs that are in one folder, for the Folders tab. */
data class SongFolder(val path: String, val songs: List<Song>) {
    private val parts get() = path.trim('/').split('/').filter { it.isNotEmpty() }
    /** Last part of the path. Null for the storage root. */
    val name: String? get() = parts.lastOrNull()
    /** The folders it's inside, e.g. "Music/Rock" for "Music/Rock/Live/". Null when it isn't inside any. */
    val parent: String? get() = parts.dropLast(1).joinToString("/").ifEmpty { null }
    val durationMs: Long get() = songs.sumOf { it.durationMs }
}

data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val year: Int,
    val songs: List<Song>,
) {
    /** A song from this album, used to read the album's embedded artwork (another song's if it has none). */
    val artSong: Song get() = songs.first()
    val durationMs: Long get() = songs.sumOf { it.durationMs }
}

data class Artist(
    val id: Long,
    val name: String,
    val songs: List<Song>,
    val albums: List<Album>,
)

enum class SongSort(@StringRes val labelRes: Int) {
    Title(R.string.sort_title),
    Artist(R.string.sort_artist),
    Album(R.string.sort_album),
    RecentlyAdded(R.string.sort_recently_added),
    Duration(R.string.sort_duration),
}

/** The sort order saved under [name], or null if there is none. */
fun songSortNamed(name: String?): SongSort? = SongSort.entries.firstOrNull { it.name == name }

fun List<Song>.sortedFor(sort: SongSort): List<Song> = when (sort) {
    SongSort.Title -> sortedBy { it.title.lowercase() }
    SongSort.Artist -> sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
    SongSort.Album -> sortedWith(compareBy({ it.album.lowercase() }, { it.trackNumber }))
    SongSort.RecentlyAdded -> sortedByDescending { it.dateAdded }
    SongSort.Duration -> sortedByDescending { it.durationMs }
}

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

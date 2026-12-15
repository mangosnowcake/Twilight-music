package com.twilight.music.data

import android.net.Uri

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
    val name: String get() = path.trimEnd('/').substringAfterLast('/').ifEmpty { "Phone storage" }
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

enum class SongSort(val label: String) {
    Title("Title"),
    Artist("Artist"),
    Album("Album"),
    RecentlyAdded("Recently added"),
    Duration("Duration"),
}

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

package com.twilight.music.data

import android.content.ContentUris
import com.twilight.music.R
import android.content.Context
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class Library(
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val folders: List<SongFolder> = emptyList(),
    val loaded: Boolean = false,
) {
    val songsById: Map<Long, Song> by lazy { songs.associateBy { it.id } }
    val albumsById: Map<Long, Album> by lazy { albums.associateBy { it.id } }
    val artistsById: Map<Long, Artist> by lazy { artists.associateBy { it.id } }
    val foldersByPath: Map<String, SongFolder> by lazy { folders.associateBy { it.path } }
}

/** Reads the device's music from MediaStore and keeps it up to date. */
class MusicRepository(
    private val context: Context,
    private val scope: CoroutineScope,
    settings: SettingsRepository,
) {
    private val _library = MutableStateFlow(Library())
    /** The songs the user sees: everything found, minus switched-off folders. */
    val library: StateFlow<Library> = _library.asStateFlow()

    /** Every song MediaStore knows about, before the folder filter. Null until the first scan. */
    private val allSongs = MutableStateFlow<List<Song>?>(null)

    /** Every folder that contains music, with how many songs each has. */
    val folders: StateFlow<List<MusicFolder>> = allSongs
        .map { songs ->
            songs.orEmpty().groupingBy { it.folder }.eachCount()
                .map { (path, count) -> MusicFolder(path, count) }
                .sortedBy { it.path.lowercase() }
        }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    init {
        // Rebuild the library whenever a scan finishes or the folder choice changes.
        scope.launch {
            combine(
                allSongs.filterNotNull(),
                settings.settings.map { it.excludedFolders }.distinctUntilChanged(),
            ) { songs, excluded -> songs to excluded }
                .collectLatest { (songs, excluded) ->
                    _library.value = withContext(Dispatchers.Default) {
                        buildLibrary(songs.filter { it.folder !in excluded })
                    }
                }
        }
    }

    private var observerRegistered = false
    private var pendingRefresh: Job? = null

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            // MediaStore fires many changes in a burst while scanning; wait for it to settle.
            pendingRefresh?.cancel()
            pendingRefresh = scope.launch {
                delay(1500)
                refresh()
            }
        }
    }

    /** Call once storage permission is granted. */
    fun start() {
        if (!observerRegistered) {
            context.contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, observer,
            )
            observerRegistered = true
        }
        scope.launch { refresh() }
    }

    /** The language the "Unknown artist" (etc.) labels were made in. */
    @Volatile private var scannedLanguage: String? = null

    /** Rescans if the app's language changed since the last scan, so those labels follow it. */
    fun refreshIfLanguageChanged() {
        val now = AppLanguage.localized(context).resources.configuration.locales[0].toLanguageTag()
        if (scannedLanguage != null && now != scannedLanguage) scope.launch { refresh() }
    }

    suspend fun refresh() {
        EmbeddedArtFetcher.clearAlbumCache()
        allSongs.value = withContext(Dispatchers.IO) { querySongs() }
    }

    private fun querySongs(): List<Song> {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val folderColumn =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Audio.Media.RELATIVE_PATH
            else @Suppress("DEPRECATION") MediaStore.Audio.Media.DATA
        val projection = arrayOf(
            folderColumn,
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ARTIST_ID,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DATE_ADDED,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 10000"
        // Labels for songs with missing tags, in the app's language. Remembered so a language change can redo them.
        val res = AppLanguage.localized(context)
        scannedLanguage = res.resources.configuration.locales[0].toLanguageTag()
        val unknownTitle = res.getString(R.string.unknown_title)
        val unknownArtist = res.getString(R.string.unknown_artist)
        val unknownAlbum = res.getString(R.string.unknown_album)
        val result = ArrayList<Song>()
        runCatching {
            context.contentResolver.query(collection, projection, selection, null, null)?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val artistIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST_ID)
                val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val trackCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val yearCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
                val addedCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val folderCol = c.getColumnIndexOrThrow(folderColumn)
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    result += Song(
                        id = id,
                        title = c.getString(titleCol)?.takeIf { it.isNotBlank() } ?: unknownTitle,
                        artist = c.getString(artistCol).cleanTag() ?: unknownArtist,
                        artistId = c.getLong(artistIdCol),
                        album = c.getString(albumCol).cleanTag() ?: unknownAlbum,
                        albumId = c.getLong(albumIdCol),
                        durationMs = c.getLong(durationCol),
                        // TRACK is stored as disc * 1000 + track number
                        trackNumber = c.getInt(trackCol) % 1000,
                        year = c.getInt(yearCol),
                        dateAdded = c.getLong(addedCol),
                        uri = ContentUris.withAppendedId(collection, id),
                        folder = folderOf(c.getString(folderCol)),
                    )
                }
            }
        }
        return result
    }

    private fun buildLibrary(raw: List<Song>): Library {
        val songs = raw.sortedBy { it.title.lowercase() }
        val albums = songs.groupBy { it.albumId }.map { (id, list) ->
            val tracks = list.sortedWith(compareBy({ it.trackNumber }, { it.title.lowercase() }))
            Album(
                id = id,
                title = tracks.first().album,
                artist = tracks.groupingBy { it.artist }.eachCount().maxBy { it.value }.key,
                year = tracks.maxOf { it.year },
                songs = tracks,
            )
        }.sortedBy { it.title.lowercase() }
        val albumsByArtist = albums.groupBy { it.songs.first().artistId }
        val artists = songs.groupBy { it.artistId }.map { (id, list) ->
            Artist(
                id = id,
                name = list.first().artist,
                songs = list,
                albums = albumsByArtist[id].orEmpty().sortedByDescending { it.year },
            )
        }.sortedBy { it.name.lowercase() }
        // By name, and by place for folders that share one.
        val folders = songs.groupBy { it.folder }.map { (path, list) -> SongFolder(path, list) }
            .sortedWith(compareBy({ it.name.orEmpty().lowercase() }, { it.path.lowercase() }))
        return Library(songs, albums, artists, folders, loaded = true)
    }

    /**
     * Turns the stored location into a folder like "Music/Rock/".
     * Android 10+ gives that directly; older versions give the full file path.
     */
    private fun folderOf(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return raw
        val dir = raw.substringBeforeLast('/', "")
        val root = "/storage/emulated/0/"
        return (if (dir.startsWith(root)) dir.removePrefix(root) else dir.trimStart('/')) + "/"
    }

    private fun String?.cleanTag(): String? =
        this?.takeIf { it.isNotBlank() && it != "<unknown>" }
}

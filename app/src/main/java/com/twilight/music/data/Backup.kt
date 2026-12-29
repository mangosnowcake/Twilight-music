package com.twilight.music.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.twilight.music.AppContainer
import com.twilight.music.BackupService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.abs

/** What a backup file holds, shown before importing it. */
data class BackupInfo(
    val uri: Uri,
    val createdAt: Long,
    val playlists: Int,
    val covers: Int,
    val songs: Int,
    val songBytes: Long,
)

enum class BackupError { NotABackup, TooNew, NoSpace, Other }

sealed interface BackupState {
    data object Idle : BackupState
    data class Working(val importing: Boolean, val percent: Int) : BackupState
    /** A chosen file, waiting for your go-ahead. */
    data class Confirm(val info: BackupInfo) : BackupState
    data class Exported(val unreadable: Int) : BackupState
    data class Imported(val added: Int, val alreadyHere: Int, val missing: Int) : BackupState
    data class Failed(val importing: Boolean, val error: BackupError) : BackupState
}

/**
 * Exports the app's data to a single zip file, with or without the music, and brings it back.
 *
 * The zip holds `backup.json` (settings, playlists, likes, and a description of every song they mention),
 * `covers/` and `music/`. Android numbers songs differently on every phone, so songs are recognized by
 * their file or their tags instead.
 */
class Backup(private val context: Context, private val container: AppContainer) {
    private val _state = MutableStateFlow<BackupState>(BackupState.Idle)
    val state: StateFlow<BackupState> = _state.asStateFlow()
    private var job: Job? = null

    /** All songs are copied, and playlists, covers and settings are being put in place. */
    @Volatile private var applying = false

    /** The language in an imported backup; the screen applies it, since that restarts the screen. */
    class ImportedLanguage(val tag: String?)
    val importedLanguage = MutableStateFlow<ImportedLanguage?>(null)

    fun dismiss() {
        if (_state.value !is BackupState.Working) _state.value = BackupState.Idle
    }

    fun cancel() {
        job?.cancel()
    }

    /** How much the music in the library takes up. */
    suspend fun musicBytes(): Long = withContext(Dispatchers.IO) {
        val ids = container.music.library.value.songsById.keys
        queryAudio().filter { it.id in ids }.sumOf { it.size }
    }

    // ---- Export ----

    fun export(target: Uri, withMusic: Boolean) = run(importing = false, long = withMusic) {
        try {
            _state.value = BackupState.Exported(writeZip(target, withMusic))
        } catch (e: Throwable) {
            // Don't leave half a file behind that looks like a backup.
            withContext(NonCancellable) { runCatching { DocumentsContract.deleteDocument(context.contentResolver, target) } }
            throw e
        }
    }

    /** Returns how many songs couldn't be read. */
    private suspend fun writeZip(target: Uri, withMusic: Boolean): Int {
        val onPhone = queryAudio()
        val byId = onPhone.associateBy { it.id }
        val covers = container.covers.covers.value
        val playlists = container.playlists.playlists.value
        val likes = container.likes.liked.value
        val libraryIds = container.music.library.value.songsById.keys
        val music = if (withMusic) onPhone.filter { it.id in libraryIds } else emptyList()

        val mentioned = LinkedHashSet<Long>()
        val coverFiles = LinkedHashMap<String, File>()
        val coverList = JSONArray()
        for ((key, file) in covers) {
            val id = key.substringAfterLast('_').toLongOrNull() ?: continue
            val entry = "covers/$key.jpg"
            val json = JSONObject().put("file", entry)
            when (key.substringBeforeLast('_')) {
                "song" -> { if (id !in byId) continue; json.put("song", id); mentioned += id }
                "album" -> {
                    val songs = onPhone.filter { it.albumId == id }.map { it.id }
                    if (songs.isEmpty()) continue
                    json.put("albumOf", JSONArray(songs)); mentioned += songs
                }
                "playlist" -> { if (playlists.none { it.id == id }) continue; json.put("playlist", id) }
                else -> continue
            }
            coverFiles[entry] = file
            coverList.put(json)
        }
        playlists.forEach { mentioned += it.songIds }
        mentioned += likes

        val names = HashSet<String>()
        val musicEntries = music.associateWith { song ->
            var name = "music/${song.folder}${song.fileName}"
            var n = 2
            while (!names.add(name)) name = "music/${song.folder}${n++}-${song.fileName}"
            name
        }

        val json = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("createdAt", System.currentTimeMillis())
            .put("settings", container.currentSettings.value.toJson())
            .put("language", AppLanguage.current(context) ?: JSONObject.NULL)
            .put("likes", JSONArray(likes))
            .put(
                "playlists",
                JSONArray(playlists.map { JSONObject().put("id", it.id).put("name", it.name).put("createdAt", it.createdAt).put("sort", it.sort?.name).put("songs", JSONArray(it.songIds)) }),
            )
            .put("covers", coverList)
            .put("songs", JSONArray((mentioned.mapNotNull { byId[it] } + music).distinct().map { it.toJson() }))
            .put("music", JSONArray(musicEntries.map { (song, entry) -> JSONObject().put("file", entry).put("song", song.id) }))

        val progress = Progress(importing = false, total = music.sumOf { it.size } + coverFiles.values.sumOf { it.length() })
        var unreadable = 0
        openForWriting(target).use { out ->
            ZipOutputStream(out.buffered(BUFFER)).use { zip ->
                zip.setLevel(Deflater.DEFAULT_COMPRESSION)
                zip.putNextEntry(ZipEntry(MANIFEST))
                zip.write(json.toString().toByteArray())
                zip.closeEntry()
                // Pictures and nearly all music are compressed already; doing it again only costs time.
                zip.setLevel(Deflater.NO_COMPRESSION)
                for ((entry, file) in coverFiles) {
                    zip.putNextEntry(ZipEntry(entry))
                    file.inputStream().use { progress.copy(it, zip) }
                    zip.closeEntry()
                }
                for ((song, entry) in musicEntries) {
                    val input = runCatching { context.contentResolver.openInputStream(song.uri) }.getOrNull()
                    if (input == null) { unreadable++; continue }
                    input.use {
                        zip.setLevel(if (song.fileName.substringAfterLast('.').lowercase() in UNCOMPRESSED) Deflater.BEST_SPEED else Deflater.NO_COMPRESSION)
                        zip.putNextEntry(ZipEntry(entry))
                        progress.copy(it, zip)
                        zip.closeEntry()
                    }
                }
            }
        }
        return unreadable
    }

    private fun openForWriting(target: Uri): OutputStream {
        val resolver = context.contentResolver
        // "wt" empties an existing file first; not every storage app knows it.
        return runCatching { resolver.openOutputStream(target, "wt") }.getOrNull() ?: resolver.openOutputStream(target) ?: throw IOException("Can't write $target")
    }

    // ---- Import ----

    /** Looks inside a chosen file, then asks whether to go ahead. */
    fun open(source: Uri) = run(importing = true, long = false) {
        val json = readManifest(source)
        val songs = json.getJSONArray("songs").objects().associate { it.getLong("id") to it.optLong("size") }
        val music = json.getJSONArray("music").objects()
        _state.value = BackupState.Confirm(
            BackupInfo(
                uri = source,
                createdAt = json.getLong("createdAt"),
                playlists = json.getJSONArray("playlists").length(),
                covers = json.getJSONArray("covers").length(),
                songs = music.size,
                songBytes = music.sumOf { songs[it.getLong("song")] ?: 0L },
            ),
        )
    }

    fun import(info: BackupInfo) = run(importing = true, long = info.songs > 0) {
        val temp = File(context.cacheDir, "import")
        val added = ArrayList<Uri>()
        applying = false
        try {
            temp.deleteRecursively()
            temp.mkdirs()
            readZip(info, temp, added)
        } catch (e: Throwable) {
            // Stopped halfway: take back the songs that were copied, so trying again starts clean.
            if (!applying) withContext(NonCancellable) { added.forEach { runCatching { context.contentResolver.delete(it, null, null) } } }
            throw e
        } finally {
            temp.deleteRecursively()
        }
    }

    private suspend fun readZip(info: BackupInfo, temp: File, added: MutableList<Uri>) {
        val json = readManifest(info.uri)
        val settings = settingsFrom(json.getJSONObject("settings"))
        val songs = json.getJSONArray("songs").objects().map(::audioFrom).associateBy { it.id }
        val musicFiles = json.getJSONArray("music").objects().mapNotNull { m -> songs[m.getLong("song")]?.let { m.getString("file") to it } }.toMap()
        val covers = json.getJSONArray("covers").objects()
        val coverNames = covers.mapIndexed { i, c -> c.getString("file") to File(temp, "$i.jpg") }.toMap()

        val before = queryAudio()
        // The very same file (name and size) isn't copied a second time.
        val sameFile = before.associateBy { it.fileName.lowercase() to it.size }
        val newIds = HashMap<Long, Long>()
        val toCopy = musicFiles.values.filter { (it.fileName.lowercase() to it.size) !in sameFile }.sumOf { it.size }
        if (toCopy + SPARE_BYTES > StatFs(Environment.getExternalStorageDirectory().path).availableBytes) throw NoSpaceException()

        var alreadyHere = 0
        val progress = Progress(importing = true, total = musicFiles.values.sumOf { it.size })
        forEachEntry(info.uri) { name, input ->
            val cover = coverNames[name]
            val song = musicFiles[name]
            if (cover != null) {
                cover.outputStream().use { input.copyAtMost(it, MAX_COVER_BYTES) }
            } else if (song != null && song.id !in newIds) {
                val existing = sameFile[song.fileName.lowercase() to song.size]
                if (existing != null) {
                    newIds[song.id] = existing.id
                    alreadyHere++
                    progress.add(song.size)
                } else {
                    val uri = addSong(song, input, progress, added)
                    newIds[song.id] = ContentUris.parseId(uri)
                }
            }
            true
        }

        // From here on everything is quick and shouldn't stop halfway.
        applying = true
        withContext(NonCancellable) {
            val onPhone = queryAudio()
            val match = Matcher(onPhone)
            val found = HashMap<Long, AudioFile?>()
            val byId = onPhone.associateBy { it.id }
            fun find(oldId: Long): AudioFile? = found.getOrPut(oldId) {
                newIds[oldId]?.let { byId[it] } ?: songs[oldId]?.let(match::find)
            }

            val likes = json.getJSONArray("likes").longs()
            container.likes.addAll(likes.mapNotNull { find(it)?.id })

            val playlists = json.getJSONArray("playlists").objects()
            val restored = container.playlists.restore(
                playlists.map { p -> Playlist(0, p.getString("name"), p.getJSONArray("songs").longs().mapNotNull { find(it)?.id }.distinct(), p.optLong("createdAt"), songSortNamed(p.optString("sort"))) },
            )
            val playlistIds = playlists.mapIndexed { i, p -> p.getLong("id") to restored[i] }.toMap()

            for (c in covers) {
                val file = coverNames[c.getString("file")]?.takeIf { it.isPicture() } ?: continue
                val target = when {
                    c.has("song") -> find(c.getLong("song"))?.let { CoverTarget.ForSong(it.id) }
                    c.has("albumOf") -> c.getJSONArray("albumOf").longs().firstNotNullOfOrNull { find(it) }?.let { CoverTarget.ForAlbum(it.albumId) }
                    c.has("playlist") -> playlistIds[c.getLong("playlist")]?.let { CoverTarget.ForPlaylist(it) }
                    else -> null
                } ?: continue
                container.covers.import(target, file)
            }

            container.settings.replaceAll(settings)
            container.music.refresh()
            if (json.has("language")) importedLanguage.value = ImportedLanguage(if (json.isNull("language")) null else json.getString("language"))
            val wanted = (likes + playlists.flatMap { it.getJSONArray("songs").longs() }).distinct()
            _state.value = BackupState.Imported(added = added.size, alreadyHere = alreadyHere, missing = wanted.count { it in songs && find(it) == null })
        }
    }

    /** Copies one song into the phone's Music folder, keeping its subfolders. */
    private suspend fun addSong(song: AudioFile, input: InputStream, progress: Progress, added: MutableList<Uri>): Uri {
        val resolver = context.contentResolver
        val parts = song.folder.split('/').map { it.trimStart('.') }.filter { it.isNotBlank() }
        // Names starting with a dot would be hidden from the library.
        // Android only lets apps put music in the Music folder; songs from elsewhere get a subfolder there.
        val folder = (if (parts.firstOrNull() == Environment.DIRECTORY_MUSIC) parts else listOf(Environment.DIRECTORY_MUSIC) + parts).joinToString("/")
        fun values(withType: Boolean) = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, song.fileName.replace('/', '_').trimStart('.'))
            put(MediaStore.Audio.Media.RELATIVE_PATH, folder)
            put(MediaStore.Audio.Media.IS_PENDING, 1)
            if (withType) put(MediaStore.Audio.Media.MIME_TYPE, song.type)
        }
        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = runCatching { resolver.insert(collection, values(withType = song.type.startsWith("audio/"))) }.getOrNull()
            ?: resolver.insert(collection, values(withType = false))
            ?: throw IOException("Can't add ${song.fileName}")
        added += uri
        (resolver.openOutputStream(uri) ?: throw IOException("Can't write ${song.fileName}")).use { progress.copy(input, it) }
        // Publishing it also makes Android read its tags.
        resolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
        return uri
    }

    private suspend fun readManifest(source: Uri): JSONObject {
        var json: JSONObject? = null
        try {
            forEachEntry(source) { name, input ->
                if (name != MANIFEST) return@forEachEntry true
                val bytes = java.io.ByteArrayOutputStream()
                input.copyAtMost(bytes, MAX_MANIFEST_BYTES)
                json = JSONObject(bytes.toString("UTF-8"))
                false
            }
        } catch (e: org.json.JSONException) {
            throw NotABackupException()
        } catch (e: java.util.zip.ZipException) {
            throw NotABackupException()
        }
        val found = json?.takeIf { it.optString("format") == FORMAT } ?: throw NotABackupException()
        if (found.optInt("version") > VERSION) throw TooNewException()
        return found
    }

    /** Goes through the zip from start to end until [action] returns false. */
    private suspend inline fun forEachEntry(source: Uri, action: (name: String, input: InputStream) -> Boolean) {
        val stream = context.contentResolver.openInputStream(source) ?: throw IOException("Can't read $source")
        ZipInputStream(stream.buffered(BUFFER)).use { zip ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val entry = zip.nextEntry ?: break
                if (!action(entry.name, zip)) break
            }
        }
    }

    // ---- Shared ----

    private class NotABackupException : IOException()
    private class TooNewException : IOException()
    private class NoSpaceException : IOException()

    private fun run(importing: Boolean, long: Boolean, work: suspend () -> Unit) {
        if (job?.isActive == true) return
        _state.value = BackupState.Working(importing, 0)
        // Keeps Android from pausing the copy when you leave the app.
        if (long) runCatching { context.startForegroundService(Intent(context, BackupService::class.java)) }
        job = container.appScope.launch(Dispatchers.IO) {
            try {
                work()
            } catch (e: CancellationException) {
                if (_state.value is BackupState.Working) _state.value = BackupState.Idle
                throw e
            } catch (e: Exception) {
                val full = generateSequence<Throwable>(e) { it.cause }.any { it.message.orEmpty().contains("ENOSPC") }
                _state.value = BackupState.Failed(
                    importing,
                    when {
                        e is NotABackupException || e is org.json.JSONException -> BackupError.NotABackup
                        e is TooNewException -> BackupError.TooNew
                        e is NoSpaceException || full -> BackupError.NoSpace
                        else -> BackupError.Other
                    },
                )
            }
        }
    }

    private inner class Progress(private val importing: Boolean, private val total: Long) {
        private var done = 0L

        fun add(bytes: Long) {
            done += bytes
            val percent = if (total <= 0) 0 else (done * 100 / total).toInt().coerceIn(0, 100)
            if ((_state.value as? BackupState.Working)?.percent != percent) _state.value = BackupState.Working(importing, percent)
        }

        suspend fun copy(from: InputStream, to: OutputStream) {
            val buffer = ByteArray(BUFFER)
            while (true) {
                currentCoroutineContext().ensureActive()
                val n = from.read(buffer)
                if (n < 0) break
                to.write(buffer, 0, n)
                add(n.toLong())
            }
        }
    }

    /** A music file on the phone, or one described in a backup. */
    private data class AudioFile(
        val id: Long,
        val fileName: String,
        val folder: String,
        val size: Long,
        val type: String,
        val title: String,
        val artist: String,
        val album: String,
        val albumId: Long,
        val durationMs: Long,
    ) {
        val uri: Uri get() = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)

        fun toJson(): JSONObject = JSONObject().put("id", id).put("name", fileName).put("folder", folder).put("size", size).put("type", type)
            .put("title", title).put("artist", artist).put("album", album).put("duration", durationMs)
    }

    private fun audioFrom(o: JSONObject) = AudioFile(
        id = o.getLong("id"), fileName = o.getString("name"), folder = o.optString("folder"), size = o.optLong("size"), type = o.optString("type"),
        title = o.optString("title"), artist = o.optString("artist"), album = o.optString("album"), albumId = 0, durationMs = o.optLong("duration"),
    )

    private fun queryAudio(): List<AudioFile> {
        val columns = arrayOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.RELATIVE_PATH, MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID, MediaStore.Audio.Media.DURATION,
        )
        return context.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, columns, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, null)?.use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        AudioFile(
                            id = c.getLong(0), fileName = c.getString(1) ?: continue, folder = c.getString(2).orEmpty(), size = c.getLong(3), type = c.getString(4).orEmpty(),
                            title = c.getString(5).orEmpty(), artist = c.getString(6).orEmpty(), album = c.getString(7).orEmpty(), albumId = c.getLong(8), durationMs = c.getLong(9),
                        ),
                    )
                }
            }
        }.orEmpty()
    }

    /** Finds a song from a backup among the ones on this phone, from the surest sign to the vaguest. */
    private class Matcher(songs: List<AudioFile>) {
        private val byName = songs.groupBy { it.fileName.lowercase() }
        private val byTags = songs.groupBy { it.title.lowercase() to it.artist.lowercase() }

        fun find(song: AudioFile): AudioFile? {
            val sameName = byName[song.fileName.lowercase()].orEmpty()
            sameName.firstOrNull { it.size == song.size }?.let { return it }
            // Re-tagged since, or a copy in another quality: about the same length.
            fun AudioFile.sameLength() = abs(durationMs - song.durationMs) <= 2000
            sameName.firstOrNull { it.folder == song.folder && it.sameLength() }?.let { return it }
            val sameTags = byTags[song.title.lowercase() to song.artist.lowercase()].orEmpty().filter { it.sameLength() }
            return sameTags.firstOrNull { it.album.equals(song.album, ignoreCase = true) } ?: sameTags.firstOrNull() ?: sameName.firstOrNull { it.sameLength() }
        }
    }

    private fun AppSettings.toJson(): JSONObject = JSONObject()
        .put("themeMode", themeMode.name).put("dynamicColor", dynamicColor).put("customSleepMinutes", customSleepMinutes)
        .put("sleepFadeOut", sleepFadeOut).put("songSort", songSort.name).put("folderSort", folderSort.name).put("excludedFolders", JSONArray(excludedFolders))
        .put("palette", palette).put("recentColors", JSONArray(recentColors)).put("showAlbumsTab", showAlbumsTab).put("showArtistsTab", showArtistsTab)
        .put("showFoldersTab", showFoldersTab)

    private fun settingsFrom(o: JSONObject): AppSettings {
        val d = AppSettings()
        return AppSettings(
            themeMode = ThemeMode.entries.firstOrNull { it.name == o.optString("themeMode") } ?: d.themeMode,
            dynamicColor = o.optBoolean("dynamicColor", d.dynamicColor),
            customSleepMinutes = o.optInt("customSleepMinutes", d.customSleepMinutes),
            sleepFadeOut = o.optBoolean("sleepFadeOut", d.sleepFadeOut),
            songSort = songSortNamed(o.optString("songSort")) ?: d.songSort,
            folderSort = songSortNamed(o.optString("folderSort")) ?: d.folderSort,
            excludedFolders = o.optJSONArray("excludedFolders")?.strings().orEmpty().toSet(),
            palette = o.optString("palette", d.palette),
            recentColors = o.optJSONArray("recentColors")?.strings().orEmpty(),
            showAlbumsTab = o.optBoolean("showAlbumsTab", d.showAlbumsTab),
            showArtistsTab = o.optBoolean("showArtistsTab", d.showArtistsTab),
            showFoldersTab = o.optBoolean("showFoldersTab", d.showFoldersTab),
        )
    }

    private fun File.isPicture(): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        return bounds.outWidth > 0
    }

    private fun InputStream.copyAtMost(to: OutputStream, limit: Long) {
        val buffer = ByteArray(BUFFER)
        var total = 0L
        while (true) {
            val n = read(buffer)
            if (n < 0) return
            total += n
            if (total > limit) throw NotABackupException()
            to.write(buffer, 0, n)
        }
    }

    private fun JSONArray.objects() = List(length()) { getJSONObject(it) }
    private fun JSONArray.longs() = List(length()) { getLong(it) }
    private fun JSONArray.strings() = List(length()) { getString(it) }

    companion object {
        private const val FORMAT = "twilight-backup"
        private const val VERSION = 1
        private const val MANIFEST = "backup.json"
        private const val BUFFER = 64 * 1024
        private const val MAX_MANIFEST_BYTES = 64L * 1024 * 1024
        private const val MAX_COVER_BYTES = 32L * 1024 * 1024
        /** Room to leave free on the phone. */
        private const val SPARE_BYTES = 100L * 1024 * 1024
        private val UNCOMPRESSED = setOf("wav", "aif", "aiff")
    }
}

/** Adds the [saved] songs to the [current] ones. If the backup has them all, its order is used. */
internal fun mergeSongs(current: List<Long>, saved: List<Long>): List<Long> =
    if (saved.containsAll(current)) saved.distinct() else (current + saved).distinct()

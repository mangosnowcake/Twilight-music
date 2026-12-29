package com.twilight.music.data

import android.content.Context
import com.twilight.music.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Playlist(
    val id: Long,
    val name: String,
    val songIds: List<Long>,
    val createdAt: Long,
    /** How its page sorts the songs. Null: in your own order, which is what [songIds] always keeps. */
    val sort: SongSort? = null,
)

/** The playlist's songs that still exist on the device, in playlist order. */
fun Playlist.songsIn(library: Library): List<Song> = songIds.mapNotNull { library.songsById[it] }

/**
 * Keeps the user's playlists in a small JSON file in app storage.
 * Every change is saved straight away.
 */
class PlaylistRepository(context: Context, scope: CoroutineScope) {
    private val appContext = context.applicationContext
    private val file = File(context.filesDir, "playlists.json")
    private val mutex = Mutex()

    private val _playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    init {
        scope.launch { _playlists.value = withContext(Dispatchers.IO) { load() } }
    }

    /** Creates a playlist and returns its id. */
    suspend fun create(name: String, songIds: List<Long> = emptyList()): Long {
        var newId = 0L
        update { list ->
            newId = (list.maxOfOrNull { it.id } ?: 0L) + 1
            list + Playlist(newId, name.trim().ifEmpty { AppLanguage.localized(appContext).getString(R.string.default_playlist_name) }, songIds.distinct(), System.currentTimeMillis())
        }
        return newId
    }

    /**
     * Adds playlists from a backup and returns their ids here, in the same order. One that's already here
     * (known by the moment it was created) only gets the songs it doesn't have yet; without songs of its own,
     * it goes back to the backup's order.
     */
    suspend fun restore(backup: List<Playlist>): List<Long> {
        val ids = ArrayList<Long>()
        update { list ->
            val result = list.toMutableList()
            for (saved in backup) {
                val index = result.indexOfFirst { it.createdAt == saved.createdAt && saved.createdAt != 0L }
                if (index >= 0) {
                    result[index] = result[index].let { it.copy(songIds = mergeSongs(it.songIds, saved.songIds)) }
                    ids += result[index].id
                } else {
                    val id = (result.maxOfOrNull { it.id } ?: 0L) + 1
                    result += saved.copy(id = id)
                    ids += id
                }
            }
            result
        }
        return ids
    }

    suspend fun rename(id: Long, name: String) = edit(id) { it.copy(name = name.trim().ifEmpty { it.name }) }

    suspend fun setSort(id: Long, sort: SongSort?) = edit(id) { it.copy(sort = sort) }

    suspend fun delete(id: Long) = update { list -> list.filterNot { it.id == id } }

    /** Adds songs that aren't in the playlist yet. Returns how many were added. */
    suspend fun addSongs(id: Long, songIds: List<Long>): Int {
        var added = 0
        edit(id) { playlist ->
            val fresh = songIds.distinct().filterNot { it in playlist.songIds }
            added = fresh.size
            playlist.copy(songIds = playlist.songIds + fresh)
        }
        return added
    }

    suspend fun removeSong(id: Long, songId: Long) = edit(id) { it.copy(songIds = it.songIds - songId) }

    suspend fun moveSong(id: Long, from: Int, to: Int) = edit(id) { playlist ->
        if (from !in playlist.songIds.indices || to !in playlist.songIds.indices) return@edit playlist
        val ids = playlist.songIds.toMutableList()
        ids.add(to, ids.removeAt(from))
        playlist.copy(songIds = ids)
    }

    /**
     * Saves a new song order of your own, and shows the playlist in it. [orderedIds] usually holds only songs still on the device;
     * any others already in the playlist keep their place at the end, so nothing is lost.
     */
    suspend fun setOrder(id: Long, orderedIds: List<Long>) = edit(id) { playlist ->
        val ordered = orderedIds.distinct().filter { it in playlist.songIds }
        playlist.copy(songIds = ordered + playlist.songIds.filterNot { it in ordered }, sort = null)
    }

    private suspend fun edit(id: Long, transform: (Playlist) -> Playlist) =
        update { list -> list.map { if (it.id == id) transform(it) else it } }

    private suspend fun update(transform: (List<Playlist>) -> List<Playlist>) = mutex.withLock {
        val updated = transform(_playlists.value)
        _playlists.value = updated
        withContext(Dispatchers.IO) { save(updated) }
    }

    private fun load(): List<Playlist> = runCatching {
        if (!file.exists()) return emptyList()
        val array = JSONObject(file.readText()).getJSONArray("playlists")
        List(array.length()) { i ->
            val o = array.getJSONObject(i)
            val songs = o.getJSONArray("songs")
            Playlist(
                id = o.getLong("id"),
                name = o.getString("name"),
                songIds = List(songs.length()) { songs.getLong(it) },
                createdAt = o.optLong("createdAt"),
                sort = songSortNamed(o.optString("sort")),
            )
        }
    }.getOrDefault(emptyList())

    private fun save(list: List<Playlist>) {
        val json = JSONObject().put(
            "playlists",
            JSONArray(
                list.map { p ->
                    JSONObject()
                        .put("id", p.id)
                        .put("name", p.name)
                        .put("songs", JSONArray(p.songIds))
                        .put("createdAt", p.createdAt)
                        .put("sort", p.sort?.name)
                },
            ),
        )
        // Write to a temp file first so a crash mid-save can't corrupt the playlists.
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(json.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(json.toString())
            tmp.delete()
        }
    }
}

package com.twilight.music.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val Context.likesStore by preferencesDataStore(name = "likes")

/** The songs you've liked (the heart in Now Playing), newest first. Kept on the phone. */
class LikesRepository(context: Context, private val scope: CoroutineScope) {
    private val store = context.applicationContext.likesStore
    private val key = stringPreferencesKey("liked_song_ids")

    /** Song ids, most recently liked first. Loaded at start-up so the heart never flickers. */
    val liked: StateFlow<List<Long>> = store.data
        .map { p -> p[key].orEmpty().split(',').mapNotNull { it.toLongOrNull() } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    fun isLiked(songId: Long): Boolean = songId in liked.value

    /** Likes the songs of a backup too. */
    suspend fun addAll(songIds: List<Long>) {
        store.edit { p ->
            val current = p[key].orEmpty().split(',').mapNotNull { it.toLongOrNull() }
            p[key] = mergeSongs(current, songIds).joinToString(",")
        }
    }

    fun toggle(songId: Long) {
        scope.launch {
            store.edit { p ->
                val current = p[key].orEmpty().split(',').mapNotNull { it.toLongOrNull() }
                val updated = if (songId in current) current - songId else listOf(songId) + current
                p[key] = updated.joinToString(",")
            }
        }
    }
}

package com.twilight.music.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode(val label: String) { System("Follow system"), Light("Light"), Dark("Dark") }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = true,
    val customSleepMinutes: Int = 20,
    val sleepFadeOut: Boolean = true,
    val songSort: SongSort = SongSort.Title,
    /** Folders the user switched off; their songs are left out of the library. */
    val excludedFolders: Set<String> = emptySet(),
    /** Name of the chosen [com.twilight.music.ui.theme.TwilightPalette]. */
    val palette: String = "Twilight",
    /** Whether the Albums and Artists tabs show in the bottom bar. */
    val showAlbumsTab: Boolean = true,
    val showArtistsTab: Boolean = true,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.dataStore

    private object Keys {
        val theme = stringPreferencesKey("theme_mode")
        val dynamic = booleanPreferencesKey("dynamic_color")
        val customSleep = intPreferencesKey("custom_sleep_minutes")
        val fadeOut = booleanPreferencesKey("sleep_fade_out")
        val songSort = stringPreferencesKey("song_sort")
        val excludedFolders = stringSetPreferencesKey("excluded_folders")
        val palette = stringPreferencesKey("palette")
        val albumsTab = booleanPreferencesKey("show_albums_tab")
        val artistsTab = booleanPreferencesKey("show_artists_tab")
    }

    val settings: Flow<AppSettings> = store.data.map { p ->
        AppSettings(
            themeMode = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.System,
            dynamicColor = p[Keys.dynamic] ?: true,
            customSleepMinutes = p[Keys.customSleep] ?: 20,
            sleepFadeOut = p[Keys.fadeOut] ?: true,
            songSort = p[Keys.songSort]?.let { runCatching { SongSort.valueOf(it) }.getOrNull() } ?: SongSort.Title,
            excludedFolders = p[Keys.excludedFolders].orEmpty(),
            palette = p[Keys.palette] ?: "Twilight",
            showAlbumsTab = p[Keys.albumsTab] ?: true,
            showArtistsTab = p[Keys.artistsTab] ?: true,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = store.edit { it[Keys.theme] = mode.name }
    suspend fun setDynamicColor(enabled: Boolean) = store.edit { it[Keys.dynamic] = enabled }
    suspend fun setCustomSleepMinutes(minutes: Int) = store.edit { it[Keys.customSleep] = minutes.coerceIn(1, 600) }
    suspend fun setSleepFadeOut(enabled: Boolean) = store.edit { it[Keys.fadeOut] = enabled }
    suspend fun setSongSort(sort: SongSort) = store.edit { it[Keys.songSort] = sort.name }

    suspend fun setFolderIncluded(path: String, included: Boolean) = store.edit {
        val current = it[Keys.excludedFolders].orEmpty()
        it[Keys.excludedFolders] = if (included) current - path else current + path
    }

    /** Choosing a palette also turns off wallpaper colors, so the choice is actually visible. */
    suspend fun setPalette(name: String) = store.edit {
        it[Keys.palette] = name
        it[Keys.dynamic] = false
    }

    suspend fun setShowAlbumsTab(show: Boolean) = store.edit { it[Keys.albumsTab] = show }
    suspend fun setShowArtistsTab(show: Boolean) = store.edit { it[Keys.artistsTab] = show }

    suspend fun setExcludedFolders(paths: Set<String>) = store.edit { it[Keys.excludedFolders] = paths }
}

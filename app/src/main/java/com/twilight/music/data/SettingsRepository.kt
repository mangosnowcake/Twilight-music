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

enum class ThemeMode { System, Light, Dark }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = false,
    val customSleepMinutes: Int = 20,
    val sleepFadeOut: Boolean = true,
    val songSort: SongSort = SongSort.Title,
    /** How songs are sorted on a folder's page: one choice for all folders. */
    val folderSort: SongSort = SongSort.Title,
    /** Folders the user switched off; their songs are left out of the library. */
    val excludedFolders: Set<String> = emptySet(),
    /** Name of the chosen [com.twilight.music.ui.theme.TwilightPalette], or a single color's code ("#7A52A6"). */
    val palette: String = "Dusk",
    /** Codes of the single colors picked lately, newest first. */
    val recentColors: List<String> = emptyList(),
    /** Whether the Albums, Artists and Folders tabs show in the bottom bar: at most [MAX_OPTIONAL_TABS] of them. */
    val showAlbumsTab: Boolean = true,
    val showArtistsTab: Boolean = true,
    val showFoldersTab: Boolean = false,
) {
    /** No room in the bottom bar for another tab until one is turned off. */
    val tabsFull: Boolean get() = listOf(showAlbumsTab, showArtistsTab, showFoldersTab).count { it } >= MAX_OPTIONAL_TABS

    /** The same settings with no more tabs than fit: Folders is the one that gives way. */
    fun withTabsThatFit() = if (showAlbumsTab && showArtistsTab) copy(showFoldersTab = false) else this
}

/** The bottom bar holds five tabs, and Songs, Playlists and Settings are always there. */
const val MAX_OPTIONAL_TABS = 2

private val Context.dataStore by preferencesDataStore(name = "settings")

/** With the seven palettes and the "+", this fills three rows of circles. */
private const val MAX_RECENT_COLORS = 7

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.dataStore

    private object Keys {
        val theme = stringPreferencesKey("theme_mode")
        val dynamic = booleanPreferencesKey("dynamic_color")
        val customSleep = intPreferencesKey("custom_sleep_minutes")
        val fadeOut = booleanPreferencesKey("sleep_fade_out")
        val songSort = stringPreferencesKey("song_sort")
        val folderSort = stringPreferencesKey("folder_sort")
        val excludedFolders = stringSetPreferencesKey("excluded_folders")
        val palette = stringPreferencesKey("palette")
        val recentColors = stringPreferencesKey("recent_colors")
        val albumsTab = booleanPreferencesKey("show_albums_tab")
        val artistsTab = booleanPreferencesKey("show_artists_tab")
        val foldersTab = booleanPreferencesKey("show_folders_tab")
    }

    val settings: Flow<AppSettings> = store.data.map { p ->
        AppSettings(
            themeMode = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.System,
            dynamicColor = p[Keys.dynamic] ?: false,
            customSleepMinutes = p[Keys.customSleep] ?: 20,
            sleepFadeOut = p[Keys.fadeOut] ?: true,
            songSort = p[Keys.songSort]?.let { runCatching { SongSort.valueOf(it) }.getOrNull() } ?: SongSort.Title,
            folderSort = p[Keys.folderSort]?.let { runCatching { SongSort.valueOf(it) }.getOrNull() } ?: SongSort.Title,
            excludedFolders = p[Keys.excludedFolders].orEmpty(),
            palette = p[Keys.palette] ?: "Dusk",
            recentColors = p[Keys.recentColors].orEmpty().split(',').filter { it.isNotEmpty() },
            showAlbumsTab = p[Keys.albumsTab] ?: true,
            showArtistsTab = p[Keys.artistsTab] ?: true,
            showFoldersTab = p[Keys.foldersTab] ?: false,
        ).withTabsThatFit()
    }

    /** Puts all settings in place at once, e.g. from a backup. */
    suspend fun replaceAll(s: AppSettings) = store.edit {
        it[Keys.theme] = s.themeMode.name
        it[Keys.dynamic] = s.dynamicColor
        it[Keys.customSleep] = s.customSleepMinutes.coerceIn(1, 600)
        it[Keys.fadeOut] = s.sleepFadeOut
        it[Keys.songSort] = s.songSort.name
        it[Keys.folderSort] = s.folderSort.name
        it[Keys.excludedFolders] = s.excludedFolders
        it[Keys.palette] = s.palette
        it[Keys.recentColors] = s.recentColors.take(MAX_RECENT_COLORS).joinToString(",")
        it[Keys.albumsTab] = s.showAlbumsTab
        it[Keys.artistsTab] = s.showArtistsTab
        it[Keys.foldersTab] = s.withTabsThatFit().showFoldersTab
    }

    suspend fun setThemeMode(mode: ThemeMode) = store.edit { it[Keys.theme] = mode.name }
    suspend fun setDynamicColor(enabled: Boolean) = store.edit { it[Keys.dynamic] = enabled }
    suspend fun setCustomSleepMinutes(minutes: Int) = store.edit { it[Keys.customSleep] = minutes.coerceIn(1, 600) }
    suspend fun setSleepFadeOut(enabled: Boolean) = store.edit { it[Keys.fadeOut] = enabled }
    suspend fun setSongSort(sort: SongSort) = store.edit { it[Keys.songSort] = sort.name }
    suspend fun setFolderSort(sort: SongSort) = store.edit { it[Keys.folderSort] = sort.name }

    suspend fun setFolderIncluded(path: String, included: Boolean) = store.edit {
        val current = it[Keys.excludedFolders].orEmpty()
        it[Keys.excludedFolders] = if (included) current - path else current + path
    }

    /** Choosing a palette also turns off wallpaper colors, so the choice is actually visible. */
    suspend fun setPalette(name: String) = store.edit {
        it[Keys.palette] = name
        it[Keys.dynamic] = false
    }

    /** Uses a single color for the whole app, and keeps it among the recent ones. */
    suspend fun setCustomColor(code: String) = store.edit {
        it[Keys.palette] = code
        it[Keys.dynamic] = false
        val recent = it[Keys.recentColors].orEmpty().split(',').filter { c -> c.isNotEmpty() }
        // Picking one that's already there leaves the row as it is, so circles don't jump around.
        if (code !in recent) it[Keys.recentColors] = (listOf(code) + recent).take(MAX_RECENT_COLORS).joinToString(",")
    }

    suspend fun setShowAlbumsTab(show: Boolean) = store.edit { it[Keys.albumsTab] = show }
    suspend fun setShowArtistsTab(show: Boolean) = store.edit { it[Keys.artistsTab] = show }
    suspend fun setShowFoldersTab(show: Boolean) = store.edit { it[Keys.foldersTab] = show }

    suspend fun setExcludedFolders(paths: Set<String>) = store.edit { it[Keys.excludedFolders] = paths }
}

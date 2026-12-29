package com.twilight.music.ui

import android.net.Uri
import androidx.compose.foundation.layout.add
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import com.twilight.music.ui.library.tabBackground
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.draw.drawWithContent
import com.twilight.music.ui.components.LocalPageCovered
import androidx.compose.ui.res.stringResource
import com.twilight.music.R
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.twilight.music.ui.components.fadingTopGlass
import com.twilight.music.ui.components.glass
import com.twilight.music.ui.components.GlassMenuHost
import com.twilight.music.ui.components.BackdropBlurState
import com.twilight.music.ui.components.LocalBackdropBlur
import com.twilight.music.ui.components.backdropBlur
import com.twilight.music.ui.components.GlassMenuLayer
import com.twilight.music.ui.components.LocalGlassMenuHost
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import com.twilight.music.data.Song
import com.twilight.music.ui.components.MiniPlayerSlotHeight
import com.twilight.music.ui.player.ExpandablePlayer
import com.twilight.music.ui.player.rememberPlayerSheetState
import androidx.compose.foundation.layout.Spacer
import com.twilight.music.ui.library.LocalBottomBarPadding
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.twilight.music.ui.playlist.AddToPlaylistSheet
import com.twilight.music.ui.playlist.PlaylistDetailScreen
import com.twilight.music.ui.playlist.PlaylistsScreen
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.twilight.music.container
import com.twilight.music.data.artworkFor
import com.twilight.music.ui.components.LocalCovers
import com.twilight.music.ui.components.LocalOpenPlayer
import com.twilight.music.ui.components.SongActions
import com.twilight.music.ui.cover.CoverEditorScreen
import com.twilight.music.ui.library.AlbumDetailScreen
import com.twilight.music.ui.library.AlbumsScreen
import com.twilight.music.ui.library.ArtistDetailScreen
import com.twilight.music.ui.library.ArtistsScreen
import com.twilight.music.ui.library.FolderDetailScreen
import com.twilight.music.ui.library.FoldersScreen
import com.twilight.music.ui.library.SearchScreen
import com.twilight.music.ui.library.SongsScreen
import com.twilight.music.ui.library.TabPage
import com.twilight.music.ui.settings.SettingsScreen

private enum class Tab(val route: String, @StringRes val labelRes: Int, val icon: ImageVector) {
    Songs("songs", R.string.tab_songs, Icons.Rounded.MusicNote),
    Albums("albums", R.string.tab_albums, Icons.Rounded.Album),
    Artists("artists", R.string.tab_artists, Icons.Rounded.Person),
    Folders("folders", R.string.tab_folders, Icons.Rounded.Folder),
    Playlists("playlists", R.string.tab_playlists, Icons.AutoMirrored.Rounded.PlaylistPlay),
    Settings("settings", R.string.tab_settings, Icons.Rounded.Settings),
}

/**
 * Switching tabs: the pages swap at once and the new one's pieces pop in (see PageEntrance). Fading the
 * pages as well would show them ghosting through each other halfway.
 * Coming back from a detail page keeps the plain fade.
 */
private val TabEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    if (betweenTabs()) EnterTransition.None else fadeIn()
}
private val TabExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    if (betweenTabs()) ExitTransition.None else fadeOut()
}

private fun isTab(route: String?) = Tab.entries.any { it.route == route }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.betweenTabs() =
    isTab(initialState.destination.route) && isTab(targetState.destination.route)

object Routes {
    const val SEARCH = "search"
    fun album(id: Long) = "album/$id"
    fun artist(id: Long) = "artist/$id"
    /** The path goes in as a query, encoded: it has slashes in it, and is empty for the storage root. */
    fun folder(path: String) = "folder?path=${Uri.encode(path)}"
    fun songCover(id: Long) = "cover/song/$id"
    fun albumCover(id: Long) = "cover/album/$id"
    fun playlist(id: Long) = "playlist/$id"
    fun playlistCover(id: Long) = "cover/playlist/$id"
}

@Composable
fun TwilightRoot() {
    val container = LocalContext.current.container
    val library by container.music.library.collectAsStateWithLifecycle()
    val covers by container.covers.covers.collectAsStateWithLifecycle()
    val playerState by container.player.state.collectAsStateWithLifecycle()
    val playlists by container.playlists.playlists.collectAsStateWithLifecycle()
    val player = container.player

    // Keep the notification / lock-screen cover in sync with custom covers.
    LaunchedEffect(covers, library) {
        player.artworkResolver = { covers.artworkFor(it) }
        if (playerState.connected) player.refreshMetadata(library.songsById)
    }

    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val isTab = isTab(route)
    val showChrome = route?.startsWith("cover/") != true
    // The tab bar stays on detail pages too (album, artist, playlist, search). If it appeared and
    // disappeared, the back button and the back gesture would show it at different moments
    // (the gesture only switches pages when you let go), making the two look different.
    // The tab you came from stays highlighted.
    var currentTab by rememberSaveable { mutableStateOf(Tab.Songs.route) }
    LaunchedEffect(route) { if (isTab && route != null) currentTab = route }
    // Read by a tab page as it appears: did you just tap another tab, or come back from somewhere?
    val tabSwitch = remember { TabSwitch() }
    val switchedTab = remember(tabSwitch) { { tabSwitch.pending } }
    LaunchedEffect(route) { if (!isTab) tabSwitch.pending = false }
    // Albums, Artists and Folders can be hidden in Settings; their pages stay reachable from songs and search.
    val settings by container.currentSettings.collectAsStateWithLifecycle()
    val visibleTabs = remember(settings.showAlbumsTab, settings.showArtistsTab, settings.showFoldersTab) {
        Tab.entries.filter {
            when (it) {
                Tab.Albums -> settings.showAlbumsTab
                Tab.Artists -> settings.showArtistsTab
                Tab.Folders -> settings.showFoldersTab
                else -> true
            }
        }
    }
    val currentSong = playerState.currentSongId?.let { library.songsById[it] }

    // The mini player and Now Playing are one surface that opens and closes (see ExpandablePlayer).
    // Being a layer rather than a page means opening or closing can never pop the wrong screen.
    val sheet = rememberPlayerSheetState()
    LaunchedEffect(currentSong == null) { if (currentSong == null) sheet.snapClosed() }
    // Where the bottom bar reserved room for the pill, measured so the player knows where to shrink to.
    var pillSlot by remember { mutableStateOf<Rect?>(null) }

    // The song waiting to be added to a playlist (shows the "Add to playlist" sheet).
    val addToPlaylist = remember { mutableStateOf<Song?>(null) }

    val songActions = remember(nav, player) {
        SongActions(
            onPlayNext = player::playNext,
            onAddToQueue = player::addToQueue,
            onAddToPlaylist = { addToPlaylist.value = it },
            onEditCover = { nav.navigate(Routes.songCover(it.id)) },
            onGoToAlbum = { nav.navigate(Routes.album(it.albumId)) },
            onGoToArtist = { nav.navigate(Routes.artist(it.artistId)) },
        )
    }

    // The tabs' gradient fades out on the way to a detail page and back in on return.
    val tabStrength = animateFloatAsState(if (isTab || route == null) 1f else 0f, tween(260), label = "tabBackground")
    // Once Now Playing fills the screen, everything behind it stops drawing (and animating).
    val covered = remember(sheet) { derivedStateOf { sheet.fraction >= 1f } }
    val hideWhenCovered = Modifier.drawWithContent { if (!covered.value) drawContent() }

    val openPlayer = remember(sheet) { { sheet.expand() } }
    val hazeState = rememberHazeState()
    val menuHost = remember { GlassMenuHost() }
    val backdrop = remember { BackdropBlurState() }
    CompositionLocalProvider(
        LocalCovers provides covers,
        LocalOpenPlayer provides openPlayer,
        LocalGlassMenuHost provides menuHost,
        LocalBackdropBlur provides backdrop,
        LocalPageCovered provides covered,
    ) {
      // Blurs while a bottom panel is open, so the see-through panel looks like frosted glass.
      Box(Modifier.fillMaxSize().backdropBlur(backdrop)) {
        Scaffold(
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                if (showChrome) {
                    Column {
                        if (currentSong != null) {
                            // Empty space for the pill; the pill itself is drawn by ExpandablePlayer.
                            Spacer(
                                Modifier
                                    .fillMaxWidth()
                                    .height(MiniPlayerSlotHeight)
                                    .onGloballyPositioned { pillSlot = it.boundsInRoot() },
                            )
                        }
                        // The tab bar slides away as the player opens.
                        BottomBar(
                            nav, currentTab, visibleTabs, tabSwitch,
                            hideWhenCovered
                                .graphicsLayer { translationY = sheet.fraction * size.height }
                                // Frosted glass: lists scroll visibly behind the tab bar.
                                .glass(hazeState, tint = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f)),
                        )
                    }
                }
            },
        ) { padding ->
          CompositionLocalProvider(LocalBottomBarPadding provides padding.calculateBottomPadding()) {
            NavHost(
                navController = nav,
                startDestination = Tab.Songs.route,
                // Pages fill the space behind the mini player too, so its frosted glass has something to blur.
                modifier = Modifier
                    .padding(top = padding.calculateTopPadding())
                    .then(hideWhenCovered)
                    .hazeSource(hazeState)
                    .tabBackground { tabStrength.value },
                enterTransition = { fadeIn() + slideInHorizontally { it / 6 } },
                exitTransition = { fadeOut() },
                popEnterTransition = { fadeIn() },
                popExitTransition = { fadeOut() + slideOutHorizontally { it / 6 } },
                // The system back gesture plays the very same animation as the back button
                // (instead of Android's default "shrink into a card"), just following the finger.
                predictivePopEnterTransition = { fadeIn() },
                predictivePopExitTransition = {
                    if (initialState.destination.route?.startsWith("cover/") == true) {
                        slideOutVertically { it / 3 } + fadeOut()
                    } else {
                        fadeOut() + slideOutHorizontally { it / 6 }
                    }
                },
            ) {
                composable(Tab.Songs.route, enterTransition = TabEnter, exitTransition = TabExit) {
                  TabPage(popIn = switchedTab()) {
                    SongsScreen(
                        library = library,
                        playerState = playerState,
                        actions = songActions,
                        onSearch = { nav.navigate(Routes.SEARCH) },
                    )
                  }
                }
                composable(Tab.Albums.route, enterTransition = TabEnter, exitTransition = TabExit) {
                    TabPage(popIn = switchedTab()) { AlbumsScreen(library, onAlbum = { nav.navigate(Routes.album(it)) }, onSearch = { nav.navigate(Routes.SEARCH) }) }
                }
                composable(Tab.Artists.route, enterTransition = TabEnter, exitTransition = TabExit) {
                    TabPage(popIn = switchedTab()) { ArtistsScreen(library, onArtist = { nav.navigate(Routes.artist(it)) }, onSearch = { nav.navigate(Routes.SEARCH) }) }
                }
                composable(Tab.Folders.route, enterTransition = TabEnter, exitTransition = TabExit) {
                    TabPage(popIn = switchedTab()) { FoldersScreen(library, onFolder = { nav.navigate(Routes.folder(it)) }, onSearch = { nav.navigate(Routes.SEARCH) }) }
                }
                composable(Tab.Playlists.route, enterTransition = TabEnter, exitTransition = TabExit) {
                  TabPage(popIn = switchedTab()) {
                    PlaylistsScreen(
                        playlists = playlists,
                        library = library,
                        onPlaylist = { nav.navigate(Routes.playlist(it)) },
                        onSearch = { nav.navigate(Routes.SEARCH) },
                    )
                  }
                }
                composable(
                    "playlist/{id}",
                    arguments = listOf(navArgument("id") { type = NavType.LongType }),
                ) { entry ->
                    val playlist = playlists.firstOrNull { it.id == entry.arguments?.getLong("id") }
                    if (playlist != null) {
                        PlaylistDetailScreen(
                            playlist = playlist,
                            library = library,
                            playerState = playerState,
                            actions = songActions,
                            onEditCover = { nav.navigate(Routes.playlistCover(playlist.id)) },
                            onBack = { nav.popIfCurrent(entry) },
                        )
                    }
                }
                composable(Tab.Settings.route, enterTransition = TabEnter, exitTransition = TabExit) {
                    TabPage(popIn = switchedTab()) { SettingsScreen() }
                }
                composable(Routes.SEARCH) { entry ->
                    SearchScreen(
                        library = library,
                        playerState = playerState,
                        actions = songActions,
                        onAlbum = { nav.navigate(Routes.album(it)) },
                        onArtist = { nav.navigate(Routes.artist(it)) },
                        onBack = { nav.popIfCurrent(entry) },
                    )
                }
                composable(
                    "album/{id}",
                    arguments = listOf(navArgument("id") { type = NavType.LongType }),
                ) { entry ->
                    val album = library.albumsById[entry.arguments?.getLong("id")]
                    if (album != null) {
                        AlbumDetailScreen(
                            album = album,
                            playerState = playerState,
                            actions = songActions,
                            onEditCover = { nav.navigate(Routes.albumCover(album.id)) },
                            onArtist = { nav.navigate(Routes.artist(album.songs.first().artistId)) },
                            onBack = { nav.popIfCurrent(entry) },
                        )
                    }
                }
                composable(
                    "artist/{id}",
                    arguments = listOf(navArgument("id") { type = NavType.LongType }),
                ) { entry ->
                    val artist = library.artistsById[entry.arguments?.getLong("id")]
                    if (artist != null) {
                        ArtistDetailScreen(
                            artist = artist,
                            playerState = playerState,
                            actions = songActions,
                            onAlbum = { nav.navigate(Routes.album(it)) },
                            onBack = { nav.popIfCurrent(entry) },
                        )
                    }
                }
                composable(
                    "folder?path={path}",
                    arguments = listOf(navArgument("path") { type = NavType.StringType; defaultValue = "" }),
                ) { entry ->
                    val folder = library.foldersByPath[entry.arguments?.getString("path").orEmpty()]
                    if (folder != null) {
                        FolderDetailScreen(folder, playerState, songActions, onBack = { nav.popIfCurrent(entry) })
                    }
                }
                composable(
                    "cover/{type}/{id}",
                    arguments = listOf(
                        navArgument("type") { type = NavType.StringType },
                        navArgument("id") { type = NavType.LongType },
                    ),
                    enterTransition = { slideInVertically { it / 3 } + fadeIn() },
                    popExitTransition = { slideOutVertically { it / 3 } + fadeOut() },
                ) { entry ->
                    CoverEditorScreen(
                        type = entry.arguments?.getString("type") ?: "song",
                        id = entry.arguments?.getLong("id") ?: 0L,
                        library = library,
                        onDone = { nav.popIfCurrent(entry) },
                    )
                }
            }
          }
        }

        // A soft blur under the status bar: content scrolling up dissolves instead of hitting the clock.
        if (showChrome) {
            Box(
                hideWhenCovered
                    .fillMaxWidth()
                    .windowInsetsTopHeight(WindowInsets.statusBars.add(WindowInsets(top = 28.dp)))
                    .fadingTopGlass(hazeState),
            )
        }

        val slot = pillSlot
        if (showChrome && currentSong != null && slot != null) {
            // Outside the Scaffold, so give it the theme's text color explicitly.
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                ExpandablePlayer(
                    sheet = sheet,
                    slot = slot,
                    hazeState = hazeState,
                    song = currentSong,
                    library = library,
                    playerState = playerState,
                    connection = player,
                    onArtist = { sheet.collapse(); nav.navigate(Routes.artist(it.artistId)) },
                    onAddToPlaylist = { addToPlaylist.value = it },
                )
            }
        }

        // Pop-up menus (⋮, sort) sit above everything, including the mini player.
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            GlassMenuLayer(menuHost, hazeState)
        }
      }

      addToPlaylist.value?.let { song ->
          AddToPlaylistSheet(song, playlists, library, onDismiss = { addToPlaylist.value = null })
      }
    }
}

/** Goes back only if [entry] is still the visible screen, so double taps can't pop twice. */
private fun NavHostController.popIfCurrent(entry: NavBackStackEntry) {
    if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) popBackStack()
}

/** Remembers whether the latest page change came from tapping another tab. */
private class TabSwitch {
    var pending = false
}

@Composable
private fun BottomBar(nav: NavHostController, route: String?, tabs: List<Tab>, tabSwitch: TabSwitch, modifier: Modifier = Modifier) {
    ShortNavigationBar(modifier, containerColor = Color.Transparent) {
        tabs.forEach { tab ->
            ShortNavigationBarItem(
                selected = route == tab.route,
                onClick = {
                    // Tapping the tab you're already in (e.g. Albums while on an album) goes back to its list.
                    if (route == tab.route && nav.currentDestination?.route != tab.route) {
                        nav.popBackStack(tab.route, inclusive = false)
                        return@ShortNavigationBarItem
                    }
                    tabSwitch.pending = route != tab.route
                    nav.navigate(tab.route) {
                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(stringResource(tab.labelRes)) },
            )
        }
    }
}

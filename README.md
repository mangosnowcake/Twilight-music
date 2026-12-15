# Twilight

**A soft, calm music player for the songs on your Android phone.**

Twilight plays the music you already have: MP3s and other audio files stored on your phone. It's
built around gentle gradients, frosted glass and playful Material 3 Expressive motion, so your
library feels relaxing to browse and joyful to play.

## Why Twilight

### ✨ Material 3 Expressive, with frosted glass
Twilight is built on Google's newest Material 3 Expressive design: bouncy shapes, springy motion, a
wavy seek bar and morphing buttons. On top of that sits a layer of frosted glass inspired by the
Pixel's own UI. The mini player, tab bar, menus and every bottom panel blur whatever is behind them,
and Now Playing glows with a softly blurred copy of the cover.

### 🎨 Covers your way
Missing or ugly artwork? Give any song, album or playlist its own cover from your photos, then crop,
zoom, rotate, straighten and flip it right in the app. Your covers show up everywhere: lists, Now
Playing, the notification and the lock screen.

### 🔒 No login, no internet
No accounts, no sign-up, no ads and no streaming. Twilight doesn't even ask for internet access: open
it and your music is just there, and your music and listening habits never leave your phone.

## Features

**Your library**
- Songs, Albums, Artists and Playlists, read from your phone's music files (title, artist, album,
  track number, year and embedded cover art from their tags)
- Search across everything
- Sort songs by title, artist, album, recently added or duration
- Pick which music folders to include
- A **Liked songs** shelf at the top of your songs: tap the heart on Now Playing

**Playing**
- Now Playing with a softly blurred backdrop taken from the cover (or a gentle theme gradient when a
  song has none), a wavy seek bar and swipeable covers
- A frosted mini player that follows you around the app
- Queue you can reorder by dragging, with play next and add to queue
- Shuffle and repeat
- Background playback with notification and lock screen controls

**Winding down**
- Sleep timer: 15, 30 or 60 minutes, your own custom time, or stop at the end of the song
- Optional fade-out over the last 30 seconds
- The sleep timer button shimmers with a slow gradient while it's running

**Making it yours**
- Six color palettes (Twilight, Ocean, Sage, Peach, Rose and Slate), or your wallpaper's Material You
  colors
- Light and dark themes
- Choose whether Albums and Artists appear in the tab bar
- Custom covers for songs, albums and playlists, with crop, zoom, rotate and flip
- Playlists with their own covers, reordering and editing

## Install

Download the latest APK from the [Releases](../../releases) page and open it on your phone. Android
will ask you to allow installing apps from your browser or file manager the first time.

### Supported Android versions

**Android 12 or newer.** Twilight's frosted glass, blurred backdrops and wallpaper colors are built on
features that arrived in Android 12, so every supported phone gets exactly the same look, with
nothing cut back. Tested on Android 12 and Android 17.

- **Android 12 and newer:** everything, including the full blur effects and "Colors from wallpaper"
- **Android 13 and newer:** also a themed (monochrome) home screen icon, if you turn on themed icons
- **Android 11 and older:** not supported; the app can't be installed

## Build it yourself

1. Install [Android Studio](https://developer.android.com/studio).
2. **File › Open** and pick this folder (the one with `settings.gradle.kts`), then wait for Gradle
   sync to finish.
3. Pick your phone (with USB debugging on) or an emulator in the toolbar and press **Run**.

Built with Kotlin, Jetpack Compose, Material 3 Expressive, Media3 ExoPlayer, Coil, Haze and
DataStore.

<details>
<summary>Project layout</summary>

| Folder / file (`app/src/main/java/com/twilight/music/`) | What it does |
|---|---|
| `TwilightApp.kt` | App start-up; creates the shared objects (`AppContainer`) |
| `MainActivity.kt` | The single screen host and the "allow access" screen |
| `data/` | Reading your music (MediaStore), covers, playlists, likes, settings |
| `playback/` | Background playback service, player connection, sleep timer |
| `ui/TwilightRoot.kt` | Navigation, bottom bar, mini player |
| `ui/library/` | Songs, Albums, Artists, detail pages, search |
| `ui/player/` | Now Playing, queue, sleep timer panel |
| `ui/playlist/` | Playlists tab, playlist page, "Add to playlist" panel |
| `ui/cover/` | The cover editor |
| `ui/components/` | Shared pieces: frosted glass, song rows, menus, seek bar |
| `ui/theme/` | Colors, palettes, shapes and type |

</details>

<details>
<summary>Startup profile</summary>

`baselineprofile/` records the app starting up and a quick tour of the main screens, and saves the
result to `app/src/release/generated/baselineProfiles/`. Release builds ship it, so Android prepares
that code ahead of time and the app opens faster.

Regenerate it after big changes, with only an emulator connected:

```
ANDROID_SERIAL=emulator-5554 ./gradlew :app:generateReleaseBaselineProfile
```

On Windows, run it from a short path (for example `subst B: <project folder>`, then from `B:\`):
the results are copied through file paths too long for Windows otherwise.

</details>

<p align="center"><img src="docs/icon.png" width="128" alt="Twilight app icon: a happy face with closed eyes wearing headphones"></p>

# Twilight

A music player for the songs stored on your Android phone.

This is a personal project: I made it to be the music player I wanted to use myself, and I'm sharing
it in case someone else enjoys it too. It's free, there are no plans to sell it, and you're welcome to
try it, fork it or suggest changes.

## What it's like

- **Material 3 Expressive with frosted glass.** It uses Google's Material 3 Expressive components and
  motion, with a frosted-glass look inspired by the Pixel UI: the mini player, tab bar, menus and
  bottom panels blur what's behind them, and Now Playing shows a blurred copy of the cover.
- **Custom covers.** Any song, album or playlist can have its own cover picked from your photos, with
  crop, zoom, rotate, straighten and flip. Custom covers are also used in the notification and on the
  lock screen.
- **No login.** No account, no ads and no streaming. The app doesn't request internet access, so
  nothing leaves your phone.

## Features

**Library**
- Songs, Albums, Artists and Playlists, read from your music files' tags (title, artist, album,
  track number, year and embedded cover art)
- Search
- Sort songs by title, artist, album, recently added or duration
- Choose which music folders to include
- Liked songs, shown at the top of the Songs tab

**Playback**
- Now Playing with a blurred cover backdrop (or a theme gradient when a song has no cover), a wavy
  seek bar and swipeable covers
- Mini player that stays at the bottom of every screen
- Queue with drag to reorder, play next and add to queue
- Shuffle and repeat
- Background playback with notification and lock screen controls

**Sleep timer**
- 15, 30 or 60 minutes, a custom length, or stop at the end of the song
- Optional fade-out over the last 30 seconds

**Customization**
- Six color palettes (Twilight, Ocean, Sage, Peach, Rose and Slate), or your wallpaper's Material You
  colors
- Light and dark themes
- Show or hide the Albums and Artists tabs
- English, Japanese, Traditional Chinese, Simplified Chinese and Korean: follows your phone's language, or pick one in Settings
- Playlists with their own covers, reordering and editing

## Install

Download the latest APK from the [Releases](../../releases) page and open it on your phone. Android
will ask you to allow installing apps from your browser or file manager the first time.

### Supported Android versions

**Android 12 or newer.** The blur effects and wallpaper colors need Android 12, so the minimum is set
there and every supported phone looks the same. Tested on Android 12 and Android 17.

- **Android 12 and newer:** everything, including the full blur effects and "Colors from wallpaper"
- **Android 13 and newer:** also a themed (monochrome) home screen icon, if you turn on themed icons
- **Android 11 and older:** not supported; the app can't be installed

## Translations

All of the app's text lives in `app/src/main/res/values*/strings.xml`: `values/` is English, and each
other folder is one language (`values-ja`, `values-ko`, `values-b+zh+Hant`, `values-b+zh+Hans`).
Corrections and new languages are welcome. To add a language, copy `values/strings.xml` into a new
`values-<language>` folder, translate it, and add the language to `res/xml/locales_config.xml` and
`AppLanguage.kt`.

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

## License

Twilight is free software, licensed under the [GNU General Public License v3.0](LICENSE). You're free
to use, study, change and share it. If you share a modified version, it has to stay open source under
the same license.

Copyright © 2026 mangosnowcake

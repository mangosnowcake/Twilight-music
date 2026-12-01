# Bloom — a Material 3 Expressive music player

## Run it
1. Android Studio → **File › Open** → pick this folder (the one with `settings.gradle.kts`).
2. Wait for "Gradle sync" to finish (bottom status bar).
3. Pick a device in the toolbar (your phone with USB debugging, or the *Medium Phone* emulator) and press ▶ **Run**.

## Where things live (`app/src/main/java/com/bloom/music/`)
| Folder / file | What it does |
|---|---|
| `BloomApp.kt` | App start-up; creates the shared objects (`AppContainer`) |
| `MainActivity.kt` | The single screen host + "allow access" permission screen |
| `data/MusicRepository.kt` | Reads songs/albums/artists from the phone (MediaStore) |
| `data/CoverRepository.kt` | Saves and finds custom covers (songs, albums, playlists) |
| `data/PlaylistRepository.kt` | Your playlists, saved as `playlists.json` in app storage |
| `data/SettingsRepository.kt` | Theme, sleep-timer and sort settings (DataStore) |
| `playback/PlaybackService.kt` | Background playback, notification, lock screen (Media3) |
| `playback/PlayerConnection.kt` | What the UI uses to play/pause/skip |
| `playback/SleepTimer.kt` | Sleep timer with fade-out |
| `ui/theme/Theme.kt` | Colors, shapes, fonts, light/dark, Material You |
| `ui/BloomRoot.kt` | Navigation between screens, bottom bar, mini player |
| `ui/library/` | Songs, Albums, Artists, detail pages, Search |
| `ui/player/` | Now Playing, Queue, Sleep timer sheet |
| `ui/playlist/` | Playlists tab, playlist page, "Add to playlist" sheet |
| `ui/cover/CoverEditorScreen.kt` | Pick → crop / zoom / rotate / flip / resize a cover |
| `ui/settings/SettingsScreen.kt` | Settings page |

## Tech
Kotlin · Jetpack Compose · Material 3 1.5 (Expressive) · Media3 ExoPlayer · Coil 3 · DataStore. compileSdk 37.1, minSdk 26 (Android 8+).

## Startup profile

`baselineprofile/` records the app starting up and a quick tour of the main screens, and saves the
result to `app/src/release/generated/baselineProfiles/`. Release builds ship it, so Android prepares
that code ahead of time and the app opens faster (about 15% on the test emulator).

Regenerate it after big changes, with only the emulator selected:

```
ANDROID_SERIAL=emulator-5554 ./gradlew :app:generateReleaseBaselineProfile
```

On Windows, run it from a short path (for example `subst B: <project folder>`, then from `B:\`):
the results are copied through very long file paths that Windows can't create otherwise.

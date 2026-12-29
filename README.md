<p align="center"><img src="docs/icon.png" width="128" alt="Twilight app icon: a happy face with closed eyes wearing headphones"></p>

# Twilight

<p align="center"><b>English</b> · <a href="#日本語">日本語</a> · <a href="#繁體中文">繁體中文</a> · <a href="#简体中文">简体中文</a> · <a href="#한국어">한국어</a></p>

A music player for the songs stored on your Android phone.

This is a personal project: I made it to be the music player I wanted to use myself, and I'm sharing
it in case someone else enjoys it too. It's free, and you're welcome to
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

## Screenshots

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/screenshots/now-playing.webp" width="250" alt="Now Playing screen: a large cover over its own blurred copy, with a wavy seek bar and playback buttons"><br>Now Playing</td>
    <td align="center" width="33%"><img src="docs/screenshots/songs.webp" width="250" alt="Songs tab: liked songs at the top, the song list below, and the mini player above the tab bar"><br>Songs</td>
    <td align="center" width="33%"><img src="docs/screenshots/albums.webp" width="250" alt="Albums tab: a grid of album covers"><br>Albums</td>
  </tr>
  <tr>
    <td align="center" width="33%"><img src="docs/screenshots/queue.webp" width="250" alt="Queue: the upcoming songs, with buttons to remove them and handles to reorder them"><br>Queue</td>
    <td align="center" width="33%"><img src="docs/screenshots/settings.webp" width="250" alt="Settings: light and dark theme, color palettes and language"><br>Settings</td>
    <td align="center" width="33%"><img src="docs/screenshots/now-playing-dark.webp" width="250" alt="Now Playing screen in the dark theme"><br>Dark theme</td>
  </tr>
</table>

<p align="center"><img src="docs/screenshots/widgets.webp" width="400" alt="The 4×2 and 4×1 home screen widgets, each with a blurred cover as the background"><br>Home screen widgets</p>

The songs, artists and covers shown are made up for these screenshots.

## Features

**Library**
- Songs, Albums, Artists, Folders and Playlists, read from your music files' tags (title, artist, album,
  track number, year and embedded cover art)
- Search
- Sort songs by title, artist, album, recently added or duration, also inside folders and playlists
- Choose which music folders to include
- Liked songs, shown at the top of the Songs tab

**Playback**
- Now Playing with a blurred cover backdrop (or a theme gradient when a song has no cover), a wavy
  seek bar and swipeable covers
- Mini player that stays at the bottom of every screen
- Queue with drag to reorder, play next and add to queue
- Shuffle and repeat
- Background playback with notification and lock screen controls

**Home screen widgets**
- 4×1: the mini player on your home screen
- 4×2: the same with shuffle, repeat and previous, and the sleep timer: start it, watch it count down, turn it off
- A blurred cover as the background, tinted with your chosen colors, following light and dark mode
- Play continues your last queue, even when the app is closed

**Sleep timer**
- 15, 30 or 60 minutes, a custom length, or stop at the end of the song
- Optional fade-out over the last 30 seconds

**Customization**
- Seven two-tone color palettes (Dusk, Twilight, Ocean, Sage, Peach, Rose and Slate), or your wallpaper's Material You
  colors
- A color picker to theme the app from any single color, with your recent colors saved
- Light and dark themes
- Choose up to two of the Albums, Artists and Folders tabs to show
- English, Japanese, Traditional Chinese, Simplified Chinese and Korean: follows your phone's language, or pick one in Settings
- Playlists with their own covers, reordering and editing

**Backup**
- Export your settings, cover art, playlists and liked songs to one file, with or without your music files
- Import it on this or another phone: songs are matched by their file or tags, and exact copies aren't added twice

## Install

Download the latest APK from the [Releases](../../releases) page and open it on your phone. Android
will ask you to allow installing apps from your browser or file manager the first time.

### Supported Android versions

**Android 12 or newer.** The blur effects and wallpaper colors need Android 12, so the minimum is set
there and every supported phone looks the same. Tested on Android 12 and Android 17.

- **Android 12 and newer:** everything, including the full blur effects and "Colors from wallpaper"
- **Android 13 and newer:** also a themed (monochrome) home screen icon, if you turn on themed icons
- **Android 11 and older:** not supported; the app can't be installed

## Other languages

### 日本語

Twilight は、スマートフォンに保存された曲を再生する Android 向け音楽プレーヤーです。自分が使いたいプレーヤーとして個人的に作ったもので、誰かにも楽しんでもらえたらと思い公開しています。無料で使えます。

- Material 3 Expressive デザインに、Pixel の UI から着想を得たすりガラス風の見た目
- 曲・アルバム・プレイリストのカバーを自由に設定可能
- ログイン不要。インターネットへのアクセスもしません

[Releases](../../releases) ページから APK をダウンロードしてインストールできます（Android 12 以降）。

### 繁體中文

Twilight 是一款 Android 音樂播放器，用來播放儲存在手機上的歌曲。這是個人專案，原本只是想做一個自己喜歡用的播放器，分享出來希望其他人也會喜歡。完全免費。

- Material 3 Expressive 設計，加上受 Pixel 介面啟發的毛玻璃效果
- 可以為歌曲、專輯和播放清單自訂封面
- 不需要登入，也不會連上網路

可以到 [Releases](../../releases) 頁面下載 APK 安裝（需要 Android 12 以上）。

### 简体中文

Twilight 是一款 Android 音乐播放器，用来播放存储在手机上的歌曲。这是个人项目，原本只是想做一个自己喜欢用的播放器，分享出来希望其他人也会喜欢。完全免费。

- Material 3 Expressive 设计，加上受 Pixel 界面启发的毛玻璃效果
- 可以为歌曲、专辑和歌单自定义封面
- 无需登录，也不会联网

可以在 [Releases](../../releases) 页面下载 APK 安装（需要 Android 12 及以上）。

### 한국어

Twilight는 휴대전화에 저장된 노래를 재생하는 Android 음악 플레이어입니다. 제가 쓰고 싶은 플레이어를 만들어 본 개인 프로젝트이고, 다른 분들도 즐겁게 쓰셨으면 해서 공개했어요. 무료로 사용할 수 있어요.

- Material 3 Expressive 디자인에 Pixel UI에서 영감을 받은 반투명 유리 효과
- 노래, 앨범, 플레이리스트에 원하는 커버 설정 가능
- 로그인이 필요 없고, 인터넷에도 연결하지 않아요

[Releases](../../releases) 페이지에서 APK를 내려받아 설치할 수 있어요 (Android 12 이상).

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
| `data/Backup.kt`, `BackupService.kt` | Exporting and importing backups |
| `ui/TwilightRoot.kt` | Navigation, bottom bar, mini player |
| `ui/library/` | Songs, Albums, Artists, Folders, detail pages, search |
| `ui/player/` | Now Playing, queue, sleep timer panel |
| `ui/playlist/` | Playlists tab, playlist page, "Add to playlist" panel |
| `ui/cover/` | The cover editor |
| `ui/components/` | Shared pieces: frosted glass, song rows, menus, seek bar |
| `widget/` | Home screen widgets and their frosted background |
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

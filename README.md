<div align="center">
  <h1>नमस्ते · Namaste</h1>
  <p>An offline-first Android music player built with Kotlin, Jetpack Compose, and Media3.</p>

  <p>
    <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white&style=flat-square" alt="Android 8.0+">
    <img src="https://img.shields.io/badge/Kotlin-1.9.24-7F52FF?logo=kotlin&logoColor=white&style=flat-square" alt="Kotlin 1.9.24">
    <img src="https://img.shields.io/badge/Compose-1.7.5-4285F4?logo=jetpackcompose&logoColor=white&style=flat-square" alt="Jetpack Compose 1.7.5">
    <img src="https://img.shields.io/badge/License-GPL--3.0-blue?style=flat-square" alt="GPL-3.0">
  </p>

  <p>
    <a href="#download">Download</a> ·
    <a href="#screenshots">Screenshots</a> ·
    <a href="#features">Features</a> ·
    <a href="#build">Build</a> ·
    <a href="#architecture">Architecture</a> ·
    <a href="#credits">Credits</a> ·
    <a href="#license">License</a>
  </p>

  <br>
  <img src="docs/screenshots/hero.png" width="900" alt="Namaste home, now playing, and search screens">
</div>

Namaste is a free, open-source, ad-free offline-first YouTube Music player for Android — a lightweight alternative to bloated streaming apps. It searches YouTube Music through direct InnerTube and NewPipe Extractor, caches streams locally, saves tracks to app-private storage, and plays downloaded files offline with no ads, analytics, or mandatory account. When the phone loses connectivity, the home screen switches to show downloaded songs only.

This project is a GPL-3.0 fork of [Noob Music](https://github.com/playboy-gg/Noob%20Music) with a redesigned interface, Devanagari wordmark typography (`Kalam Bold`), Android 11 desugaring support, resumable downloads, stream URL caching, and audio loudness normalization.

## Download

Get the latest APK (`v1.2`, Android 8.0+) from **[GitHub Releases](https://github.com/Prashxonline/Namaste/releases/latest)**.

1. Download `NamasteMusic.apk`.
2. Open it and allow installs from your browser or file manager if Android asks.
3. No account or storage permission is needed.

## Screenshots

<table>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/home.png" width="230" alt="Home screen">
      <br><sub>Home with Hindi wordmark, shortcuts, split nav, and mini player</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/player.png" width="230" alt="Now Playing screen">
      <br><sub>Now Playing with offline badge, output pill, and artwork tint</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/search.png" width="230" alt="Search results">
      <br><sub>YouTube Music search with filter chips</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <img src="docs/screenshots/downloads.png" width="230" alt="Downloads screen">
      <br><sub>Grouped downloads list</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/settings.png" width="230" alt="Settings hub">
      <br><sub>Settings with live summaries</sub>
    </td>
    <td align="center" width="33%">
      <img src="docs/screenshots/library.png" width="230" alt="Library screen">
      <br><sub>Library and Spotify link import</sub>
    </td>
  </tr>
</table>

## Features

### Playback and audio

- Media3 `MediaSessionService` background playback with notification, lock screen, headset, and Android Auto controls
- Hardware-deck player screen with artwork-matched accent color, offline format badge (`Offline · M4A`), audio output pill, and swipe-to-skip artwork
- Queue with drag-to-reorder, swipe-to-remove with undo, and manual/auto chips
- Audio loudness normalization (positive gain via `LoudnessEnhancer`, attenuation via player volume), equalizer, bass boost, virtualizer, playback speed with pitch lock, skip silence, and sleep timer with fade-out
- Bounded LRU stream URL cache with per-entry TTL, multi-client InnerTube player fallback (`ANDROID_VR`, then `IOS`), and a single in-place retry when a stream link expires

### Offline and downloads

- Saves tracks locally inside app-private storage with `.part` resume and 7-day stale partial cleanup
- Automatic retry on transient errors and fresh URL re-resolve on HTTP `403`/`410`
- Offline home view lists downloaded songs only, without alphabet index clutter
- Wi-Fi-only option, quality picker, storage summary, "Save to device" via the system file picker, and backup/restore for favourites, playlists, and settings

### Search, discovery, and lyrics

- YouTube Music search with filter chips, recent searches, paging, and artist pages
- Home feed with continue listening, subscriptions, radio, moods, and local Personal Mix scoring
- Synced lyrics fallback chain across lrc.red/BiniLyrics, Better Lyrics, Portato, LyricsPlus, Unison, KuGou, and LRCLIB (word-synced first, then line-synced, then plain text)
- Spotify link import, plus optional ListenBrainz scrobbling, Subsonic server streaming, and YouTube Music sign-in

### Interface and accessibility

- Light and dark themes, adjustable corner style, compact song row toggle, and haptic strength setting (`Soft` / `Crisp`)
- `Kalam Bold` display font for the `नमस्ते` wordmark and splash screen
- Split bottom navigation pill (`Home`, `Library`) with a dedicated circular Search button, paired with a capsule mini player and circular progress ring
- 48 dp minimum touch targets, content descriptions on icon-only controls, `strings.xml` localization, and Reduce Motion support

## Build

Requirements: **JDK 17**, **Android SDK Platform 34** (Build Tools 34.x), and the included **Gradle 8.7** wrapper. Minimum supported Android version is **8.0 (API 26)**.

```bash
git clone https://github.com/Prashxonline/Namaste.git
cd Namaste

# If gradlew lost execute permissions on Android storage:
chmod +x gradlew

# Debug APK
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk

# JVM unit tests
./gradlew testDebugUnitTest

# Release APK (uses keystore.properties at repo root if present)
./gradlew assembleRelease
```

Release signing credentials go in `keystore.properties` (git-ignored). Never commit `.jks` files, `.keystore` files, `local.properties`, or API tokens.

> **Version note:** Kotlin `1.9.24` and Compose compiler `1.5.14` are pinned together in Groovy DSL (`build.gradle`, `app/build.gradle`) so on-device builders like AndroidIDE and CodeAssist stay compatible. `coreLibraryDesugaring` (`desugar_jdk_libs_nio:2.1.4`) is enabled so NewPipe Extractor runs on Android 8 through 12 without `NoSuchMethodError` on Java 10+ `URLEncoder` overloads.

## Stack

| Layer | Library |
|---|---|
| Language | Kotlin 1.9.24 |
| UI | Jetpack Compose 1.7.5, Material 3 1.3.1 |
| Playback | AndroidX Media3 1.3.1 (ExoPlayer, DataSource, Session) |
| Extractor | [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor) 0.26.5 |
| Desugaring | `desugar_jdk_libs_nio` 2.1.4 |
| Concurrency | Kotlin Coroutines 1.8.1 |
| Build | AGP 8.5.2, Gradle 8.7 (Groovy DSL), SDK 26 to 34 |
| Tests | JUnit 4.13.2 (30 JVM unit test files) |

No Room, Hilt, KSP, kapt, Coil, or Navigation-Compose.

## Architecture

State flows down from `MusicViewModel` as immutable snapshots; events flow up as callbacks. Composables stay decoupled from ExoPlayer, disk storage, and network calls.

```mermaid
flowchart TD
    UI["Compose UI (screens, components, theme)"] --> VM["MusicViewModel"]
    VM --> PC["PlayerConnection (MediaController)"]
    PC --> PS["PlaybackService (Media3)"]
    PS --> EXO["ExoPlayer + LoudnessEnhancer"]
    VM --> DC["DownloadCenter (foreground service)"]
    DC --> NP["NewPipe Extractor + InnerTube fallback"]
    VM --> LY["Lyrics providers"]
    VM --> ST["SharedPreferences stores"]
```

```text
app/src/main/java/com/noob/music/
  data/        repositories, stream cache, downloads, lyrics, accounts, scorer
  playback/    MediaSessionService, PlayerConnection, audio normalization, widget
  ui/          MusicApp, MusicViewModel, screens, components, theme, glass, motion
app/src/main/res/   strings, icons, Kalam Bold and Plus Jakarta Sans fonts
app/src/test/       30 JVM unit test files
docs/               screenshots, third-party license texts, release notes
```

## Privacy

Namaste has no analytics SDK, no advertising SDK, and no account requirement. `allowBackup="false"` disables Android cloud backup. Optional credentials (ListenBrainz, Subsonic, YouTube Music cookies) live in a separate `accounts` preferences file that backup exports exclude, encrypted at rest with an Android Keystore AES-256-GCM key. Details are in [`PRIVACY.md`](PRIVACY.md).

## Credits

- [Noob Music](https://github.com/playboy-gg/Noob%20Music) (GPL-3.0) by Harish (`playboy-gg`) and `Sandeepbedia`: upstream codebase this fork builds on
- [vivi-music](https://github.com/vivizzz007/vivi-music) (GPL-3.0): reference for the bounded LRU stream URL cache and Android-safe loudness normalization math
- [NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor) (GPL-3.0): YouTube Music extraction
- Vendored Apache-2.0 source: [Backdrop](https://github.com/Kyant0/backdrop), [Capsule](https://github.com/Kyant0/Capsule), [Android Liquid Glass](https://github.com/Kyant0/AndroidLiquidGlass) by Kyant0, and [FloatingTabBar](https://github.com/elyesmansour/compose-floating-tab-bar) by Elyes Mansour
- Fonts: [Kalam](https://github.com/google/fonts/tree/main/ofl/kalam) (SIL OFL 1.1) and [Plus Jakarta Sans](https://github.com/tokotype/PlusJakartaSans) (SIL OFL 1.1)
- Icons: Material Icons (Apache-2.0) and Lucide (ISC)

Full license texts and dependency notices live in [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md) and [`docs/licenses/`](docs/licenses/).

## FAQ

### Does Namaste require a Google account or sign-in?
No. Search, streaming, offline downloads, playlists, and lyrics work without any account or sign-in.

### How does offline playback work?
Tracks downloaded inside Namaste are saved in app-private storage with resumable downloads. No storage permission is needed, and when your phone goes offline the home screen switches to show downloaded songs only.

### Is Namaste free, ad-free, and safe to install?
Yes. Namaste is licensed under GPL-3.0 with no ads, analytics SDKs, or remote crash reporting. APKs are published on GitHub Releases with SHA-256 checksums, and the in-app updater verifies checksum, package name, version code, and signing certificate before handing an update to Android's installer.

### What Android versions are supported?
Android 8.0 (API 26) and newer, including Android 8 to 12 via core library desugaring.

## License

Licensed under the **GNU General Public License v3.0** (`GPL-3.0-only`). See [`LICENSE`](LICENSE) for the full text. Copyright notices from upstream Noob Music and vendored libraries remain intact as required by their licenses.

Namaste is not affiliated with YouTube, Google, Spotify, ListenBrainz, or any lyrics provider. No music, artwork, or lyrics are bundled in this repository.

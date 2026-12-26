<a id="only-player"></a>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset=".github/docs/assets/hero-banner-dark.en.webp">
    <img src=".github/docs/assets/hero-banner.en.webp" width="100%" alt="Only Player">
  </picture>
</p>

<p align="center">
  <b>A crafted local &amp; cloud video player for Android</b><br>
  <sub>Built with Kotlin, Jetpack Compose, Miuix &amp; Media3 · Android 11+ · ASS &amp; Online Subtitles · 10-Band DSP EQ · WebDAV / SMB / FTP</sub>
</p>

<p align="center">
  <a href="README.md"><img alt="English" src="https://img.shields.io/badge/Language-English-7C5CFF?style=flat-square"></a>
  <a href=".github/docs/README.zh-CN.md"><img alt="简体中文" src="https://img.shields.io/badge/语言-简体中文-64748B?style=flat-square"></a>
  <a href="https://github.com/Kindness-Kismet/only_player/releases/latest"><img alt="Release" src="https://img.shields.io/github/v/release/Kindness-Kismet/only_player?style=flat-square&amp;color=7C5CFF&amp;label=Release&amp;logo=github&amp;logoColor=white"></a>
  <a href="#-installation"><img alt="Android 11+" src="https://img.shields.io/badge/Android-11%2B-7C5CFF?style=flat-square&amp;logo=android&amp;logoColor=white"></a>
  <a href="https://developer.android.com/media/media3"><img alt="Media3" src="https://img.shields.io/badge/Engine-Media3-7C5CFF?style=flat-square"></a>
  <a href="LICENSE"><img alt="License GPL-3.0" src="https://img.shields.io/badge/License-GPL--3.0-7C5CFF?style=flat-square"></a>
</p>

<p align="center">
  <a href="#-highlights">Highlights</a> ｜ <a href="#-app-screenshots">Screenshots</a> ｜ <a href="#-installation">Download</a> ｜ <a href="#-playback--controls">Playback &amp; HUD</a> ｜ <a href="#-subtitles-audio--video">Subtitles &amp; DSP</a> ｜ <a href="#-faq">FAQ</a> ｜ <a href="#-development-guide">Development</a> ｜ <a href="#-support-the-project">Support</a>
</p>

---

## ✨ Highlights

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>📁 Smart Local Media Library</h3>
      <p>Switch seamlessly between <b>Folder Tree</b>, <b>Folders</b>, and <b>All Videos</b> in List or Grid layouts with <code>0.75×–1.50×</code> card scaling and per-directory quick settings. Includes instant search, playback history, custom playlists, favorites, excluded/allowlisted scan folders, optional <code>.nomedia</code> scanning, and a built-in Recycle Bin.</p>
    </td>
    <td width="50%" valign="top">
      <h3>☁️ Direct Cloud &amp; NAS Streaming</h3>
      <p>Connect directly to <b>WebDAV</b>, <b>SMB</b>, and <b>FTP</b> servers with custom ports, credentials, and optional proxy routing. Browse remote directories with cloud thumbnails, sort by title, modification date, size, or path, and keep per-server quick settings and resume progress.</p>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>🎬 Cinema Playback &amp; Custom HUD</h3>
      <p>Enjoy instant resume, case-insensitive folder queue autoplay, chapters, bookmarks, sleep timer, loop/shuffle, Picture-in-Picture (Native &amp; Custom), background playback, Ambience glow, and SDR-accurate frame screenshots — with <b>20+ controls freely arrangeable</b> across HUD slots.</p>
    </td>
    <td width="50%" valign="top">
      <h3>💬 Pro Subtitle &amp; Font Studio</h3>
      <p>Render rich <b>ASS/SSA effects</b>, import multiple fonts or an entire font folder, and preview typography live while playing. Search online across <b>OpenSubtitles</b>, <b>SubtitleCat</b>, and custom <b>HTTPS JSON sources</b> with smart release matching and automatic saving to a remembered subtitle folder.</p>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>🎚 10-Band EQ &amp; 6-Axis Video Filters</h3>
      <p>Shape sound with a <b>10-band DSP equalizer</b> (<code>31 Hz – 16 kHz</code>, <code>±12 dB</code>), presets, up to <b>200% volume boost</b>, loudness normalization, and spatial audio. Fine-tune brightness, contrast, saturation, hue, gamma, and sharpening with savable presets — or bypass shaders for zero-copy direct output.</p>
    </td>
    <td width="50%" valign="top">
      <h3>✨ Miuix Glass UI, Privacy &amp; Portability</h3>
      <p>Crafted with Miuix &amp; Material 3: Light, Dark, and Android 12+ Monet Dynamic Color, <b>HyperOS 4 floating blurred bars</b>, persistent global UI scaling, screenshot &amp; Recents privacy protection, one-file settings backup/restore, and in-app <b>Stable / Beta</b> update checks.</p>
    </td>
  </tr>
</table>

---

## 📱 App Screenshots

<sub>[↑ Top](#only-player)</sub>

<table>
  <tr>
    <td width="25%" align="center" valign="top">
      <img src=".github/docs/assets/shot-library.en.webp" width="100%" alt="Local Media Library"><br>
      <sub><b>Local Media Library</b><br>Folder tree, thumbnails &amp; HyperOS 4 floating bar</sub>
    </td>
    <td width="25%" align="center" valign="top">
      <img src=".github/docs/assets/shot-quick-settings.en.webp" width="100%" alt="Quick Settings Sheet"><br>
      <sub><b>Quick Settings</b><br>View modes, List/Grid layouts &amp; sorting</sub>
    </td>
    <td width="25%" align="center" valign="top">
      <img src=".github/docs/assets/shot-cloud.en.webp" width="100%" alt="Cloud Servers Dark Mode"><br>
      <sub><b>Cloud &amp; NAS (Dark)</b><br>Direct FTP, SMB &amp; WebDAV streaming</sub>
    </td>
    <td width="25%" align="center" valign="top">
      <img src=".github/docs/assets/shot-settings.en.webp" width="100%" alt="Settings Overview Dark Mode"><br>
      <sub><b>Settings Hub (Dark)</b><br>Miuix preference cards &amp; full tuning</sub>
    </td>
  </tr>
</table>

<details>
<summary><b>🎨 View Appearance &amp; HyperOS 4 Navigation Bar Customization</b></summary>
<br>
<p align="center">
  <img src=".github/docs/assets/shot-appearance.en.webp" width="260" alt="Appearance and HyperOS 4 Bar Customization">
</p>
</details>

### Quick Start in 3 Steps

1. **Grant Media Access** — Open Only Player and grant storage permissions when prompted so the local media synchronizer can index your videos and stream metadata.
2. **Organize & Connect** — Browse local folders, open **Quick Settings** to customize view mode, grid scale, and visible metadata badges, or add a **WebDAV / SMB / FTP** server under the **Cloud** tab.
3. **Play Anywhere** — Tap any local or remote video to launch playback, or open video files and streams directly from external file managers and apps.

---

## 📦 Installation

<sub>[↑ Top](#only-player)</sub>

### Download APK

Grab the latest signed APK from **[GitHub Releases (Latest Stable)](https://github.com/Kindness-Kismet/only_player/releases/latest)**. Early preview builds are published as pre-releases under **[All Releases](https://github.com/Kindness-Kismet/only_player/releases)**, and stable release notes are tracked in **[CHANGELOG.md](.github/CHANGELOG.md)**.

| Target Device | APK Package | Notes |
|---|---|---|
| **ARM64 phones & tablets** *(Recommended)* | `Only-Player_<version>_arm64-v8a.apk` | Modern 64-bit Snapdragon, MediaTek, Tensor, Exynos, Kirin devices |
| **x86-64 devices & emulators** | `Only-Player_<version>_x86_64.apk` | Chromebook Android containers, PC subsystems, and Android Studio emulators |

### System Requirements

- **Android 11 or later** (`API 30+`).
- A 64-bit `arm64-v8a` or `x86_64` processor matching the downloaded package.

> [!TIP]
> You can check for new releases directly inside the app under **Settings → About → Check for updates**, and switch between the **Stable** and **Beta** update channels at any time.

---

## 🎬 Playback & Controls

<sub>[↑ Top](#only-player)</sub>

<table>
  <tr>
    <td width="50%" align="center" valign="top">
      <img src=".github/docs/assets/shot-player-hud.webp" width="100%" alt="Widescreen Cinema HUD &amp; ASS Subtitles"><br>
      <sub><b>Widescreen Cinema HUD</b> — Bilingual ASS subtitle rendering &amp; corner controls</sub>
    </td>
    <td width="50%" align="center" valign="top">
      <img src=".github/docs/assets/shot-player-menu.en.webp" width="100%" alt="Only Player In-Player Translucent Menu Drawer"><br>
      <sub><b>Translucent Menu Drawer</b> — Instant access to 20+ arrangeable playback tools</sub>
    </td>
  </tr>
</table>

<p align="center">
  <img src=".github/docs/assets/player-gestures.en.svg" width="100%" alt="Only Player Touch Gestures and Reorderable HUD Layout">
</p>

### Touch Gestures

| Gesture | Zone | Action & Customization |
|---|---|---|
| **Vertical swipe** | Left / Right | Adjust screen brightness (left, optional memory) or player volume (right, up to `200%` when boost is enabled) with independent sensitivity |
| **Horizontal swipe** | Full viewport | Smooth timeline seek with configurable seek increment, sensitivity, and optional preview frames |
| **Double tap** | Left / Center / Right | Rewind, Play/Pause, or Fast-Forward (configurable mode and skip seconds) |
| **Long press** | Full viewport | Hold for temporary fast playback (default `2.0×`) or drag horizontally for variable speed (`0.2×–4.0×`) |
| **Pinch & drag** | Full viewport | Smooth pinch-to-zoom and pan positioning alongside aspect presets (*Best Fit, Stretch, Crop*, etc.) |

### Reorderable Player HUD

Under **Settings → Player → Customize controls**, over 20 tools can be freely placed and ordered into four slots while core transport buttons (*Back, Previous, Play/Pause, Next, Menu*) remain anchored:

- **Top-Right & Bottom-Right Slots** — Pin instant actions such as *Rotate (with fixed landscape side option), Playlist Queue, Playback Speed, Frame Screenshot, Picture-in-Picture, Ambience Mode, Screen Lock, Mute,* or *Mirror Video*.
- **Overflow Menu & Hidden Slots** — Keep power tools organized (*Subtitle Management, Subtitle Style, Audio Track, 10-Band Equalizer, Video Filters, Chapters, Playback Marks, Sleep Timer, Decoder Priority, Background Play, Loop, Shuffle*) or hide unused buttons for a minimal HUD.

---

## 🎚 Subtitles, Audio & Video

<sub>[↑ Top](#only-player)</sub>

<table>
  <tr>
    <td width="50%" align="center" valign="top">
      <img src=".github/docs/assets/shot-player-subtitles.en.webp" width="100%" alt="In-Player Subtitle Management"><br>
      <sub><b>Subtitle Management</b> — Track switching, delay/speed sync &amp; remembered folder</sub>
    </td>
    <td width="50%" align="center" valign="top">
      <img src=".github/docs/assets/shot-player-subtitle-style.en.webp" width="100%" alt="In-Player Live Subtitle Style"><br>
      <sub><b>Live Subtitle Styling</b> — Sample preview, imported font library, bold &amp; size</sub>
    </td>
  </tr>
  <tr>
    <td width="50%" align="center" valign="top">
      <img src=".github/docs/assets/shot-player-eq.en.webp" width="100%" alt="In-Player 10-Band Audio Equalizer"><br>
      <sub><b>10-Band Audio Equalizer</b> — Sound presets, custom profiles &amp; band tuning</sub>
    </td>
    <td width="50%" align="center" valign="top">
      <img src=".github/docs/assets/shot-player-filters.en.webp" width="100%" alt="In-Player GPU Video Filters"><br>
      <sub><b>GPU Video Filters</b> — 6-axis adjustments, presets &amp; zero-copy direct output</sub>
    </td>
  </tr>
</table>

### Subtitle Management & Live Styling

- **Independent Controls, Shared Configuration** — Track management and appearance styling are separated into two dedicated playback sheets that stay in sync with **Settings → Subtitle**.
- **Online Search & Custom HTTPS Sources** — Query **OpenSubtitles**, **SubtitleCat**, and user-defined **HTTPS JSON endpoints** simultaneously. Results are ranked by preferred language, episode tag (`SxxExx`), release year, and filename tokens, with per-source status badges.
- **Remembered Subtitle Folder** — Choose a dedicated subtitle directory for opening, matching, and automatically saving downloaded subtitles, with safe duplicate-filename handling and non-destructive remove/undo in track details.
- **ASS Effects & Font Library** — Preserve embedded ASS styles or customize font, size, scale, bold weight, color, background, outline thickness, drop shadow, and bottom padding — with **multi-font & font-folder imports** and **live playback preview**.

### Audio DSP & Video Rendering

- **10-Band Equalizer & Boost** — Sculpt frequencies across 10 ISO bands (`31 Hz` to `16 kHz`, `-12 dB` to `+12 dB`) using *Flat*, *Vocal*, *Bass Boost*, or saved custom presets, paired with `200%` volume boost, loudness normalization, and spatial audio.
- **6-Axis Video Filters & Zero-Copy Path** — Adjust *Brightness, Contrast, Saturation, Hue, Gamma,* and *Sharpening* and save named presets. When filters are disabled, playback automatically switches to direct video output with SDR-accurate `PixelCopy` screenshots.
- **Settings Backup & Privacy** — Export or restore all app and player preferences via **Settings → General → Backup settings**. Playback preferences and imported subtitle resources are excluded from Android cloud backups, and custom-source hostnames/payloads are redacted from logs.

---

## ❓ FAQ

<sub>[↑ Top](#only-player)</sub>

<details open>
<summary><b>Why are some local videos missing from the media library?</b></summary>
<br>

Check that media access permission is granted and review **Settings → Media library** for excluded folders or scan-folder allowlists, then pull to refresh. Directories containing a `.nomedia` file (and their subfolders) are hidden by default — enable **Ignore .nomedia files** and grant All Files Access when prompted to include them.
</details>

<details>
<summary><b>Why does a video fail to play, stutter, or have missing audio?</b></summary>
<br>

Verify that the local file or remote share is still reachable. If a container opens with a black screen, codec error, or silent audio track (e.g., certain high-profile HEVC/AV1 or multi-channel surround streams), switch **Decoder priority** between *Automatic*, *Prefer Device (Hardware)*, and *Prefer App (Software / FFmpeg)* in player settings or the in-player Decoder sheet.
</details>

<details>
<summary><b>How do I fix garbled text, sync drift, or styling issues in subtitles?</b></summary>
<br>

- **Garbled characters**: Open **Settings → Subtitle → Text encoding** to specify the file charset if auto-detection misses a legacy encoding.
- **Out-of-sync timing**: Adjust **Subtitle delay** and **Subtitle speed** directly inside the player's **Subtitle sync** controls.
- **Missing ASS fonts or overrides**: Import required `.ttf` / `.otf` files (or an entire font folder) in subtitle settings and make sure **Apply embedded styles** is enabled for styled ASS tracks.
</details>

<details>
<summary><b>How do I stream videos from my NAS or home server?</b></summary>
<br>

Switch to the **Cloud** tab (enable it under **Settings → Appearance** if hidden), tap **Add server (`+`)**, choose **SMB**, **WebDAV**, or **FTP**, and fill in the host, port, path, credentials, and optional proxy configuration.
</details>

---

## 🛠 Development Guide

<sub>[↑ Top](#only-player)</sub>

### Prerequisites

| Tool | Requirement |
|---|---|
| **JDK** | `26` — automatically downloaded into `build/jdk/` by `scripts/prebuild.py` (no system-wide JDK needed) |
| **Android SDK** | Android SDK Platform `37` (`compileSdk 37.2`, `minSdk 30`); NDK and CMake versions are pinned in the [version catalog](gradle/libs.versions.toml), configured via `local.properties` (`sdk.dir`) or `ANDROID_HOME` |
| **Bash** | Git for Windows on Windows; system Bash on Linux and macOS |
| **Python** | `3.10+` for environment bootstrap and APK packaging scripts |
| **Gradle** | Included repository Gradle Wrapper (`./gradlew` / `gradlew.bat`) |

```bash
git clone https://github.com/Kindness-Kismet/only_player.git
cd only_player
python scripts/prebuild.py
```

`prebuild.py` verifies or restores Gradle wrapper files, provisions a portable **Temurin JDK 26** under `build/jdk/`, and checks Android SDK reachability (`--force` replaces the portable JDK; `-v` / `--verbose` prints download URLs and detected paths). In Android Studio, select JDK 26 for Gradle and sync the project. The first native build downloads and verifies the [FFmpeg source](feature/player/src/main/cpp/windows_media/README.md) for WMV3/WMA2.

### Architecture

<p align="center">
  <img src=".github/docs/assets/architecture.en.svg" width="100%" alt="Only Player Multi-Module Architecture and Unidirectional Data Flow">
</p>

Only Player adopts a strict **multi-module layered architecture** with **unidirectional data flow (UDF)**:

| Module | Responsibility |
|---|---|
| `app` | Application class, [MainActivity](app/src/main/java/one/only/player/MainActivity.kt), root navigation graphs, Hilt assembly, and isolated `:crash` recovery process |
| `feature/videopicker` | Local media library, search, playback history, playlists, favorites, WebDAV/SMB/FTP cloud browser, and quick settings |
| `feature/player` | `PlayerActivity` (`singleTask`), `PlayerService` background session, gesture & HUD engine, ASS/online subtitles, 10-band EQ, and video filters |
| `feature/settings` | Appearance, media library, player, controls customization, gesture, decoder, audio, subtitle, general backup, and about screens |
| `core/domain` | Business orchestration and reusable Use Cases |
| `core/data` | Repository interfaces, Hilt bindings, implementations, and entity/model mappers |
| `core/media` | MediaStore & filesystem scanning, incremental synchronization, and parallel stream probing |
| `core/database` | Room database (`v15`), DAOs, entities, Room schemas, and `NOCASE` path indexes |
| `core/datastore` | Typed DataStore sources and JSON serializers for application and player preferences |
| `core/ui` | Shared Miuix & Material 3 Compose components, themes, icons, and localized string resources (`en`, `zh-CN`, `zh-TW`) |
| `core/model` | Pure Kotlin domain models, invariants, serializers, and case-preserving/case-folding `StoragePath` (zero Android or IO dependencies) |
| `core/common` | Sanitized `Logger`, `FileLogStore`, coroutine dispatchers, app scopes, and platform extensions |
| `scripts` | `prebuild.py`, `build.py`, launcher icon vector generator, concurrency helper, and skill mirror sync tooling |

### Coding Conventions

- **Layer & Threading Boundaries** — Keep IO inside repositories or feature-local helpers on injected dispatchers, business orchestration in Use Cases, and immutable UI state (`StateFlow` / `DataState<T>`) in ViewModels. Features never depend on each other directly.
- **External Storage Paths** — Represent `/storage/emulated/0` media paths with `StoragePath` (`canonicalPathOrSelf()` → `StoragePath.of()`): use type semantics for case-insensitive comparison/prefix checks and `.value` for file IO, Room persistence, and UI display.
- **Code Style & Automation** — Use explicit imports, trailing commas in multiline lists, flat guard clauses, and assign every interactive Compose element a stable `Modifier.testTag()` or `contentDescription`.

See **[AGENTS.md](AGENTS.md)** for the authoritative architecture, path semantics, and engineering rules.

### Build and Validation

**Build a debug or release APK** (run `python scripts/prebuild.py` once beforehand):

```bash
python scripts/build.py build-apk --abi arm64-v8a --build-type debug --jobs 12
```

| Option | Values & Behavior |
|---|---|
| `--abi` | `arm64-v8a` or `x86_64`; omit to build both supported ABIs |
| `--build-type` | `debug`, `release` *(default, requires signing env vars)*, or `release-with-debug-signing` *(local R8/minified check)* |
| `--jobs` | Parallel Gradle workers `1–64` *(default: `12`)* |
| `--clean` | Remove previous `.apk` files from `build/apk/` before building |
| `-v`, `--verbose` | Print full command invocations and detailed Gradle output |

Packaged artifacts are collected under `build/apk/`:

- **Release**: `Only-Player_<version>_<abi>.apk`
- **Debug**: `Only-Player_<version>_<abi>_debug.apk`
- **Release with debug signing**: `Only-Player_<version>_<abi>_release-with-debug-signing.apk`

**Format and lint code changes** *(run sequentially so formatting completes before checking)*:

```bash
./gradlew --max-workers=12 ktlintFormat
./gradlew --max-workers=12 ktlintCheck
```

**Validate build and runtime changes**:

```bash
./gradlew --max-workers=12 ktlintCheck test assembleDebug --warning-mode=all
```

Inspect module test reports under `**/build/reports/tests/` (note that `NO-SOURCE` does not count as executed test coverage), verify playback changes on a real device or emulator, and run `./gradlew connectedAndroidTest` when instrumentation checks are needed. Pure documentation updates do not require formatting, tests, or APK builds.

### Release Channels

```mermaid
flowchart LR
    PR["Feature / Fix PR"] --> BETA["beta branch"]
    BETA --> TEST["test.yaml<br/>ktlint + skill mirror check"]
    TEST -->|Product changes detected| PUB_BETA["publish-beta.yaml<br/>Signed Pre-Release APK"]
    BETA -->|Bump version & CHANGELOG| MAIN["Promote beta → main"]
    MAIN -->|versionName changed| PUB_MAIN["publish.yaml<br/>Signed Latest Release + beta-base tag"]
```

| Channel | Branch | Workflow & Trigger |
|---|---|---|
| **Beta** | `beta` | [test.yaml](.github/workflows/test.yaml) validates formatting and skill mirrors, then triggers [publish-beta.yaml](.github/workflows/publish-beta.yaml) when product changes exist since the last baseline tag (also supports manual dispatch) |
| **Stable** | `main` | [publish.yaml](.github/workflows/publish.yaml) builds signed `arm64-v8a` and `x86_64` APKs when `versionName` changes in `app/build.gradle.kts` (or via manual dispatch on `main`) |

To cut a stable release, bump `versionName` / `versionCode` and update [.github/CHANGELOG.md](.github/CHANGELOG.md) on `beta`, then merge `beta` into `main`.

---

## 📋 Contribution Guidelines

<sub>[↑ Top](#only-player)</sub>

- **Branching** — Open all feature and bug-fix pull requests against **`beta`**. Reserve **`beta` → `main`** exclusively for stable release promotions.
- **Commits & PRs** — Follow `type(scope): summary` in English for commit titles and write PR titles/descriptions in English covering the problem, final behavior, and actual validation performed. See the [commit](.codex/skills/commit/SKILL.md) and [pull-request](.codex/skills/pull-request/SKILL.md) skills.
- **Skill Mirror Sync** — Edit assistant skills in `.codex/skills` (source of truth), run `python scripts/build_support/sync_skills.py --sync`, and verify with `python scripts/build_support/sync_skills.py --check`.

| Area | Requirement |
|---|---|
| **Scope** | Keep each commit focused on a single cohesive logical change |
| **Architecture** | Respect unidirectional module boundaries and rules in [AGENTS.md](AGENTS.md) |
| **UI Accessibility & Testing** | Provide a stable `testTag` or `contentDescription` on every interactive Compose control |
| **Validation** | Run checks matching the affected scope and report actual results |
| **Documentation** | Keep `README.md` and `.github/docs/README.zh-CN.md` aligned when updating shared content |

---

## 📄 License

<sub>[↑ Top](#only-player)</sub>

Only Player is free and open-source software licensed under the **[GNU General Public License v3.0 (GPLv3)](LICENSE)**. Third-party libraries and components remain governed by their respective licenses.

---

## 🤝 Acknowledgements

<sub>[↑ Top](#only-player)</sub>

Only Player continues from **[Next Player](https://github.com/anilbeesetti/nextplayer)**. Sincere thanks to the original author and all upstream contributors, as well as the teams behind **Jetpack Media3**, **Jetpack Compose**, **Miuix**, and **nextlib** for their foundational work.

---

## 💜 Support the Project

<sub>[↑ Top](#only-player)</sub>

If Only Player makes watching videos better for you, consider supporting ongoing development and daily model usage costs on Afdian. Contributions are completely optional — every feature in Only Player remains free and open to everyone.

<div align="center">

<a href="https://github.com/KiritoXDone">
  <img src="https://avatars.githubusercontent.com/u/58523182?v=4&amp;s=192" width="88" height="88" alt="KiritoXDone">
</a>

**[KiritoXDone](https://github.com/KiritoXDone)**

[![Support on Afdian](https://img.shields.io/badge/Afdian-Support%20Only%20Player-946CE6?style=for-the-badge&logo=heart&logoColor=white)](https://afdian.com/a/KiritoXD)

</div>

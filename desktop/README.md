# Levyra Desktop

Levyra's shared desktop client for Windows, Linux and macOS, written in Kotlin with Compose Multiplatform.

It shares the Android project's YouTube extractor (`providers/youtube/extractor`), reuses the same localization catalog, and plays audio through libvlc.

## Features

- Music-first Home screen
- Guided first-run setup for language, display name, music preferences, and content country
- Complete Library with playlists, favorites, offline downloads, and listening history
- Persistent audio downloads with progress, cancellation, resume, retry, and deletion
- Automatic local-file playback whenever a track is already available offline
- YouTube Music search for songs, videos, albums, playlists, and artists, with suggestions and pagination
- Quick suggestions, artists, and moods localized according to the selected language and country
- Top 50 charts selectable by country flag and country name
- Synced lyrics from LRCLIB, with the current line highlighted during playback
- Queue with shuffle and repeat, plus automatic radio when the queue ends
- Next-track preloading that resolves the upcoming stream before the current track ends
- Android's default preference for matched JioSaavn 320 kbps audio, with bounded lookup and YouTube fallback
- Optional lossless playback through the active Tidal and Kuwo providers, including original FLAC downloads
- Editorial charts, Fresh Currents, genre collections, and a listening-based For You shelf
- Playback speed between 0.75x and 2x, applied to the current track and kept across sessions
- Sleep timer with presets or end-of-track mode, with the remaining time shown in the player
- System-wide media keys on Windows and macOS, so playback stays controllable from the tray or the background
- Full desktop player with a close action and direct offline-download control
- Separate resizable mini player that can stay always on top
- Single-instance protection: opening Levyra again brings the existing window to the foreground
- `levyra://` protocol support and direct opening of YouTube and YouTube Music links
- Automatic Windows update checks with SHA-256 verification
- Local crash reports that can be copied directly from the error dialog
- Artwork-derived accent color, light and dark themes, and Levyra's own title bar on Windows and macOS
- Official Levyra icon in the window, tray, sidebar, and installer

## First Launch

When no completed profile exists, Levyra displays the initial setup before opening Home:

1. choose the app language;
2. enter the display name used in the app;
3. select at least three music preferences;
4. choose the country used for content and Top 50 charts.

The profile is stored locally. Name, language, and country can be changed later in Settings, and the onboarding questionnaire can be reopened without deleting the Library, playlists, downloads, or listening history.

## Library

The Library item in the sidebar groups the app's four personal areas:

- local playlists;
- favorite tracks;
- offline downloads;
- listening history.

Each section displays its own count and allows users to play, add to the queue, add to a playlist, or manage content without returning to Home.

## Offline Downloads

The download action is available from every track-row menu and directly from the player. Downloads are stored in `%APPDATA%\Levyra\offline` and tracked in `downloads.json`.

The download engine:

- runs no more than two transfers at the same time;
- persists progress to disk;
- uses temporary `.part` files;
- resumes interrupted transfers through HTTP Range requests;
- finalizes files with an atomic move;
- supports cancellation, retry, and deletion;
- verifies at startup that completed files still exist;
- automatically prefers the local file during playback.

Incomplete downloads remain available for resuming after the app is closed or restarted. Completed files can be played without resolving the online stream again.

Matched high-quality downloads retain their original audio format and source quality. FLAC files are checked for valid STREAMINFO and matching duration before finalization. Tidal DASH downloads assemble the original FLAC frames using the Android exporter; an interrupted DASH assembly restarts, while progressive files resume from validated byte ranges. Expired sources are resolved again once before a failure is reported.

## Mini Player and Desktop Lifecycle

The mini player is a separate always-on-top window. It shares the main player's state in real time, remembers its position and size, and supports:

- play and pause;
- previous and next track;
- favorites;
- track progress;
- opening the main window;
- Space, Left Arrow, Right Arrow, and Esc shortcuts.

Levyra keeps only one active instance. A second launch does not initialize the Library, downloads, or player again. Instead, it sends a local request to the already-running instance and brings it to the foreground.

## Deep Links

On Windows, Levyra registers the user-level `levyra://` protocol without requiring administrator privileges. On macOS the installed app declares the protocol.

Examples:

```text
levyra://open?url=https%3A%2F%2Fmusic.youtube.com%2Fplaylist%3Flist%3D...
levyra://search?q=artist
levyra://watch?v=VIDEO_ID
```

Direct YouTube, YouTube Music, and `youtu.be` URLs are also accepted. When Levyra is already running, the link is forwarded to the existing instance.

## Windows Updates

Android, Windows, Linux, and macOS read `levyraVersionName` in the root `gradle.properties`. Each GitHub release tagged `v<version>` hosts the APK and Desktop packages.

Levyra checks shared release tags and recognizes legacy Desktop release tags. When a newer version is available, Levyra:

1. opens the same animated release screen as Android, adapted for a desktop window;
2. downloads the correct Windows MSI;
3. verifies the `.sha256` file published with the installer;
4. closes the app;
5. installs the new version over the existing installation;
6. reopens Levyra.

The stable `upgradeUuid` identifies every Windows version as the same installed application.

## Windows Package Manager

The WinGet package is `LUC4N3X.Levyra` and installs the MSI from the GitHub release. It isn't in `microsoft/winget-pkgs` until Microsoft accepts the first submission. The in-app updater keeps working for WinGet installs, because both use the same MSI and `upgradeUuid`.

The manifest templates are in `packaging/winget`. To build the manifest of a published release on Windows, run this from the repository root with PowerShell 7 and an authenticated `gh`

```powershell
./desktop/packaging/winget/winget.ps1 -Action Manifest -Version <version> -OutputDirectory manifest
winget validate --manifest manifest
```

The `WinGet Package` workflow checks once a day for a stable release that is missing from `microsoft/winget-pkgs`. It installs, upgrades and uninstalls that package on a clean Windows runner, then opens the update pull request. It skips prereleases, versions already published or submitted, and everything until the package exists there. A run started by hand also retries a version whose pull request was closed without merging. Submitting needs the `WINGET_TOKEN` repository secret, a classic GitHub token with the `public_repo` scope. Run the workflow by hand to get the tested manifest as an artifact.

Desktop releases are created with `--latest=false`, so the Android release remains the repository's Latest release.

## Languages

The desktop version compiles the same `l10n/app` translations used by the Android APK, plus `l10n/desktop` for the Windows and Linux only labels. All 47 selectable languages are supported:

- English
- Italiano
- Español
- Français
- Deutsch
- Português (Portugal)
- Nederlands
- Polski
- Română
- Ελληνικά
- Svenska
- Dansk
- Čeština
- Українська
- Русский
- Türkçe
- العربية
- 简体中文
- 日本語
- 한국어
- हिन्दी
- Bahasa Indonesia
- Tiếng Việt
- ไทย
- Filipino
- עברית
- Suomi
- Eesti
- Português (Brasil)
- 繁體中文
- Magyar
- Български
- Norsk bokmål
- Català
- বাংলা
- Қазақша
- Српски
- Shqip
- Hrvatski
- Slovenčina
- Bahasa Melayu
- فارسی
- اردو
- தமிழ்
- తెలుగు
- मराठी
- ગુજરાતી

Arabic, Hebrew, Persian, and Urdu enable RTL layout in both onboarding and the entire desktop interface. Traditional Chinese and Brazilian Portuguese retain their regional language tags.

## Requirements

| Component | Version |
|---|---|
| JDK | 21 (Temurin recommended) |
| Gradle | Included wrapper (9.6.1) |
| VLC | 64-bit 3.0.x, or a libvlc runtime bundled with the app |
| WiX Toolset | 3.14, required only to generate `.msi` and `.exe` packages |

The Desktop build is independent from Android. The `desktop/` directory has its own `settings.gradle.kts`, dependency catalog, and Gradle wrapper. The shared version is in the root `gradle.properties`.

## Project Structure

```text
desktop/
  core/      models, YouTube extractor, stream resolution, downloads, and persistence
  player/    audio-player abstraction, libvlc implementation, and playback queue
  app/       Compose UI, onboarding, Library, lifecycle, updates, and Windows packaging
  packaging/ icons and package checks for each platform
```

- `core` does not depend on Compose. It is pure Kotlin/JVM and contains testable application logic.
- `player` exposes `AudioPlayer` and `PlayerQueue`; `VlcAudioPlayer` is the only class that accesses native APIs.
- `app` connects everything through `AppContainer`, reuses the Android i18n catalog, and contains the desktop interface.

## Development

```bash
cd desktop
./gradlew run
./gradlew check
./gradlew assemble check
```

On Windows, use `gradlew.bat` instead of `./gradlew`.

## Windows Packages

```bash
cd desktop
./gradlew createReleaseDistributable
./gradlew packageReleaseMsi
./gradlew packageReleaseExe
```

Artifacts are generated in `app/build/compose/binaries/main-release/`. The workflow reads `levyraVersionName` from the root `gradle.properties`.

After the APK release succeeds and its published checksums are verified, the Windows and Linux workflows package the same commit and attach their downloads to the APK release. Windows includes the MSI, EXE, portable ZIP, and SHA-256 checksums. Linux includes the DEB, RPM, portable archive, Flatpak bundle, and SHA-256 checksums. Pull requests generate temporary workflow artifacts.

## VLC Runtime

When playback starts, Levyra looks for libvlc in this order:

1. the directory selected in Settings (`vlcDirectory`);
2. the `vlc` directory bundled with the application;
3. the `LEVYRA_VLC_PATH` and `VLC_HOME` environment variables;
4. standard installations under `Program Files\VideoLAN\VLC`.

To distribute Levyra without requiring users to install VLC, copy `libvlc.dll`, `libvlccore.dll`, and the `plugins` directory from a 64-bit VLC installation into `desktop/app/resources/windows-x64/vlc/` before packaging.

For online YouTube playback, the extractor still resolves the signed audio URL, but VLC reads it through a tokenized loopback session bound to `127.0.0.1`. The player bridge fetches the upstream stream in bounded byte ranges and forwards seek/range responses without buffering the whole track. Local files, offline downloads, and non-YouTube URLs bypass the bridge.

The YouTube resolver first uses the active Android VisionOS client identity and an anonymous visitor session, then falls back to LevyraExtractor. Bridge failures reach the playback controller even when VLC remains in a playing state with a stalled clock. Recovery preserves the current position and cannot replace a newer track or override a user pause.

High-quality matching, provider priority, validation, and provider implementations compile from the Android source tree. The Desktop build adapts the JVM transport, logging, mapping-storage boundary, and file URI handling, and adds targeted stream-cache eviction for URL refreshes without quarantining the accepted match. It does not modify APK sources. Source mappings currently persist only for the running Desktop session.

## Local YouTube Decoder

Some YouTube clients return URLs whose `n` or signature value must be transformed by YouTube's own player script. Levyra does this on the computer with the same analyzer and QuickJS-NG engine as Android, and uses the remote decoder when the local one is not ready, fails, or disagrees with it on the test values. New player scripts are prepared in the background, so starting a track never waits for them. The library is not committed: CI builds it, and without it the app runs and uses the remote decoder.

To build it on Windows, with CMake, MinGW-w64 and `JAVA_HOME` set to a JDK:

```bash
cmake -S providers/youtube/js-runtime/src/main/cpp -B desktop/build/levyrajs -G "MinGW Makefiles" -DCMAKE_BUILD_TYPE=Release
cmake --build desktop/build/levyrajs
cmake --install desktop/build/levyrajs --prefix desktop/app/resources/windows-x64
```

On Linux, drop the `-G` option and use `desktop/app/resources/linux-x64` as the prefix. CI builds the Linux library on Ubuntu 22.04 so it loads on glibc 2.35 and later. On macOS, drop `-G` too, add `-DCMAKE_OSX_DEPLOYMENT_TARGET=11.0`, and use `desktop/app/resources/macos-arm64` or `desktop/app/resources/macos-x64`.

## Local Data

Preferences, Library data, downloads, and artwork cache are stored in `%APPDATA%\Levyra` on Windows and `~/Library/Application Support/Levyra` on macOS:

| Path | Contents |
|---|---|
| `settings.json` | profile, onboarding, music preferences, audio settings, theme, language, country, and VLC path |
| `library.json` | favorites, local playlists, listening history, and recent searches |
| `downloads.json` | offline download queue, status, progress, and metadata |
| `offline/` | completed audio files and resumable temporary files |
| `updates/` | temporary installers, checksums, and update logs |
| `crash-reports/` | local crash reports |
| `session.json` | queue and position from the last session |
| `window.json` | main-window size and position |
| `cache/artwork` | on-disk artwork cache |

## Keyboard Shortcuts

| Key | Action |
|---|---|
| `Space` | play or pause |
| `Ctrl` + `→` / `←` | next or previous track in the main window |
| `→` / `←` | seek forward or backward by 5 seconds |
| `Ctrl` + `↑` / `↓` | volume up or down by 5 |
| `Ctrl` + `M` | mute or unmute |
| `Ctrl` + `Shift` + `M` | open or close the mini player |
| `Ctrl` + `S` | shuffle |
| `Ctrl` + `R` | repeat mode |
| `Ctrl` + `Q` | queue panel |
| `Ctrl` + `P` | Now Playing |
| `Ctrl` + `F` or `Ctrl` + `K` | Search |
| `→` | next track in the mini player |
| `←` | previous track in the mini player |
| `Esc` | close the mini player |

The hardware media keys (play/pause, next, previous, stop) are registered system wide on Windows while `globalMediaKeys` is enabled, so playback stays controllable when Levyra is in the tray or behind another window. Windows assigns each media key to a single process: if another player already owns them, Levyra keeps working with its in-window shortcuts. On macOS the same setting also fills Now Playing in Control Center.

On macOS `⌘` works in place of `Ctrl`, except with `M` and `Q`, which macOS keeps for itself.

The complete list is also shown in Settings, under the keyboard shortcuts section.

## Technical References

The Desktop lifecycle hardening used the GPL-3.0 SimpMusic project as an architectural reference, especially for single-instance handling, the mini player, crash handling, deep links, and desktop packaging patterns. Levyra's implementation was rewritten and adapted to its own state model, libvlc player, and persistence system.

## Design Constraints

The interface preserves the official Levyra icon, localized onboarding, country menus with real flags and native country names, RTL layout for Arabic, Hebrew, Persian, and Urdu, the integrated Library, and a closable player.

It does not introduce manual country-code fields. Every string shared with the Android APK keeps coming from the shared localization catalog; the Desktop module only owns the labels for features that exist on Windows alone (sleep timer, playback speed, global media keys, keyboard shortcuts), so no shared text can drift between the two clients.

## Linux packages

Linux x64 uses the same application, UI, translations and playback owners as Windows.
Build on Linux with JDK 21, libVLC and the DEB/RPM packaging tools:

```bash
sudo apt install libvlc5 vlc-plugin-base rpm fakeroot
cd desktop
./gradlew assemble check
./gradlew createReleaseDistributable packageReleaseDeb packageReleaseRpm
cd ..
python3 desktop/packaging/linux/prepare_assets.py
```

The DEB and RPM declare libVLC and codec-plugin dependencies. On Fedora,
`sudo dnf install ./LEVYRA-Linux-*-x64.rpm` pulls VLC from the official repositories.
Portable users must install VLC from their distribution before starting Levyra. Install the DEB with
`sudo apt install ./desktop/build/linux-assets/LEVYRA-Linux-*-x64.deb`.
Portable archives include Java; extract and run `Levyra/bin/Levyra`.
All three packages and SHA-256 sidecars are uploaded by `desktop-linux.yml`.
This workflow builds artifacts and does not publish a release.

Linux data lives in `$XDG_DATA_HOME/Levyra`, defaulting to
`~/.local/share/Levyra`. Copying an existing library preserves its schema;
local-file and offline paths must refer to files on the Linux machine.
MPRIS exposes the same playback session to desktop media controls, including
metadata, volume, speed, shuffle, repeat, seek, pause, skip, raise and quit.
It is unavailable when the graphical session has no D-Bus session bus.
The `levyra://` handler is registered per user on first packaged launch.
The app exits normally on close when the desktop has no supported system tray.
GNOME may require a tray extension for background tray controls.

Update checks select the distribution's DEB or RPM and only
shared `v<version>` releases or legacy Linux tags, verify SHA-256, then open the verified file
in the system package manager. They never start a Windows installer on Linux.
Other distributions use the portable archive and manual updates.
Flatpak builds skip the in-app update check.

### Flatpak

The Flatpak bundle runs the same portable image on the `org.freedesktop.Platform`
26.08 runtime. It ships its own libVLC 3.0, FFmpeg and Matroska libraries, so it
does not need a system VLC. Build it on Linux after `prepare_assets.py` has written
the portable archive:

```bash
python3 desktop/packaging/linux/flatpak/stage.py
flatpak-builder --user --install-deps-from=flathub --force-clean \
  --repo=desktop/build/flatpak/repo desktop/build/flatpak/build \
  desktop/packaging/linux/flatpak/io.github.LUC4N3X.Levyra.yml
```

Install a release bundle with `flatpak install --user ./LEVYRA-Linux-*-x64.flatpak`.
To update, install the next release bundle the same way.
The Flatpak uses the same data folder as DEB and RPM installs,
`~/.local/share/Levyra`, so switching between them keeps the library, downloads and
settings. The single-instance lock lives there too, so only one of them runs at a time.
The sandbox can read and write the Music and Downloads folders. Music on another
drive needs one extra permission, for example
`flatpak override --user --filesystem=/media io.github.LUC4N3X.Levyra`.
Browser sign-in import reads supported browser profiles, including Flatpak browsers,
through read-only permissions declared in the manifest.
CI installs the bundle and repeats the MPRIS playback, second-launch and relaunch
checks inside the sandbox.

The Linux CI runs native libVLC tests and rendered UI previews, installs the real
DEB on Ubuntu and the real RPM in a Fedora container, and checks each installed app
through MPRIS: local WAV playback, seek, pause/resume, track switching, second launch,
exit and reopening. Real GNOME/KDE Wayland, tray extensions and hardware media keys
still need desktop-session acceptance checks.

## macOS packages

macOS uses the same application, UI, translations and playback owners as Windows
and Linux. The package is experimental: `desktop-macos.yml` builds it, but it is not
attached to releases yet. Each Mac architecture needs its own build, made on that
architecture with JDK 21:

```bash
brew install --cask vlc
cd desktop
./gradlew assemble check
./gradlew packageReleaseDmg
```

Releases include the DMGs from 3.3.0 on. Download the `arm64` DMG for Apple silicon and the `x64` DMG for Intel, then drag
Levyra to Applications. Install [VLC](https://www.videolan.org/vlc/download-macosx.html)
for the same architecture in `/Applications`. The app is not notarized, so the first
launch needs System Settings, Privacy & Security, Open Anyway.

Data lives in `~/Library/Application Support/Levyra`. The Dock icon reopens a window
closed to the menu bar, and quitting from the menu saves the session first.

Linked accounts are encrypted with a key kept in the Keychain. If the Keychain is not
available, the key goes in that same folder, readable only by your user, so leave the
folder out of backups you share.

Install only the DMGs in Releases. Pull request runs build DMGs too, but only for testing.

Browser sign-in import reads Firefox, LibreWolf and the Chromium browsers. For Chromium
browsers macOS asks for your approval before it hands over their Keychain password.
In-app updates check the SHA-256, replace the app and reopen it. When the app is in a
folder it cannot write to, the DMG opens instead. If the Mac shuts down during an update and
Levyra is missing from Applications, rename `Levyra.app.previous` there to
`Levyra.app`, or install the DMG again.

CI installs the DMG on Apple silicon and Intel runners, plays a local WAV, moves, zooms
and reopens the window, opens a `levyra://` link, pauses and resumes with the play
key, quits through the macOS quit event, starts the app again and runs the updater on
the installed copy.

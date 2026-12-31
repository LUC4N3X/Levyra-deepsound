# Getting Started

Levyra is available for Android, Windows, and Linux.

## Android

1. Open the [latest Levyra release](https://github.com/LUC4N3X/Levyra-deepsound/releases/latest).
2. Download the Android APK file.
3. Open the downloaded file on your device.
4. Allow installation from your browser or file manager if prompted.
5. Follow the system prompts to complete installation and open Levyra.

!!! tip "Updating"
    You can install updates directly over your current version without uninstalling first. Your local library and settings are preserved.

Levyra is also available through the alternative Android repositories listed on the project homepage.

## Windows

1. Open the [latest Levyra release](https://github.com/LUC4N3X/Levyra-deepsound/releases/latest).
2. Download the Windows MSI or EXE installer, or the portable ZIP archive.
3. Run the installer or extract the archive to your preferred folder.
4. Launch Levyra.

Playback on Windows needs the 64-bit [VLC](https://www.videolan.org/vlc/) 3.0, so install it first if you don't have it.

### Windows Package Manager

Levyra isn't in the Windows Package Manager community repository yet. Once Microsoft accepts the package, you can install it together with VLC and update it from a terminal.

```powershell
winget install --id LUC4N3X.Levyra --exact
winget upgrade --id LUC4N3X.Levyra --exact
```

## Linux

1. Open the [latest Levyra release](https://github.com/LUC4N3X/Levyra-deepsound/releases/latest).
2. Download the package for your distribution:
   - Ubuntu and Debian (x64): install the DEB with `sudo apt install ./LEVYRA-Linux-*-x64.deb`.
   - Fedora and RPM-based distributions (x64): install the RPM with `sudo dnf install ./LEVYRA-Linux-*-x64.rpm`, which also installs VLC.
   - Any Linux desktop with Flatpak (x64): install the bundle with `flatpak install --user ./LEVYRA-Linux-*-x64.flatpak`.
   - Other Linux desktops (x64): install VLC, extract the portable `tar.gz` archive, and run `Levyra/bin/Levyra`.

## macOS

macOS packages start with the release after 3.2.13.

1. Install [VLC](https://www.videolan.org/vlc/download-macosx.html) in Applications.
2. Open the [latest Levyra release](https://github.com/LUC4N3X/Levyra-deepsound/releases/latest) and download the `arm64` DMG for Apple silicon or the `x64` DMG for Intel.
3. Drag Levyra to Applications.
4. Launch Levyra. The first time, allow it in System Settings > Privacy & Security > Open Anyway.

Choose your platform's download on the release page for that version.

## First launch

Right after installing, you can:

- Search for tracks, albums, and artists.
- Browse curated charts and personalized discovery feeds.
- Create and organize local playlists.
- Start radio stations based on songs or artists you like.
- Control playback with gapless audio, equalizer presets, and synced lyrics.
- Adjust playback settings, audio quality preferences, and privacy options.

## Updates

If you downloaded Levyra directly from GitHub, you can use the built-in update check in settings. If you installed through an app store or custom repository, updates are managed by that platform.

[Download the latest release](https://github.com/LUC4N3X/Levyra-deepsound/releases/latest){ .md-button .md-button--primary }

## Need help?

Check [FAQ & Troubleshooting](troubleshooting.md) for quick answers. If you run into a bug that has not been reported yet, open an issue on [GitHub Issues](https://github.com/LUC4N3X/Levyra-deepsound/issues).

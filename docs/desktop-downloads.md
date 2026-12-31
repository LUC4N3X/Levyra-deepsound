# Download Levyra Desktop

Windows, Linux and macOS run the same Desktop app: the same interface, 47 languages,
preferred 320 kbps audio, optional FLAC, library, downloads, lyrics, and queue.

Android, Windows, Linux, and macOS downloads publish together under the shared `v<version>`
release tag on [GitHub Releases](https://github.com/LUC4N3X/Levyra-deepsound/releases/latest).

| System | Download | Installation |
|---|---|---|
| Windows 11 / 10, x64 | [Latest release](https://github.com/LUC4N3X/Levyra-deepsound/releases/latest) | MSI or EXE installer; ZIP for portable use |
| Ubuntu / Debian, x64 | [Latest release](https://github.com/LUC4N3X/Levyra-deepsound/releases/latest) | Download the DEB asset and install with `sudo apt install ./LEVYRA-Linux-*-x64.deb` |
| Fedora / RPM-based Linux, x64 | [Latest release](https://github.com/LUC4N3X/Levyra-deepsound/releases/latest) | Download the RPM asset and install with `sudo dnf install ./LEVYRA-Linux-*-x64.rpm`; VLC comes from the Fedora repositories |
| Any Linux desktop with Flatpak, x64 | [Latest release](https://github.com/LUC4N3X/Levyra-deepsound/releases/latest) | Download the `.flatpak` asset and install with `flatpak install --user ./LEVYRA-Linux-*-x64.flatpak` |
| Other Linux desktops, x64 | [Latest release](https://github.com/LUC4N3X/Levyra-deepsound/releases/latest) | Install VLC, extract the `tar.gz` archive, then run `Levyra/bin/Levyra` |
| macOS 11 or later, Apple silicon and Intel | [Latest release](https://github.com/LUC4N3X/Levyra-deepsound/releases/latest), after 3.2.13 | Install VLC, download the `arm64` DMG for Apple silicon or the `x64` DMG for Intel, and drag Levyra to Applications. On first launch, allow it in System Settings > Privacy & Security > Open Anyway |

Each package includes a SHA-256 sidecar. The portable builds include their Java
runtime and require system libVLC. The Flatpak bundle includes libVLC. Linux desktop media controls use MPRIS/D-Bus;
tray availability depends on the desktop environment. Without a supported tray,
closing the window exits the app rather than leaving an inaccessible window.

A Windows Package Manager (WinGet) package is being prepared. Once Microsoft accepts it into the community repository,
`winget install --id LUC4N3X.Levyra --exact` will install Levyra and VLC.

See [Desktop setup and build instructions](../desktop/README.md) for details.

The download badge shows the Windows logo alongside [Tux](https://commons.wikimedia.org/wiki/File:Tux.png), the Linux mascot created by Larry Ewing with The GIMP.

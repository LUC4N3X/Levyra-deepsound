# Privacy & Data

Levyra is built on local-first principles: your listening habits belong on your device, network access is direct and transparent, and optional integrations remain strictly optional.

## Core principles

- No mandatory accounts. You never need to sign up to use the app.
- No advertising profiles or behavioral tracking.
- No remote telemetry or analytics collection.
- Listening history, play counts, and statistics are stored locally on your device.
- All library data, playlists, and settings can be exported as a portable backup.
- Third-party integrations (like scrobbling or song recognition) only run when you explicitly use them.

## Local storage

Levyra saves data locally on your device to enable offline playback and manage your library:

- Playlists, favorite tracks, and followed artists
- Listening history, play counts, and listening analytics
- Active and saved queue state
- Downloaded audio files and cache directories
- User preferences and audio settings
- Locally stored song recognition history
- Backup archives created with Levyra Vault

This data remains stored on your device and is never uploaded to Levyra servers.

## Network requests

Levyra connects to external services only when necessary to perform features you trigger:

- Streaming audio and metadata endpoints (such as YouTube Music infrastructure)
- Lyric databases such as LRCLIB
- Public metadata and album artwork providers
- SponsorBlock servers for crowd-sourced segment skipping
- GitHub API endpoints for version checks and release assets
- Optional scrobbling endpoints (Last.fm or ListenBrainz) if configured by you

When contacting these third-party services, standard HTTP request metadata (such as your IP address and User-Agent) is transmitted to the respective providers according to their own privacy policies.

The Android app lets you set a proxy or DNS in its settings.

## Windows, Linux and macOS desktop

### Data on your computer

The desktop app keeps its data in `%APPDATA%\Levyra` on Windows, `~/.local/share/Levyra` or `$XDG_DATA_HOME/Levyra` on Linux, and `~/Library/Application Support/Levyra` on macOS. That folder holds your settings, favorites, playlists, listening history, queue, offline downloads, caches and crash reports. Crash reports stay in that folder and Levyra doesn't send them anywhere. Updating or uninstalling the app doesn't delete it, so delete the folder yourself if you want the data gone.

### Optional YouTube Music sign-in

You don't need an account. If you choose to sign in, you can link the account from the Android app over your local network or import the YouTube sign-in cookies from a browser on the same computer. Levyra reads browser cookies only when you start the import. It stores the session encrypted (with Windows DPAPI on Windows), uses it with YouTube only and removes it when you sign out. Playlist sync then reads and changes playlists in your YouTube Music account.

### Services the desktop app contacts

Each service receives your IP address, the request headers and the data listed here.

| Service | When | What it receives |
| --- | --- | --- |
| YouTube and YouTube Music | Search, browsing, playback and downloads | Your searches, the items you open and play, and your session if you signed in |
| JioSaavn and independent third-party audio providers | High-quality audio (320 kbps by default, FLAC if you choose it), or a track that doesn't play from its usual source | Track details such as title, artist, album and duration |
| Apple Music and iTunes, with a developer token from `am-mint.binimum.org` | Artwork, charts and motion artwork | Artist, album and track names |
| LRCLIB | Lyrics | Track title, artist, album and duration |
| SponsorBlock | Segment skipping, on by default | A short prefix of a hash of the video ID |
| `api.pipepipe.dev` | At app start, when YouTube changes its player, and during YouTube playback | The identifier of YouTube's player and the stream values to decode |
| Wikipedia and Wikidata | Artist biographies | The artist name |
| MusicBrainz | Discovery by city or decade | The city or decade you browse |
| Spotify | Monthly listeners on artist pages | The artist name |
| Amazon Music | Editorial playlists | Your region, your time zone and the playlist requested |
| Deezer, Qobuz, Tidal and fanart.tv | Artist pictures in Home | The artist being shown |
| Image servers of the services above | Covers and artist pictures | The address of the picture |
| radio-browser.info and radio stations | Radio | Your search and the station you play |
| Music news sites | News feeds | The feed request |
| GitHub | Update checks, downloads and editorial content | The app version during update checks |
| Levyra's donation goal service on Cloudflare | While the donation goal is on screen | Only the request itself |

Importing a Spotify library reads the export file you pick on your computer, then searches YouTube Music for those tracks. Relay links the desktop app with other devices on your local network. It starts the first time you open its panel, and from then on it runs whenever Levyra does. While it is set to visible, other devices on the network can find your computer. A device you have paired and trusted can control playback, move the listening session, and read your queue, playback state, local library and favorites, including local cover art.

## Android permissions

Levyra requests only the permissions required for core audio functionality:

| Area | Permissions | Purpose |
| --- | --- | --- |
| Network | `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` | Streaming music, fetching lyrics, and checking updates |
| Playback | Foreground media service, `WAKE_LOCK` | Keeping playback running smoothly with screen turned off |
| Notifications | `POST_NOTIFICATIONS`, `POST_PROMOTED_NOTIFICATIONS` | Displaying media controls in the Android notification shade and Android 16 Live Updates for playback and downloads |
| Local files | `READ_MEDIA_AUDIO` (or storage access on older Android) | Reading and organizing local music files stored on device |
| Song recognition | `RECORD_AUDIO`, microphone foreground service | Listening for audio snippets during music identification |
| Floating player | `SYSTEM_ALERT_WINDOW` | Showing the optional floating player over other apps. Off by default and granted by hand in the Android settings |
| Internal capture | MediaProjection foreground service | Capturing internal audio on supported Android releases |
| Background tasks | Data-sync foreground service | Completing background downloads and offline sync |
| Updates | `REQUEST_INSTALL_PACKAGES` | Installing APK updates directly for standalone builds |

All permissions requiring user consent are requested at runtime only when the corresponding feature is used.

## Song recognition

Using the microphone for song recognition is entirely optional and only runs when you press the identify button. Audio recorded during recognition is processed solely for fingerprinting and is not stored permanently or shared for other purposes.

## Exported media

Tracks downloaded through Levyra are standard audio files (such as M4A or optional FLAC) saved to your device storage. Uninstalling the app does not delete your exported media files from public storage directories.

## Open source transparency

The complete source code and permission manifest are open for inspection in [AndroidManifest.xml](https://github.com/LUC4N3X/Levyra-deepsound/blob/main/app/src/main/AndroidManifest.xml).

An [Apptizo scan](https://apptizo.com/app/levyra/) of the F-Droid build found no third-party tracker SDKs. The Levyra 2.5.10 APK had [0/68 detections on VirusTotal](https://www.virustotal.com/gui/file/f4508db409560441ab1779ff00546ba709520cea567fa769c17e783372487cd9?nocache=1). These results concern the builds scanned, not every release.

For additional legal and licensing details, see [LEGAL.md](https://github.com/LUC4N3X/Levyra-deepsound/blob/main/docs/legal/LEGAL.md).

!!! warning "Security reports"
    Never post API keys, credentials, or private sensitive data in public GitHub issues or discussions.

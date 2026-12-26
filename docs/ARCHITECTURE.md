# Levyra Architecture

- **Shared version:** `levyraVersionName` in root `gradle.properties`, currently `3.2.13`
- **Platforms:** Android 8.0+ in `app/`, and Windows x64, Linux x64 and macOS in `desktop/`
- **Core stack:** Kotlin, Jetpack Compose, Compose Multiplatform, AndroidX Media3, libVLC, Room, DataStore, WorkManager, OkHttp, Coil

---

## 1. Architectural goals

Levyra is built around five engineering rules:

1. User-triggered playback starts through the lowest-latency valid path.
2. Fallback systems stay off the common path until needed.
3. Startup and scrolling stay smooth on low-RAM phones and older hardware.
4. Network, database, disk, decoding and metadata work run off the UI thread.
5. Compose state stays immutable, deduplicated and projected per screen so unrelated updates do not trigger broad recomposition.

Those rules split runtime work into two priority tiers:

```text
Critical path
├── track tap
├── local file or stream cache lookup
├── active in-flight request join
├── LevyraExtractor and Android VR race
├── MediaItem or libVLC media preparation
└── audible playback start

Secondary path
├── Home refresh
├── chart enrichment
├── artwork persistence
├── Release Radar
├── diagnostics
└── speculative warm-up
```

Secondary work yields, shrinks or waits whenever the critical path or user scrolling needs resources.

---

## 2. High-level topology

```mermaid
graph TD
    subgraph Android["Android client (:app)"]
        ACT["MainActivity"] --> APP["LevyraApplication"]
        ACT --> COMPOSE["Jetpack Compose UI"]
        COMPOSE --> SCREENVM["Screen ViewModels"]
        SCREENVM --> ROOTVM["LevyraViewModel"]
        ROOTVM --> DATA["Repositories and Room / DataStore"]
        ROOTVM --> PLAYERCTRL["Player controller"]
        ROOTVM --> JOBS["WorkManager jobs"]
        PLAYERCTRL --> RESOLVER["PlaybackResolver"]
        PLAYERCTRL --> MEDIA3["PlaybackService and Media3"]
        MEDIA3 --> AUDIO["Normalization and EQ processors"]
        JOBS --> DOWNLOAD["OfflineAudioExporter"]
    end

    subgraph Desktop["Desktop client (desktop/)"]
        DMAIN["Main and DesktopInstanceManager"] --> DUI["Compose Multiplatform UI"]
        DUI --> DMODEL["LevyraAppModel and controllers"]
        DMODEL --> DCORE["desktop:core stores and StreamResolver"]
        DMODEL --> DVLC["desktop:player (libVLC)"]
    end

    subgraph Shared["Shared JVM modules"]
        EXTRACTOR["providers/youtube/extractor"]
        NEXUS["modules/nexus"]
        EXTCORE["levyra-extraction"]
    end

    RESOLVER --> EXTRACTOR
    RESOLVER --> EXTCORE
    ROOTVM --> NEXUS
    DCORE --> EXTRACTOR
```

---

## 3. Android application and UI layer

### 3.1 Bootstrap and Now Playing focus

`LevyraApplication` holds process-wide singletons such as the shared Coil `ImageLoader` and startup metrics. `MainActivity` sets up the Android window, loads the active theme and skin, mounts the Compose tree and bridges system intents and lifecycle events.

`PlayerFocus` sits at the shared `LevyraNowPlaying` entry point ahead of skin-specific scenes. Its saved preference changes layout presentation only, while transport controls, seeking, native video and queue mutations stay with their standard owners.

### 3.2 Compose state projections

State flows in one direction:

```text
User input
→ ViewModel intent
→ repository, store or player call
→ immutable state snapshot
→ screen-specific projection
→ Compose rendering
```

Screen ViewModels project only the slices each screen reads. The Home projection excludes playback position ticks and exposes progress through `HomePlaybackProgress`, so only the progress bar recomposes on each tick.

### 3.3 Stable lazy-list keys

Lazy lists and grids bind stable domain IDs wherever available:

```text
Track       videoId
Album       browseId
Artist      channelId or browseId
Playlist    playlistId
```

Because remote Home shelves do not always carry a unique shelf ID, section keys combine normalized content identity with a positional fallback. The content hash keeps keys deterministic across refreshes, and the index avoids collisions when two shelves share a title and leading tracks.

---

## 4. Home startup and editorial feeds

### 4.1 Snapshot-first rendering and shimmer rules

On a cold start, Home restores its saved local snapshot before hitting the network:

```text
Cold process start
├── load Home snapshot
├── load local history and preferences
├── resolve persistent artwork paths
├── publish usable local content
└── start remote refresh
```

Cached content counts as real content. `HomeLoadingPolicy` allows shimmer placeholders only when a section has no usable items and an active network request:

```text
Usable content exists
→ keep content visible and suppress shimmer

No usable content and request is active
→ show section shimmer

No usable content and no request is active
→ hide section or show empty state
```

### 4.2 Scroll interaction gate

`HomeInteractionGate` protects frame pacing during scrolling. It stores scroll state and the last interaction timestamp together inside one `AtomicReference`:

```text
InteractionState
├── scrolling
└── lastInteractionMs
```

Compare-and-set updates both fields atomically so background coroutines never read a fresh scroll flag paired with a stale timestamp. Secondary background jobs call `awaitIdle()`, which suspends until scrolling stops and the device's idle window expires.

### 4.3 Device-tier startup budgets

`HomeStartupWorkPolicy` picks one of three budgets based on RAM and power state:

| Profile | Idle window | Priority artwork | Enrichment concurrency | Chart warm-up |
|:---|---:|---:|---:|---:|
| Standard | 420 ms | 6 | 2 | 2 |
| Power constrained | 600 ms | 3 | 1 | 1 |
| Low RAM | 700 ms | 2 | 1 | 0 |

The selected plan also caps refreshed artwork count, disk writes, chart enrichment, Release Radar artist count and releases per artist.

`StartupPlaybackWarmPolicy` runs on its own schedule outside the Home scroll gate:

| Profile | Delay | Track count | Concurrency |
|:---|---:|---:|---:|
| Standard | 100 ms | 3 | 1-2 |
| Power constrained | 140 ms | 1 | 1 |
| Low RAM | 180 ms | 1 | 1 |

Direct user taps never wait on warm-up tasks.

### 4.4 Apple Music Style editorial shelves

When the user selects the Apple Music Style skin, Home renders `AppleMusicHomeContent` and populates editorial shelves from the public `music.apple.com/<country>/new` and `/new/top-charts` web pages:

```text
AppleMusicEditorialViewModel.load(country, language)
├── AppleMusicEditorialRepository: memory and disk cache, 6 h fresh and 7 days stale
├── one in-flight request per page, HTTP 429 backoff, 6 MiB response cap
├── every request and redirect hop pinned to https://music.apple.com
└── AppleCatalogPageParser extracts serialized-server-data JSON
```

The request uses Levyra's selected chart country and app language without Apple API keys, tokens, cookies or accounts. Song entries map to `chart-apple-*` tracks without stream URLs and resolve through `PlaybackResolver` on play. Albums open via `AlbumHit` search, and public playlists including Top 100 and city charts load into the Apple-style collection view. Levyra shelves such as My Soundtrack, Your Orbit, Quick Picks, albums, artists, collections and Top 50 interleave with the editorial shelves and still render if the Apple page fetch fails.

---

## 5. Artwork pipeline

### 5.1 Single Coil loader and cache hierarchy

One process-wide Coil `ImageLoader` serves the entire Android app to avoid split memory and disk caches:

```text
Persistent local artwork
→ Coil memory cache
→ Coil disk cache
→ remote URL
```

Startup-critical covers live in dedicated persistent files outside the disposable HTTP image cache.

### 5.2 Memory budget and rendering stability

`ArtworkMemoryCachePolicy` sizes the bitmap cache from the Android memory class, large-memory class, low-RAM flag and maximum heap:

```text
Minimum       24 MB
Maximum      112 MB
Heap ceiling  25%
```

Persistent local files draw immediately without crossfade flashes, and visible covers stay on screen while background refreshes run. `LevyraArtworkStartupMetrics` tracks first-cover latency, unique requests, persistent hits, remote fetches, failures, placeholder regressions and shimmer-over-content bugs, and writes its report on `Dispatchers.IO` to `files/diagnostics/artwork-startup-metrics.json`.

---

## 6. Playback resolution and high-quality audio

Android builds offer the optional [PureDirect output](PUREDIRECT.md): USB Direct when native audio is bundled, and Native Direct for wired outputs on every Android build. PlaybackService keeps ownership of Media3, the queue, and MediaSession. A dedicated PCM sink hands decoded audio to the selected route, the USB transport or a dedicated `AudioTrack`, and otherwise delegates to the standard sink.

### 6.1 `PlaybackResolver` entry and deduplication

`PlaybackResolver` turns a `Track` into a verified playable stream. Song and native-video requests follow the server-driven compatibility policy's allowlist, reordered locally by recent strategy health:

```text
resolve(track)
├── check local or offline file when allowed by the strategy
├── join any matching in-flight Deferred
├── read the last-known-good compatibility policy
├── sort allowed strategies by local health
└── run the first healthy strategy
```

Concurrent callers asking for the same media key share one `Deferred`. Map insertion is race-safe: if a newly created lazy `Deferred` loses `putIfAbsent`, the loser cancels before awaiting the winner so an unstarted child job never pins the parent `coroutineScope`.

The default song policy prefers Reel audio-only streams ahead of Reel muxed streams, cached URLs, direct resolution and search fallback.

### 6.2 InnerTube client order and health

The standard InnerTube client chain runs in this order:

```text
Android VR (ANDROID_VR 1.65.10, priority 0, immediate start)
→ Android Music
→ Android
→ iOS
→ Web Remix with PO Token
→ Web with PO Token
→ embedded fallback
```

Dynamic client-health scoring tracks successes, consecutive failures, average latency, temporary blocks and last update timestamps per client. Health scoring can delay degraded fallback clients, but `ANDROID_VR` stays first on the standard InnerTube path.

At the strategy layer, repeated failures trip a temporary circuit breaker, while hard rejections like `403`, `410`, `429`, `LOGIN_REQUIRED` or signature and PO-Token errors quarantine that strategy right away. Open circuits stay available as last-resort fallbacks and move to half-open after cooldown. Each URL handed to Media3 stays linked in memory to the strategy that produced it, so a downstream playback error penalizes the right source.

When every normal hedged audio client reports no playable stream, one cooling-down policy-allowed client can run a single reduced-quality recovery attempt through an atomic permit. Network, HTTP, restriction, decoder and ambiguous verification errors skip recovery. See [EXTRACTOR_RELIABILITY.md](EXTRACTOR_RELIABILITY.md) for protocol boundaries and UMP allocation measurements.

### 6.3 Server-driven compatibility policy

`PlaybackCompatibilityPolicyStore` fetches a bounded JSON policy from the Levyra repository with short timeouts, ETag caching, redirects disabled, monotonic revision checks and a bundled fallback. Unknown strategy names are ignored. The JSON can adjust strategy order, client version overrides, expiry and supported Android version codes, and cannot supply executable code or custom URLs. Expired, malformed or downgraded payloads leave the current working policy in place, and playback rejections trigger an off-path refresh without slowing down tap-to-play.

### 6.4 Multi-source player configuration sync

`scripts/sync_player_configs.py` builds the player configuration assets in `app/src/main/assets/` from two independent upstream registries: ZemerTeam's `zemer-cipher` as primary and MetrolistGroup's `faraday` as secondary. Payloads pass size caps, schema checks and normalization before comparison.

Entries are grouped by logical player identity across primary hashes and aliases. Selection prefers two-source agreement, then the primary registry, then the existing last-known-good asset, and uses a secondary-only candidate only when the primary source is down. Conflicts and bare timestamp bumps never overwrite a working config, and assets update atomically alongside `app/src/main/assets/player_configs.meta.json` only after passing the Android decoder's own validation rules. At runtime, the CI-verified repository mirror holds `VERIFIED` trust, while direct Zemer and Faraday fetches sit in a separate `PROVISIONAL` cache that never overwrites last-known-good state.

### 6.5 Protected URL pipeline and `levyra-extraction`

Streams carrying `signatureCipher`, `s` or `n` run through:

```text
Base URL
→ signature decipher
→ n parameter transform
→ streaming PO Token attachment
→ final playable URL
```

Candidates are ranked before JavaScript runs, so only the chosen format pays the transform cost.

`providers/youtube/player-analysis/` houses pure Kotlin/JVM player script analysis and tiered audio hedging with zero Android, NewPipe, HTTP or JS-engine dependencies, and runs standalone via `./gradlew -p providers/youtube/player-analysis test`. `YoutubePlayerAnalyzer` caps input at 6,000,000 UTF-16 code units and returns up to six ranked candidate pairs that Android's `YoutubePlayerJsAnalyzer` maps when no synced registry entry matches. `YoutubeLocalDecoder` keeps off-main-thread JS execution, caching and runtime verification.

`YoutubePlayerCipher.kt` holds the candidate mapping, export injection and QuickJS self-test that Android and desktop both compile. On Windows, Linux and macOS, `LocalStreamDecoder` in `desktop/core` downloads the current player script, analyzes it, checks it with the shared probes and keeps the working script in `cache/player`. It refreshes every hour in the background while the previous player keeps answering, and it uses a player only if its probe results match the remote decoder, or if the remote cannot be reached and never rejected that player. It has no config registry and no WebView. When it cannot decode a value, `YoutubeApiDecoder` falls back to the remote decoder.

`AudioStreamResolver` runs up to 32 normal attempts across 32 tiers plus one recovery pass, and cancels and joins losing branches before returning. Outside Low quality and video mode, Android ranks direct audio-only streams by itag preference, rejects SABR audio streams that fail with `403` without a PO Token, and applies a 900 ms quality grace window so a fast low-bitrate response does not beat an in-flight direct Opus stream. See [providers/youtube/player-analysis/README.md](../providers/youtube/player-analysis/README.md).

### 6.6 High-quality 320 kbps and lossless FLAC matching

`data/hqaudio/` resolves optional higher-bitrate audio streams without altering queue identity, synced lyrics or listening history:

- `HighQualityAudioResolver` and `HighQualityProviderLane` run bounded lookups with per-provider circuit breaking in `ProviderCircuitBreaker`, track quarantine and persistent match caching in `HighQualityMappingStore`.
- `AlternativeTrackMatcher` checks title, primary and featured performers, remix and live markers, album metadata and duration before accepting a candidate.
- `JioSaavnAudioProvider` resolves up to 320 kbps MP4 and M4A streams, decrypts media URLs and verifies container headers and measured bitrate through `ProviderStreamValidator`. A scheduled CI monitor in `providers/jiosaavn/sync/` probes live JioSaavn endpoints for schema drift.
- Optional lossless providers `MonochromeAudioProvider`, `ArcodAudioProvider`, `TidalAudioProvider` and `KuwoAudioProvider` resolve FLAC streams from independent third-party websites without bundled user credentials and validate `FlacStreamInfo` headers, bit depth, sample rate and duration before playback or saving. When no candidate passes verification within the timeout budget, playback falls back to the standard source.

---

## 7. YouTube playback security

### 7.1 Guest session rotation

The guest session manager tracks `visitorData`, session generation and update/rotation timestamps. It rotates sessions on rejected PO Tokens, explicit bot challenges, unexpected `LOGIN_REQUIRED` errors, repeated eligible `403` responses, `410` or `429` responses and automated-traffic warnings. Geographic blocks do not rotate the session, and a cooldown prevents rotation loops.

### 7.2 BotGuard and PO Tokens

Levyra mints two token scopes in an isolated WebView runtime:

```text
Player PO Token (per videoId)
→ serviceIntegrityDimensions.poToken

Streaming / GVS PO Token (per guest session)
→ final URL pot query parameter
```

One WebView runtime is shared across the process inside a generator-owned scope, so a cancelled prefetch or losing race branch never tears down a build another request is waiting on:

- Idle startup warms the runtime once when allowed by the device RAM and power profile, keeping main-thread WebView creation off the tap path.
- Profiles marked `requiresPoToken` fail fast instead of sending token-less requests that would trip a bot gate and invalidate the session mid-build.
- Concurrent profiles join the same in-flight runtime build and per-video token mint.
- Expiring integrity tokens refresh in the background while the active runtime keeps serving.
- Repeated WebView build failures back off exponentially from 2 s to 60 s so playback fails over to token-free clients right away.

Tokens are cached with expiry margins, cleared on session rotation and redacted in logs.

---

## 8. Watch context, discovery and lyrics

### 8.1 `/youtubei/v1/next` watch context

`YoutubeMusicWatchRepository` parses `/youtubei/v1/next` once per track and caches the result so queue radio, lyrics and Related views share a single network call. Extracted fields cover the radio queue and playlist ID, lyrics and Related browse IDs, album and artist IDs, duration, cover art, explicit badge, audio and video counterparts and continuation tokens such as `nextRadioContinuationData`, `nextContinuationData`, `reloadContinuationData`, `continuationCommand` and `ctoken`. Continuation tracks are deduplicated before entering the queue.

### 8.2 Related shelves and variant filtering

Related browse pages parse mixed shelves of tracks, music videos, albums, playlists, artists and artist bios via `ArtistLoreRepository` and `TrackCreditsRepository`. Radio continuation prefers the Watch queue first, then Related tracks, then text search. A contextual quality filter drops karaoke, nightcore, slowed and reverb, sped-up and reaction uploads without blocking real song titles that contain words like `reaction`.

### 8.3 Lyrics pipeline

`LyricsRepository` combines word-by-word and line-synced providers with local caching in Room through `LyricsCacheDao` and `LyricsSelectionDao` plus an in-memory LRU cache:

```text
Word-by-word TTML (BetterLyrics / LyricsPlusProvider)
→ synchronized LRCLIB / Kugou / NetEase / JioSaavn
→ synchronized YouTube Music (/next → lyricsBrowseId → /browse)
→ plain YouTube Music and plain LRCLIB
→ YouTube Transcript and Lyrics.ovh
```

Users can also paste or import custom LRC text through `CustomLyrics`, apply per-output audio latency offsets via `LyricsLatencyProfiles`, romanize non-Latin scripts in `LyricsRomanization` and `ExtendedLyricsRomanization` and translate lines with `LyricsTranslationCoordinator`. Failures in one provider never block fallback sources.

---

## 9. Audio processing, Media3 service and Android Auto

### 9.1 Loudness normalization and optional native decoders

`PlaybackResolver` reads `loudnessDb` and `perceptualLoudnessDb` from player responses and forwards them through `Track` metadata and `MediaItem` extras into `NormalizationAudioProcessor`. The processor prefers perceptual loudness, converts dB to linear gain, attenuates hot masters, caps boost to safe levels, falls back to RMS tracking when metadata is absent and ramps gain changes smoothly.

In non-F-Droid builds compiled with `levyraNativeAudio=true`, `:levyra-native-audio` builds FFmpeg 7.1.5 `libavcodec`, `libavutil` and `libswresample` with audio-only decoders and no GPL or nonfree code alongside Oboe 1.11.0 from SHA-256 verified source archives.

### 9.2 `PlaybackService` and notifications

The optional headphone-space mode uses `modules/audio-dsp/`, a pure Kotlin/JVM
renderer shared by Android and Desktop. A symmetric pair of frontal SADIE II
HRIRs is convolved with stereo PCM using bounded reusable histories. The Android
`HeadphoneAudioProcessor` sits after EQ and before dynamics, supports fragmented
PCM16/float input, duplicates mono into two ear channels in the PCM chain, ramps
effect changes and drains the finite response at end of stream. This opt-in mode
defaults off, replaces the existing mid/side widening while active, blocks
compressed offload and persists through preferences and backup. Listening results
depend on headphones and the listener; it does not claim individual HRTF matching.

`PlaybackService` owns the audible `ExoPlayer`, its EQ, spatial, limiter and PCM audio processors, audio focus and `MediaSession`. UI screens never hold an audible player. Muted motion artwork in Now Playing uses a separate audio-disabled player scoped to the mounted composable and released on disposal.

Transport controls, seek bar, lock screen, Quick Settings media player and Android Auto all run through Media3's single `DefaultMediaNotificationProvider` `MediaStyle` notification, and startup cleans up the retired `levyra_playback_live_update` channel. On Android 16+, foreground download workers attach Live Update progress chips and batch counters to one active download notification at a time.

A background memory guard samples native heap off the main thread and revalidates the active player instance on `Main` before recovering playback at the current item and position.

### 9.3 Dual-player crossfade, AutoMix and A-B loop

Near the end of an audio-mode track, `PlaybackService` prepares the next queue item in a secondary `ExoPlayer` that skips audio-focus requests and omits video renderers, sharing the primary player's EQ, normalization and spatial settings. Equal-power gain curves blend the two players, then hand sole ownership back to the primary `MediaSession` player at the secondary player's exact position. Queue edits, pause, backward seek, repeat-one, video mode, low-memory signals and service teardown run one idempotent cleanup path that clears references and releases the secondary player.

`AutoMixPlanner` adjusts only the overlap window using local track energy and vocal density without claiming BPM or key beatmatching. `SectionLoop` and `SectionLoopState` handle A-B section looping on the active track with speed-aware poll intervals.

### 9.4 Android Auto

`AndroidAutoLibrary` backs classic `MediaBrowser` browsing, while `LevyraCarAppService` exposes the Car App template UI for Home, Downloads, Favorites, Playlists, search, queue and Now Playing against the same `PlaybackService` without creating a second player or queue. Release builds verify car host signatures and pass the compat `MediaSession` token over a restricted session command.

---

## 10. Persistent queue, offline downloads and local storage

### 10.1 Persistent queue and Queue Spaces

Local scans publish essential identities and playable URIs before deep tags.
Android persists a `deepTagVersion` marker in Room so interrupted or failed tag
reads remain pending; successful empty tags count as indexed. Enrichment uses two
workers and batches of at most 128, with file/version and current-row checks
before publication. Desktop publishes an essential snapshot before metadata and
artwork reads, retaining a `metadataIndexed` marker and guarding publications
against changed folder selections. Incomplete enumeration never proves a file
missing. Explicit content/file playback from the Android ViewModel bypasses
online source resolution and network warmup, while the existing service and queue
remain authoritative for playback intent and recovery.

Room persists ordered queue items, active index, playback position, shuffle and repeat modes and reconstruction metadata independently from Home refresh, so playback state survives process death. Users can also snapshot and switch multiple named **Queue Spaces** via `QueueSpaceNames`, and queue identity changes cancel stale precache jobs.

### 10.2 Offline downloads and repair

WorkManager drives offline downloads into either private app storage under `filesDir/offline_audio/` via staging in `filesDir/offline_audio_staging/`, both excluded from system auto-backup, or `Music/Levyra` and custom document folders via MediaStore and SAF:

```text
Download request
→ Room task
→ WorkManager worker
→ Reel / PO-Token complete-stream resolution
→ serial resumable transfer and content-length check
→ M4A audio extraction when source is muxed MP4 (OfflineAudioTrackExtractor)
→ metadata, cover art and lyrics tagging (LevyraM4aTagWriter)
→ fsync, atomic move and MediaStore / Room commit
```

`YoutubeStreamCapability.servesCompleteStream` rejects throttled or partial URLs up front. Interrupted transfers resume only when video ID, itag, byte length and MIME type match the partial file. `OfflineAudioMaintenance` sweeps missing rows and orphan staging files at startup, and `DownloadHealthViewModel` scans saved URIs on `Dispatchers.IO` and re-exports damaged items through `OfflineExportWorker` before retiring the old database row.

### 10.3 Room, personal collections, Rewind and Levyra Vault

Room stores favorites, playlists, playlist sync links, queues, download tasks, completed downloads, recognition history, artist lore and listening events, while DataStore holds lightweight preferences.

`PersonalCollectionRepository` imports M3U, M3U8 and JSON feeds under per-collection cleartext and LAN policies. Tracks in the `pc:` namespace stay isolated from third-party provider search and support opt-in WorkManager refresh and direct MediaStore export.

Recent and 30-day top smart playlists derive from saved listening events by total play time, count and recency with ephemeral URLs stripped. `RewindViewModel` and `RewindRepository` build yearly recaps and shareable receipts from the same DAO with explicit history-coverage labels.

`LevyraBackupManager` writes checksum-verified **Levyra Vault** archives containing playlists, sync links, favorites, history and preferences without audio files via atomic temp-file replacement in `files/backups` with configurable retention. Both Android and Desktop can restore Vault files.

---

## 11. Optional YouTube Music accounts and two-way playlist sync

Signing in is optional and isolated from anonymous playback and caches.

### 11.1 Android and Desktop sign-in

On Android, `YoutubeMusicAccountRepository` opens a login WebView that captures cookies only after reaching the exact HTTPS YouTube Music origin, preserves Google `authuser` and channel `pageId` identities, encrypts sessions with AES-GCM under an Android Keystore key in no-backup storage and clears WebView cookies on close.

On Desktop, `DesktopYoutubeMusicAccounts` links accounts either by scanning a local LAN QR code from the Android app via `YoutubeMusicDeviceLink` and `YoutubeMusicLinkHost` or by importing local Firefox or Chromium cookies through `BrowserCookieImport`, and encrypts saved sessions on disk with `SecretBox`.

### 11.2 Authenticated requests and bidirectional sync

`YoutubeMusicAccountClient` sends `WEB_REMIX` calls with per-session cookies, `SAPISIDHASH`, `X-Goog-Authuser` and `X-Goog-Pageid`, disables redirects, caps payload sizes and never writes to anonymous caches. Full library imports cap pagination at 200 pages or 10,000 tracks and keep local playlists intact on sign-out.

`YoutubeMusicPlaylistSyncRepository` and `PlaylistSyncController` on Android, alongside `DesktopPlaylistSync` on Desktop, link local playlists to owned YouTube Music playlists via `PlaylistSyncEntity` and reconcile local and remote track additions, removals and renames without duplicating unmatched local-only files.

---

## 12. Recognition, Unison, network config and crash diagnostics

### 12.1 Song recognition

`LevyraRecognitionCenter` and the foreground `MusicRecognitionService` capture bounded microphone or device-audio clips, run Shazam-first matching with AudD fallback in `MusicRecognitionController`, match catalog items via `RecognitionCatalogMatcher` and store bounded history in Room.

### 12.2 Unison local Wi-Fi listening

Unison, implemented in `JamController` and `LanJamHostTransport`, keeps the active queue and player as the single playback source of truth. The host binds only to a private IPv4 address and issues session codes carrying the LAN endpoint plus a 128-bit `SecureRandom` secret while rejecting legacy 40-bit codes. Authenticated sockets track participant permissions and monotonic state revisions, and guests reconnect with bounded retries without keeping a permanent background service.

### 12.2.1 Relay device handoff and remote control

Relay complements Unison. Unison keeps several devices listening together; Relay moves one playback session between devices and lets one device control another. The shared core lives in `feature/relay/Relay*.kt` and is compiled into Desktop through the `desktop/core` include pattern, so Android, Windows, Linux and macOS run the same protocol, crypto and engine code.

- **Discovery:** DNS-SD service `_relaymusic._tcp` with TXT keys `id`, `name`, `platform` and `v`. Android uses `NsdManager` (`AndroidRelayDiscovery`); Desktop uses JmDNS on up to four site-local IPv4 interfaces (`JmdnsRelayDiscovery`). No accounts, cloud or relay servers.
- **Transport:** TCP with 4-byte length-prefixed frames (1 MiB cap). The host accepts only loopback, private, link-local, ULA and CGNAT peers, caps eight controllers plus four concurrent handshakes, and polls the local player every 500 ms only while a controller is connected.
- **Security.** Each device keeps a long-term P-256 identity in Android Keystore-wrapped preferences or the Desktop secure store. The device ID is derived from the identity key and must match the DNS-SD advertisement. Both identities sign the handshake transcript, which establishes directional AES-256-GCM keys through ECDH and HKDF-SHA256 and provides a six-digit verification code. The initiator selects the target and the receiving device approves the matching code. Reconnection skips pairing only while both devices retain trust. Revocation closes the live session.
- **Handoff.** The source pauses before the target adopts the queue, position, shuffle and repeat. If the target explicitly declines, the source restores the prior playback state. If the adoption reply is lost, the source stays paused to avoid duplicate playback. The receiver matches local-only tracks by normalized title and artist and reports skipped tracks. Queues above 300 tracks stay on the source device.
- **Lifecycle:** Relay stays dormant until the user opens the device picker once, so updates do not start a listener or advertise. The engine runs in the ViewModel or Desktop app scope without a new background service, reconnects with capped exponential backoff, and stops permanently on denial, revocation or identity change.

### 12.3 Network routing and `:diagnostics` crash reports

`LevyraNetworkConfiguration` owns custom DNS and proxy settings stored in `LevyraNetworkStore` with Keystore-backed proxy credentials, rebuilds shared HTTP clients on generation changes and runs optional local ByeDPI compatibility routing on Android.

`CrashReporting` writes uncaught exceptions to bounded private storage before process exit and opens the report UI in a separate lightweight `:diagnostics` process that never touches the main process's DataStore or requires media and network startup. Reports leave the device only when the user shares or submits them. See [crash-reporting.md](crash-reporting.md).

---

## 13. Levyra Desktop architecture

Levyra Desktop shares `LevyraExtractor`, the localization catalog and `levyraVersionName` with Android while running natively on Windows, Linux and macOS with **JDK 21**, **Compose Multiplatform** and **libVLC**.

### 13.1 Single instance and OS integration

`DesktopInstanceManager` in `desktop:app` enforces a single running process and forwards `levyra://` deep links and YouTube URLs via `DesktopLinks` to the active window. Windows integrates hardware media keys in `WindowsMediaKeys`, themed title bars and SHA-256 verified MSI updates in `DesktopUpdateController`. Linux integrates `.desktop` handlers and D-Bus MPRIS in `LinuxMprisService`. On macOS, `MacDesktopIntegration` handles Dock reopening, `levyra://` links and quit events, `MacWindowChrome` styles the title bar, and `MacNowPlaying` publishes the track to Control Center and sends its commands to `PlaybackController`. `DesktopUpdateController` verifies the DMG and hands the replacement to `install-macos-update.sh`, or opens the DMG when the running app cannot be replaced. A separate always-on-top mini player window shares live state with the main player.

### 13.2 Playback, resolution and offline transfers

`PlaybackController` drives `desktop:player` over `libVLC` with 0.75x to 2x speed persistence, sleep timer, equalizer presets, next-track preloading and automatic radio continuation. `StreamResolver` and `DesktopHighQualityResolver` in `desktop:core` resolve YouTube streams, matched 320 kbps JioSaavn streams and validated Tidal or Kuwo FLAC streams. `DesktopDashRelay` serves segmented FLAC to `libVLC` over loopback when each segment needs its own credentials.

Custom tag readers `FlacTagReader`, `Id3TagReader`, `Mp4TagReader`, `OggTagReader` and `VorbisComment` index local music folders and M3U playlists. `OfflineDownloadController` runs up to two concurrent resumable `.part` transfers with HTTP `Range` support, atomic finalization, FLAC `STREAMINFO` validation and Tidal DASH FLAC frame assembly in `DashFlacDownload`, and prefers completed local files automatically on playback.

---

## 14. Threading and repository layout

### 14.1 Threading rules

Main thread work is restricted to Compose state emission, lightweight UI mapping, lifecycle callbacks and non-blocking transport commands. Network calls, Room queries, file I/O, bitmap writes and decoder work never run on `Main`.

HTTP requests, Room and JSON storage, MediaStore and `.part` transfers, tag parsing, artwork writes and diagnostic snapshots run on `Dispatchers.IO` or bounded worker pools, with structured cancellation on race losers and stale generations.

### 14.2 Repository layout

```text
app/                          Android client shell (Kotlin, Jetpack Compose, Media3, Room)
├── data/                     Repositories, PlaybackResolver, hqaudio core, Room DAOs
├── domain/                   Immutable domain models, MixLab, language and locale catalogs
├── feature/                  Feature-scoped modules (radio, discovery)
├── player/                   PlaybackService, crossfade/AutoMix, audio processors, offline export
├── ui/                       Shared Compose screens, Player Deck, Studios, 47-language i18n
└── viewmodel/                Root and screen-projected ViewModels and controllers

providers/                    One folder per music service; android/ is an extra :app source root
├── youtube/
│   ├── android/              YouTube and YouTube Music clients, PoToken, playback security, SABR
│   ├── extractor/            Downstream NewPipe/PipePipe multi-client stream extractor (included build)
│   ├── player-analysis/      :levyra-extraction, pure Kotlin/JVM player JS analyzer and hedged resolver
│   └── js-runtime/           :levyra-js, QuickJS-NG bridge for player script execution, shared with desktop
├── jiosaavn/
│   ├── android/              JioSaavn up to 320 kbps audio lane, payload parser and lyrics
│   └── sync/                 Scheduled live protocol probe and draft-PR repair workflow
├── apple/android/            Apple Music catalog, editorial, metadata matching and artwork
├── spotify/android/          Spotify search, charts, clips and YouTube matching
├── qobuz/android/            Qobuz catalog, editorial and magazine
├── tidal/android/            Tidal lossless lane, DASH FLAC and video covers
└── lastfm/android/           Last.fm genre charts, similar albums, library and site playlists

skins/                        One folder per skin; src/main/java is an extra :app source root
├── default/  atelier/  mono/  prism/  torque/  ivory/  nocturne78/
└── apple-music-style/  spotify-style/  youtube-music-style/  qobuz-style/

modules/                      Shared engines and Gradle library modules
├── audio-dsp/                :levyra-audio-dsp, pure Kotlin/JVM headphone-space DSP shared with desktop
├── native-audio/             :levyra-native-audio, optional source-built FFmpeg 7.1.5 and Oboe 1.11.0 decoder
├── recognition/              :levyra-recognition, audio fingerprinting and recognition support
├── baselineprofile/          :baselineprofile, Android Baseline Profile generator
├── nexus/                    Shared Kotlin/JVM contracts, route health, playlist matchers, update core
├── automix/                  AutoMix engine shared by Android and desktop (included build)
└── automix-native/           AutoMix ONNX Runtime build and model export scripts

desktop/                      Windows, Linux and macOS client (JDK 21, Compose Multiplatform)
├── app/                      UI screens, mini player, OS media keys / MPRIS, MSI updater
├── core/                     StreamResolver, HQ/FLAC matching, tag readers, stores, account sync
└── player/                   libVLC playback wrapper

vendor/quickjs-ng/            Vendored QuickJS-NG amalgamation
tools/levyra-editorial/       Editorial catalog service
config/  catalog/             Remote playback policy and catalog data read from main by installed apps
scripts/                      AI quality gate, F-Droid contract validator, player-config sync, SVG/asset tools
```

---

## 15. Verification and extension rules

Before committing or opening a pull request, run the repository quality gates:

```bash
python3 scripts/ai_quality_gate.py --profile fast
python3 scripts/validate_fdroid_review_contract.py
```

`python3 scripts/ai_quality_gate.py --profile full` is optional locally and runs only on maintainer request; CI remains the complete check.

Android and module verification commands:

```bash
./gradlew --no-daemon :app:lintRelease :app:testReleaseUnitTest :app:assembleRelease
./gradlew --no-daemon -p providers/youtube/player-analysis test
./gradlew --no-daemon -p desktop test
```

Every new change should keep these invariants intact:

- Direct user taps bypass secondary startup and scroll gates.
- Every lazy Compose list item uses a stable, collision-free key.
- Multi-field cross-thread state publishes atomically.
- Network, database, file and decoder work stays off the UI thread.
- Fallback and decorative subsystems such as motion artwork never delay audible playback.
- Cached Home and Library content stays visible during refreshes instead of flashing shimmer placeholders.
- New user-facing features ship across Android, Windows, Linux and macOS in the same change unless platform-bounded, with regression tests covering resolver, sync or navigation behavior.

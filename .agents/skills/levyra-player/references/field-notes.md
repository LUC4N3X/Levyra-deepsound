# Levyra player field notes

Verified lessons from shipped work. Load when the task touches Android Auto,
transient queues, Cast, background playback, crossfade or service-driven track
changes.

## Android Auto
- Split-screen media cards read the session `artworkUri` themselves, while
  full-screen templates draw bitmaps Levyra loads. Android Auto accepts only
  `content://` or `android.resource://` artwork, so a private `file://` cache path
  left the split-screen radio card blank (#1631). Stored radio artwork is served by
  `LiveRadioArtworkProvider` under salted names in a folder of its own, so
  cache files written before the provider existed stay private.
- Current phone hosts render Levyra through the Car App templates
  (`player/car/LevyraCarAppService.kt`), not the plain media-browser UI. A browse
  change must be checked in both `AndroidAutoLibrary` and the template screens.
- Car App 1.9 rejects a custom `Action` without a background color inside
  `ListTemplate.addAction`; the host shows "unexpected error" and the app dies at
  launch. Standard actions (`Action.MEDIA_PLAYBACK`) are ignored as floating
  buttons on Car API 9+ hosts.
- Template rows carry bitmaps across Binder. Keep row art small (72 px, first 20
  rows) and cache it; never put full-size covers in a template.
- Show the service's localized `SessionError` message in the template instead of
  a generic "content unavailable".
- The template browser sends the whole sibling list to `setMediaItems`;
  `onSetMediaItems` must handle radio stations and local tracks inside a list.
- Auto has about four root tabs: new sections must also appear inside Home.
- ExoPlayer lets `MediaItem` metadata win over ICY stream titles, so the
  session only ever showed the station. The service's forwarding player
  overlays `liveRadioMetadataFlow` in `getMediaMetadata()`. Next/previous on a
  station walks the favorite stations in Auto order
  (`AndroidAutoLibrary.adjacentRadioStation`) and is advertised only when the
  station is a favorite and another one exists.
- A car host on the plain media browser subscribes without paging, so Media3
  asks for page 0 with `Integer.MAX_VALUE` and then cuts the reply at 256 KB.
  A flat list therefore cannot hold a large library (#1682): on-device lists
  over 80 entries open as letter sections of at most 80 (`AndroidAutoAlphabet`),
  because the template screens request and draw only 80 rows. Past 80 sections
  the letters become groups. An album or artist past 80 songs opens as numbered
  sections ("1–80") in its own order.
- A template task allows five templates and the fifth must be the player or
  another closing type, or the host shows an error and closes the app. Home, On
  device, Albums, album, player already uses all five, so a letter must refresh
  the browse screen (`ConstraintManager.isAppDrivenRefreshEnabled`), not push one.
  Keep the header title unchanged: `ListTemplate` counts a new title as a step.
- Assistant requests ("play X by Y") reach `onSetMediaItems` as one item with an
  empty `mediaId` and the words in `requestMetadata.searchQuery`; title and artist
  come in the `MediaStore.EXTRA_MEDIA_*` extras. An empty query means resume.
- Validation: DHU on the real phone (procedure in `levyra-release-check`
  field notes). The emulator ships a stub Android Auto and cannot test this.

## Transient queues
- `PersistentQueueEngine.beginTransientPlayback` saves the caller's durable
  queue when live radio, alarms and similar transient sessions start;
  `replaceTransient` and `endTransientPlayback` swap and restore it.
  `LiveRadioController.liveRadioQueueSnapshot` holds the queue used when
  leaving radio. Phone and Auto must use these owners, never diverging copies.
- In a fresh service process the engine starts empty: call
  `queueEngine.restore(...)` when `state.value.tracks` is empty before
  `beginTransientPlayback`, or the empty snapshot overwrites the saved queue.
- Only call `replaceTransient` while transient playback is active, and end a
  radio session only while radio is still the current track.

## Media3, Cast and background rules
- With the Cast backend, `CastPlayer` state is a cache refreshed by its own
  listener, registered after the service's raw-player listener. Inside
  raw-player callbacks read the callback argument or `activePlayer`, never
  `mediaSession.player.isPlaying`. The F-Droid flavor (no Cast) cannot
  reproduce this; validate on an upstream build.
- Android 16+: a foreground service started from the background (alarms, timers)
  lacks the audio-control capability, so audio focus is denied and
  `USAGE_MEDIA` output is muted. Alarm playback uses `USAGE_ALARM` with
  `handleAudioFocus = false`, restored afterwards.
- Android 17 background audio hardening (#1426): a target-37 app playing from
  the background without a foreground service, or with one whose while-in-use
  grant is `DENIED`, keeps a moving position but `AudioTrack` is muted
  (`dumpsys audio` shows `mutedState:op`, logcat tag `AudioHardening`). The
  grant is evaluated only when `startService`/`startForegroundService` runs and
  only upgrades; a service restarted from the background stays `DENIED` until
  the app is visible again (opening the app already renews it through the
  existing service start, measured). The app-managed queue reports `ENDED`
  while it resolves the next stream, so the session remaps `ENDED` to
  `BUFFERING` during auto-advance to keep the service in the foreground.
  Repro on an emulator: `adb shell cmd audio set-enable-hardening enable`,
  then compare `dumpsys activity services`
  (`getFgsAllowWiu_forCapabilities`) with `dumpsys audio`.
- While that remap is active, Media3 `handlePlayButtonAction` sees `BUFFERING`
  and skips its rewind, so `play()` on a finished item stays silent (#1668).
  Replaying the same track (repeat all with one song, repeat one restored after
  a restart) needs an explicit seek to 0. `RepeatTrackPlaybackDeviceTest`
  covers it with the real service.
- The queue owns the repeat mode and the service copies it to the player, except
  while Gentle Wake rings. Don't set `repeatMode` from the ViewModel: queue
  restore, clear and space switch would leave the player on the old mode.
- Service-driven transitions (notification, media keys, lock screen, Auto) must
  clear per-track UI state such as motion artwork in the ViewModel queue
  collector; test "cover stuck" reports from those paths first.
- Crossfade handoff uses the media clock and audible-start detection; emulator
  positions are bursty, so never judge alignment from one sample.
- The visible activity runs its main thread at nice -20 (`ForegroundUiPriority`).
  Media3 starts `ExoPlayer:Playback` at -16, where the whole DSP chain runs, so
  UI bursts on app switch or split-screen resize starved it and caused short
  stutters on slower SoCs (#1521). The primary, crossfade and Discovery preview
  players call `raisePlaybackThreadPriority()` to match -20, the highest nice an
  app can set; any new audible player must call it too.
  Check with `adb shell ps -T -o tid,ni,comm -p <pid>`.
- `VisualizerAudioProcessor` extracts the waveform on the playback thread only
  while a collector of `waveformState` or a holder of
  `acquireWaveformDemand()` exists (PR #1667). A consumer that reads
  `waveformState.value` without collecting must hold demand and release it,
  or it reads an empty array.
- For stale-playback reports collect mediaId, state, playWhenReady, isPlaying,
  suppression reason, focus and route before claiming a fix.
- Force a crash for crash-report tests with `adb shell am crash <main pid>`, not
  the package name (it can hit another process).
- Notification, media-key and Android Auto skips run through `PlaybackService`,
  not the ViewModel. Persisted queue tracks lose `streamUrl`, so an Offline track
  must be re-resolved from `downloaded_tracks` by track id in the service too;
  otherwise system "next" silently restores the current track (#1398).
- `adb shell cmd media_session dispatch next` exercises the same path as the
  notification button; check `dumpsys media_session` title before and after.
- HQ provider streams are AAC too (`mp4a`, 320 kbps). "AAC 48 kbps" in the
  player means an old low-quality offline file or YouTube itag 139, not a
  JioSaavn failure; offline tracks never go through the HQ resolver.
- Recovery after process death (`restoreCurrentPlayback`) uses the same
  downloaded-record lookup as the service skip path, so an `Offline` queue entry
  whose stored `streamUrl` is not local still restores from its download.
- Media3 wraps a codec exception thrown by `flush` or `setOutputSurface` as
  `TYPE_UNEXPECTED` with code 1004, without the renderer format or the codec name.
  `VideoDecoderFallback.retryUnexpected` recognizes the video codec from the stack
  trace and prepares the player again once per track. The controller receives a
  `PlaybackException` rebuilt from a bundle, so this check works only in the service.
- When a video cannot recover, `startStreamRecovery(asAudio = true)` moves the track to
  audio through `recoverPlaybackStream` with `videoMode = false`. That path never calls
  `rememberMusicVideoMode`, because the saved choice belongs to the user, and it does not
  report the audio stream as failed. With no UI the service restores the item without video.
  The service waits 6 s for the UI, but a lookup can take 30 s, so both can recover at once.
  The UI announces its mode when recovery starts, the service follows it, and
  `deferRecoveryToService` returns the mode that is really loaded for the screen to adopt.
  The frame watchdog pauses the player itself, so `playWhenReady` is not the user's intent
  during recovery. Use `recoveryPlayIntent`.

## AutoMix (#1305)

- A Kotlin `finally` block that calls a suspend function is copied onto every
  exit path. In a long transition coroutine this pushed the method past ART's
  compiler instruction limit, so it ran interpreted. Keep cleanup in a short
  wrapper and move the body to its own function.
- In a Media3 Transformer analyzer `BaseAudioProcessor`, the input buffer can be
  the processor's own output buffer. `replaceOutputBuffer` then clears it and
  `put` throws "The source buffer is this buffer". Copy the input into a
  reusable array before calling `replaceOutputBuffer`.
- A user seek inside the AutoMix planning window must cancel the pending
  transition so it is planned again from the new position. AutoMix's own
  seeks happen on the secondary player, or while
  `isQueueTransitionInProgress` is set, so the guard ignores them.
- `withTimeoutOrNull(0)` returns null without running its block, even when the
  awaited deferreds are already complete. When the decision budget is zero, use
  the results that are already complete instead of a zero timeout.
- An AutoMix render session is read by the audio thread and changed by the
  service. Change its status only by compare-and-set, and let `cancel()` stop
  MIXING and DRAINED sessions too. Otherwise pausing during an overlap leaves
  the mix running with no secondary player, and the next track starts again
  from 0:00.
- Apply the incoming-track gain in float inside the mix renderer, before
  headroom and the soft clipper. Scaling the 16-bit region in the loader
  hard-clips the incoming track when normalization asks for more than unity gain.
- The model download resumes with an HTTP `Range` request. The GitHub release
  asset URL redirects to a CDN that returns `206` with a matching
  `Content-Range`, so the partial `.part` file is kept and continued.
- Session artwork path (#1467): Media3 1.11.1 wraps the session bitmap loader as
  `CacheBitmapLoader(SizeLimitedBitmapLoader(loader, limit, makeShared = true))`.
  On API 31+ `makeShared` hands `asShared()` copies to the notification and to
  `MediaSession.setMetadata`, so a "recycled source in createBitmap" crash there
  is about a Media3-owned copy: no Levyra code holds that object.
  Media3 sizes that copy with `Resources.getSystem()`, but the platform
  `MediaSession` scales with the service's own resources. When the two densities
  differ, every `setMetadata` rescales the artwork, and on one Xiaomi Android 15
  build that is where the recycled source surfaced. The loader therefore decodes
  with `Precision.EXACT` to the smaller of the two limits, so the platform never
  rescales session artwork.
- AutoMix always Smart Fade (#1492): `PureDirectSink` wraps the primary
  `DefaultAudioSink` and did not forward `setOutputStreamOffsetUs`, whose
  `AudioSink` default is a no-op. Media3 1.11.1 uses that offset only to build
  `StreamMetadata.positionOffsetUs` for the audio processors, so every processor
  saw the renderer timebase (about 10^12 us) instead of the position in the
  window (period position plus `Period.positionInWindowUs`).
  `AutoMixAudioProcessor` rejected every armed session because its frame
  counter was always past `captureStartFrame`. Every rejection relaunched the
  job, which re-planned from `position + 8 s` until only a Smart Fade fit.
  A wrapper around a Media3 sink must forward every `AudioSink` default method
  the player relies on. Confirm processor positions with a temporary log of
  `positionOffsetUs` on a real playback before trusting the processor math.
- PureDirect Native (#1507): implementing `AudioSink` with Kotlin `by`
  delegation, or overriding only abstract methods, silently drops Java default
  methods. `PureDirectSink` had lost `setPreferredDevice`, `setOffloadMode`,
  `setPlayerId`, `setVirtualDeviceId` and `setAudioOutputProvider`, so route
  picks and offload settings never reached the standard sink. Forward each
  default explicitly and keep a test that verifies the forwarding.
  For decoded (non-raw) sources, Media3 1.11.1 requests float decoder output
  only when the sink reports float as directly supported; otherwise high-res
  codec output can reach the sink as 16-bit. Raw PCM keeps its encoding. A
  direct route that wants the source depth must accept float and rebuild the
  integer samples (`floatToPcm24` is exact for every 24-bit value).
  In AOSP, `AudioPolicyManager` skips direct outputs for linear PCM without the
  direct flag when the rate is 192 kHz or below and the stream has 2 channels or
  fewer. Public `AudioTrack` cannot set that flag. Mixer attributes, including
  bit-perfect, are USB-only. Report the internal-output path as "mixer expected"
  unless Android reads back an applied bit-perfect mixer.
- Live radio song metadata (#1516): when ICY metadata names a song,
  `getMediaMetadata()` swaps title and artist for the song, and the station only
  survives in `albumTitle`. The Android Auto now-playing view does not show the
  album, so the station goes into `subtitle` as "artist · station" while
  `artist` stays clean for the artwork lookup. Some stations append
  " on <station>" to the song title. Strip it from the display title only when
  its tokens match the station name; for the final artwork-lookup fallback that
  drops an unconfirmed trailing " on X", keep the original display title so real
  titles containing " on " (such as "Life on Mars") are never shortened if
  earlier lookups miss.
- AutoMix handoff echo (#1560): after `play()`, a seek or a rebuffer, Media3
  1.11.1 reports the AudioTrack playback head until the track returns an
  advancing timestamp, which can take up to 2 s (`AudioTimestampPoller`), and
  then converges on the timestamp position at most 10% faster or slower than
  real time. The playback head runs ahead of what is heard by the output
  latency (about 250 ms on Bluetooth), so a fresh player reads ahead of a warm
  one for up to 2 s plus ten times that latency. Aligning on early samples left
  the fresh copy behind by the whole latency, and the handover fade sounded like
  an echo with a half-beat jump. `HandoffAligner` now waits for 2.2 s of played
  position, decides only when three window medians agree, and starts over after
  a pause or stall. The muted AutoMix deck starts up to 4 s before the mix
  reaches unit rate, against a reference extended back from that point, so it
  is aligned before the handover. Copies of the same track then switch with an
  80 ms equal-gain fade. Speaker routes hide the bug.
  The mix side had its own drift: at unit rate the WSOLA deck re-ran the
  correlation search on every grain, and the stride-4 coarse pass often missed
  the natural continuation, so after the tempo ramp the incoming deck jumped by
  multiples of a tone period (up to about 12 ms) on every grain. At unit rate it
  now keeps the natural continuation while it stays within the search window,
  holding one fixed offset that `MixRenderer.incomingReferenceSeconds` adds to
  the alignment reference.
- Player position (PR #1653): when projection equality excludes position,
  Focus, TV and deck controls must read the playback tick at the leaf.
  Derive the tick from stabilized playback state so a same-track stream
  re-resolve keeps the last known position. Read the live player position
  when the user selects a timestamped share action.
- Live radio recovery (PR #1664): the session player's `stop()` also clears
  `playWhenReady`, so a controller-side recovery must not call `stop()` before
  it reads that flag as user intent. `failLoadedStream` pauses before
  `onError`, so a paused player there is not a user pause. Gate reconnects on a
  non-VPN network with INTERNET only: VALIDATED never arrives where
  connectivity checks are blocked. A wait for the network
  re-arms the retry budget, so only failures while online exhaust it.
- Gentle wake snooze (PR #1666): the snooze is persisted, so a stored value
  only overrides today's dismissal when it was
  made after that dismissal, and turning the wake off has to cancel it.
  WorkManager retries for a refused foreground start use linear backoff, so
  a background wait does not grow into hours.
- Downloaded playlist tracks (#1681): a playlist track keeps its online source
  after it is downloaded, so checking for the `Offline` source or a local
  `streamUrl` misses it. The app found the file and the service did not, so car
  next and previous and service auto-advance failed offline.
  `PreferredLocalAudio.playableMatch` now returns the download first on every
  resolve path, whatever the "prefer local audio" setting says. The queue stores
  the track without that local address, so radio and prefetch still treat it as
  an online track. `DownloadedPlaylistTransportDeviceTest` presses real media
  buttons with `cmd media_session dispatch`.
  Offline, a manual skip walks the whole queue instead of stopping after three
  tracks that are not downloaded. When a track ends offline, `nextWhere` jumps
  to the next track on the device, and playback waits for the network only when
  the queue has none. The service and `LevyraViewModel` advance separately, so
  test this with the app open and closed. `PlaybackResolver` returns a stream
  address that has not expired even when none of its audio is cached, so an
  offline skip checks the cache before it accepts one.
  In Local Mode a download that fails to play is rejected and never retried,
  because no stream can replace it. Test service recovery with `LevyraPlayer`
  released: its controller pauses on a local error and hides a replay that
  only happens with the app closed.
  Contract tests that read the `PlaybackService` source also live outside the
  `player` package, so run the whole `:app:testDebugUnitTest` before a push.

## Prefer online audio
- `preferOnlineAudio` is opt-in and off by default on Android and desktop. Files
  opened from Downloads, video mode, Cast and Local Mode ignore it.
- On Android `PreferredLocalAudio` owns the decision. Wrap each online resolve
  in `streamOrCopy`: it waits 12 seconds for a stream, then plays the saved
  copy. A failed stream keeps that track on its copy for five minutes.
- `LevyraViewModel` stores a substituted download as `Offline` in the queue and
  recents. An `Offline` track with a `videoUrl` is an online track, so
  `streamedIdentity` restores it. Real downloads and local files have none.
- The service and the ViewModel recover separately. Test a broken stream with
  the app open and closed. The stall watchdog is a third path: call
  `fallsBackToCopy` there too, or a stream that only buffers never reaches the
  copy. Look for the copy before waiting for the network or replaying a complete
  cache entry. The Cast receiver rejects device files, so never fall back while casting.
- A resolved address is not a started song. On desktop the wait ends when the
  player moves past the start or seek position, not on the `Playing` event.
- Desktop play and queue actions swap in the download before
  `PlaybackController` sees the track. Send them all through
  `OfflineDownloadController.playbackTrack`, which keeps the online track when
  the preference is on; `findDownload` then supplies the fallback.
- An online match can have a different id from the requested song, and downloads
  are stored under the requested one. `rememberRequested` keeps that link.
- "Play the highest quality" compares tiers (`AudioQualityTier`, shared with
  desktop). The audio quality setting alone does not describe the stream: the
  high quality mode decides between about 130 kbps, 320 kbps and lossless. The
  quality stored with a download can be a setting name (`Auto`, `High`), so the
  copy is ranked by its format, stated bitrate or size over duration. After the
  stream resolves, its real tier is checked again, because a song may have no
  320 kbps or lossless version. Ties go to the saved copy, and 256 kbps does not
  tie with 320.
- A restored download keeps the `Offline` source but loses its address. When the
  saved copy wins, `streamedIdentity` leaves it like that and `playableMatch`
  rejects it, so the player still has to look up the download row.
- `ContentResolver.getType` returns null for the `file://` address of a private
  download, so its extension gives the format. A failed library lookup must not
  discard a readable download, and `failedStreamTrackId` lasts for one play: clear
  it on the automatic handoff too.
- A download that wins over the stream keeps its online source, so SponsorBlock must
  load its saved segments by URI (on desktop they travel in `LocalMediaSource`).
  A copy chosen that way never fetches segments: an empty list can mean a provider
  file whose times differ from the video.
- SponsorBlock times belong to the YouTube video, so only YouTube audio may ask for
  them. A provider stream is `ResolvedAudio.sourceIdentity` on desktop (its address can
  be a local relay, so the host proves nothing). On Android `sponsorVideoId()` is blank
  for it and names the video that plays otherwise, so check it again after a mode
  switch, a chosen video or a recovery. On desktop, a YouTube download with an empty
  list still asks, because older files were saved without segments; `isYoutubeDownload`
  recognizes it by its label.
  Provider audio converted to MP3 is saved with the same label as YouTube, so
  `playableTrack()` tells them apart by `streamIdentity`.
- When a saved copy fails, exclude only that file: the other copy may still play.

- Media3 releases an audio output on another thread and reports it later, so
  `onAudioTrackReleased` for the old output can arrive after
  `onAudioTrackInitialized` for the new one (`OboeAudioOutput` does the same). A
  release says nothing about the current output: `AudioOffloadController` counts
  the open ones and reports `none` only at zero.

## Artist picker
- Artist names can contain a comma or an ampersand. Look up the whole credit
  before splitting it, and return that match as the single hit; an empty list
  makes the player open the first half of the name. Inside a comma list, look up
  each part whole too before splitting its ampersand (`resolveArtistCredit`).
- Lookups can take about a minute when search is unavailable (seen on an API 37
  emulator with a debug build). The picker lists names from an explicit credit
  after two seconds and adds portraits when they arrive. A pair joined only by
  an ampersand waits for the lookup.
- The content lambda of `LevyraNowPlayingContent` is close to the dex register limit: after #1704 it captured 78 values and R8 builds failed ART verification at launch (`VerifyError ... copy-reference ... type=BooleanConstant`), while 76 captures in #1702 launched. Debug builds hide it. Keep new player state in one remembered holder (`PlayerArtistPickerState`, `PlayerArtistHits`) and new sheets in their own composables (`NowPlayingDeckSheet`, `NowPlayingCreditsSheet`, `NowPlayingArtistPicker`): that took the method from 241 to 226 registers. To check an R8 APK without installing it, push it to `/data/local/tmp` and run `/apex/com.android.art/bin/dex2oat64 --dex-file=<apk> --oat-file=<odex> --compiler-filter=verify`; ART logs `Verification error` lines under the `dex2oat64` logcat tag (1 for the broken build, 0 after the fix).

## Floating player (#1718)
- The overlay belongs to `PlaybackService`, not to the activity: it has to stay
  after the app is swiped away from recents and close when the service ends.
  `ProcessLifecycleOwner` says whether the app is on screen.
- Every action goes through `forwardingPlayer`, so the overlay, the notification
  and Android Auto share one state. Never give the overlay the raw player.
- The window has its own lifecycle and drops to `CREATED` with the screen off,
  so the position ticker stops while the music keeps playing.
- The saved horizontal position is the place of the cover, not of the whole
  pill, because the cover is the only part with the same size open and closed.
  Saving the pill position moved the cover 430 px sideways when the pill
  closed in the middle of the screen. A pill at an edge is saved as 0 or 1, so
  it keeps that edge after a rotation, a collapse or a font size change. In
  right-to-left languages the cover is on the right side of the pill.
- When the permission is revoked with the pill open, Android hides the window
  and the service keeps playing. The next open checks `canDrawOverlays` again.
- TV support is decided by `isTelevision()` in the service, the setting and the
  settings search. The TV interface mode is a user choice and can be off on a TV.
- The first read of a `SharedPreferences` file blocks its caller, so
  `follow` loads the saved place on `Dispatchers.IO` before the pill can open.

## Track changes made by the service (issue #1725, 2026-12)

- `PlaybackService` can move the queue without the ViewModel (notification,
  headset, automatic advance). `LevyraViewModel` learns about it only from the
  `queueEngine.state` collector, so everything tied to the visible track must be
  refreshed there when `queueSyncReplacedTrack` is true. Lyrics were missing,
  and going back from the notification kept the lyrics of the next song.

## Lyrics of downloaded songs (issue #1752, 2026-12)

- A download caches its lyrics with an empty `languageCode`, while the player asks
  for the app language, and `findBestPositive` matches the language exactly. When it
  finds nothing, `restoreDownloadedLyrics` searches the rows of every language and
  drops their translation. Never narrow it to one language, because a download
  reuses lyrics already cached in another one.
- An M4A gets its lyrics back from its own tags through `readEmbeddedLyrics`. A
  FLAC, or a download made with metadata turned off, only has the cached row, so
  `pruneRoomCache` skips rows whose title and artist match a download, for both
  the row limit and the age limit.
- A deletion confirmed through the Android system dialog must end in
  `deleteDownloads`. Deleting rows from the DAO skips the list that keeps Smart
  Offline from downloading the same song again.
- On desktop the lyrics sit next to the audio as `.lrc`. Never write one beside a
  track with `isLocalFile`, because that folder belongs to the user.

## Other audio versions (2027-01)
- Some songs are served in a cut version in every catalog, and no region or
  client returns the original audio for that id. The full version survives only
  as another upload, so the listener picks it. Never replace one automatically.
- The saved track keeps its own id, title and cover. On Android
  `PlaybackSourceIdentity.sourceVideoId` is the only place that applies the
  choice, and the queue, caches, sponsor segments and downloads read it from
  there. `catalogVideoId` is the id without the choice.
- On desktop `ChosenVersionResolver` swaps the address and skips the high quality
  providers, because they would match the official recording again.
- A failed upload is set aside for ten minutes, and the choice stays saved. An
  outage must not count as a failed upload, so both apps undo that unless the
  official version then resolves.
- A copy saved before the choice holds the old audio. Desktop marks it
  `onlyAsFallback`. Android skips it until the stream fails, then
  `streamOrCopy` and `fallsBackToCopy` bring it back. Picking a version clears
  that failure, or the old copy would play instead of the new pick.
- A download can fall back to the official version or finish after the choice
  changed. `noteDownloaded` then renews the choice date, so that file counts as
  an older copy.
- Going back to the official version keeps a record with `firstChosenAt`. Copies
  saved between that time and the return hold the other audio, older ones are
  still right. Deleting the record would play the wrong download again.
- An upload can resolve and still be refused by the player, so the resolver
  fallback alone is not enough. Android calls `setAsideUnplayable` from both the
  service and the view model, which see the same error, so it has to answer the
  same way twice. Desktop sets the upload aside after the second failure.
- An upload the player refused becomes available again when the official version
  cannot be resolved either. The desktop player gives no reason for a failure, so
  desktop also does it when the official version then fails to play.
- Artist names can be words such as "Live". Skip them only in a credit before a
  dash, since "Road (Live)" on that artist's channel is still a concert.
- Spotify rows keep a choice under their own id. Their catalog match must still
  be resolved, or the picker disappears and the choice cannot be undone.
- Both Android stream caches are checked when read, not only when written, since
  a pick can make an entry wrong later. Refreshing an expired stream of the chosen
  upload keeps the song's own ids and address, since the chosen upload can be a
  song with a choice of its own. Any other upload that replaces a song goes
  through `AudioVersionChoices.standIn` for the same reason. An editorial song
  takes the identity of its fallback only when that upload has no other choice.
- Upload dates are parsed from English text, so the search must force English.
  Use the plain YouTube video filter, since the YouTube Music one leaves most
  listener uploads out.
- Titles are the only hint about the audio. In a live check of 16 Russian songs,
  12 had at least one usable upload. "без мата" marks a clean edit and "без РКН"
  an uncut one.

## Skipping in video mode (issue #1769)

- Resolver cache keys include the chosen video, so preparing the next track under
  its audio id never helps video playback. Playback and prefetch both ask
  `PlaybackSourceSelection`, which is the only place that picks the source.
- `withTimeoutOrNull` alone does not stop a blocking network call. Use
  `lookupWithin`, which binds the cancellation job that `watchPlaybackCancellation`
  listens to, or a 9 second limit can last as long as the client timeout.
- `Deferred.isCompleted` is also true after a cancellation, and awaiting it then
  cancels the caller. Collect partial lookups through `hasAnswered`.
- A skip to the track being prepared keeps that prefetch alive until playback joins
  the same request. Cancelling it first throws the work away.
- YouTube can refuse searches from one address with a 403 that arrives only after
  5 to 10 seconds, while `next` and `browse` still answer in about a second. Never let
  a skip wait for those searches.
- The artist page is the source to use then. Its Videos shelf and the full list behind
  it held the official video for 12 of 12 songs tried. It starts only when the searches
  have not answered in 0.6 seconds, and the list is kept for the artist's other songs.
  Only its first page is read, up to 100 videos.
- `music/get_queue` gives the type of many songs in one call but no paired video, and
  search suggestions offer wrong uploads.
- The picker and the recovery from a broken video still wait for every source.
- Media3 sends no `Range` header for a read from byte 0 with no length. googlevideo then
  paces the file at twice its average bitrate, about 20 to 60 KB/s, and a still video
  needs 9 seconds for its first frame. The same URL with `Range: bytes=0-` came at 1,200
  to 9,900 KB/s in 8 of 8 pairs. `LevyraYoutubeDataSource` adds that header. The desktop
  bridge already asks for bounded ranges.
- "No video for this song" is kept for the session only when the watch page and both
  searches returned something. If a search was refused it is kept for ten minutes.
- Stop the old video before looking up an unknown one. With a known source the
  lookup is instant and the early stop is not needed.

# Levyra extractor field notes

Verified lessons from resolver, catalog and provider work.

## Local builds
- Debug builds have no CI secrets: build with `-PlevyraFdroidBuild=true` so the
  public InnerTube key loads moods, categories, album and playlist tracks.
  Otherwise those screens are empty and look like regressions.

## Matching and resolution
- Catalog tracks without a videoId (Apple charts, editorial lists) go through
  `PlaybackResolver.resolveCatalogTrackIfUnmatched`. Composer prefixes, catalog
  numbers ("H. 8" vs "H8") and non-Latin artist names need normalization and
  romanized comparison; only strict matches are cached.
- Album pages that omit per-track artist or artwork must inherit the album
  header before matching, or the artist becomes "Various Artists" and matching
  fails.
- Exact-artist results use browseId-verified discography only; never pad them
  with name-based text matches.
- With a non-English `hl`, YouTube Music may name the official artist in another
  script. Accept a localized header when credited names linked to the same
  browseId match the request.
- Never put raw user text in HTTP headers: OkHttp throws on non-ASCII (a Referer
  with a Cyrillic artist name broke every pinned-artist lookup).
- YouTube Music explicit marks arrive as `MUSIC_EXPLICIT_BADGE`; use the shared
  `hasExplicitBadge()` helper in every parser.
- Monthly listeners only. Subscriber counts must never be shown as listeners
  (`audienceIsSubscribers` renders blank).

## High-quality lanes
- JioSaavn lead-artist relaxation is deliberately narrow (creator-role lead,
  album evidence, duration within 2 s, all expected artists credited). Do not
  loosen it without owner input. Outside India responses can carry
  `rights.code=1`; diagnose with `HQ_PROVIDER_*` logcat lines.
- Lossless prefetch: a foreground request tightens the running prefetch
  deadline instead of cancelling and restarting it.
- Before adding a community or third-party lossless lane, run a bounded live
  preflight (search, track, manifest) and implement only if a real stream comes
  back. Shared-account services need explicit owner approval.
- Live lossless tests run with `am instrument` on the device, never
  `connectedAndroidTest`, which uninstalls the app.
- A played track goes back into the queue and the visible lists with its old
  `playbackManifest` (issue #1677). Queue copies have a blank `streamUrl`, so a
  manifest alone never proves a usable stream: check the URL and `isFresh()`
  too. Provider URLs have no `expire=` parameter, so only the manifest knows
  when they expire. A failure after expiry must not quarantine the source.

## Regional catalogs
- YouTube Music mood/genre `params` are identical in every language; titles are
  localized. Apple core genre curators exist only in the `us` storefront.
- Apple has no `ru` new-release album shelves or city pages; storefronts with
  fewer than three city charts fall back to `us`.
- Russian chart titles use "Топ-25:", so chart-title parsing must not assume
  "Top N:".
- `mixed_for_you` needs sign-in; anonymous Home uses the moods-and-genres shelf.
  Featured content follows the network country, not the app language.

## Benchmarks
- Do not run long live import benchmarks: YouTube Music search returns 403
  "unusual traffic". Record traces with `PlaylistTraceRecorder` and compare with
  `PlaylistImportTraceReplayTest`; live runs stay small (about 50 tracks).
- `YoutubeEngineBenchmark` "cold" must clear `playback_source_matches`; the
  Room store restores full manifests, so clearing only `levyra_stream_cache`
  still yields 10 ms resolves. `PlaybackResolver` restores `levyra_stream_cache`
  when it is created, so delete that prefs file before the process starts. Use
  `-e benchmarkKeepPersisted true` to measure the restored path on purpose.
- Count a track as playable only after Media3 advances audio through
  `LevyraYoutubeDataSource`. A bounded byte probe is not enough.

## Stream verification
- IOS-client https URLs without a GVS PO token answer 206 for the first
  part of the file and 403 for anything later, including `bytes=0-`, which is what
  ExoPlayer requests. The Android and desktop probes therefore read the last
  8 KB when the URL carries `clen`.
- The tail 403 follows the guest `visitorData`, not the video or the User-Agent.
  14 of 14 fresh visitors on 2026-12-23 were all-or-nothing across three videos,
  and 4 of them were gated on VISIONOS. The app persists the visitor, so a gated
  user fails on every track (issue #1655). With a confirmed gated visitor the
  VISIONOS `hlsManifestUrl` still served every sampled segment on three videos,
  so video mode must reject the direct URL during resolution to reach it.
- Measured again on 2026-12-25: 14 of 49 usable fresh visitors were gated on
  VISIONOS, with no difference between visitors issued to WEB and to VISIONOS. One
  gated visitor failed 39 of 40 songs while a clean one served all 40. About 1
  song in 40 is exempt and answers 206 for a gated visitor too, so a single
  confirmed song does not prove that the visitor is clean. `ConfirmedStreamClients`
  therefore skips later probes only after two different songs are confirmed.
- `responseContext.visitorData` changes text in the first one or two player
  responses but keeps the same visitor ID, which is the first 17 characters. The
  gate follows the ID. Compare visitors with `visitorIdentity`, never by the
  whole string.
- VISIONOS sends no PO token, so it has its own visitor (`directSession`). Replacing
  the shared visitor would also discard the BotGuard runtime that YouTube Music
  Web needs to rescue the same song. A gated visitor is not a client failure: do
  not lower the client score unless three replacements in a row are gated.
- A refused VISIONOS visitor is replaced and the same song is tried again, at most
  twice. On 2026-12-28, 9 of 40 fresh visitors were gated, so about 1 song in 100
  would still meet three gated visitors in a row. After three replacements without a
  good stream the visitor is kept for five minutes, then replacements start again.
- VISIONOS without a visitor always gets the bot check (12 of 12 requests on
  2026-12-28, PC and phone), so never send the request with a blank one.
- YouTube translates the bot check, and languages in other scripts, such as Russian,
  Arabic and Chinese, contain none of our text markers. On VISIONOS use its shape instead:
  `LOGIN_REQUIRED` without `messages` (private videos have it) and without
  `desktopLegacyAgeGateReason`. The same shape came back for all 52 language codes tested. Do not use
  it for ANDROID_MUSIC, whose plain "Please sign in" also has no `messages`.
- With a visitor, VISIONOS 1.04 accepted 36 of 36 requests from a phone, on new,
  resumed and reused TLS connections. Repeating a request on a new connection adds
  nothing for this client version.
- PO tokens for YouTube Music Web audio, measured on 2026-12-28 with the same URLs.
  Without a token the first 64 KB answered 206 and the end 403. Tokens bound to the
  video ID from the `Create` challenge passed in all 15 runtimes (6 in a phone
  WebView, 9 in desktop Chrome). Tokens bound to the visitor never passed.
- Tokens from the challenge inside a YouTube page need the real user agent of the
  engine. In the phone WebView they passed 1 of 3 runtimes with our desktop user
  agent and 8 of 8 with the native one. The home page is enough, carries the challenge
  in 24 of 24 desktop downloads and weighs about 87 KB on the wire. Building one took
  0.7 to 1.4 s, against 0.4 to 0.7 s for `Create`. One of 6 phone loads had no
  challenge, so the page goes first and `Create` takes over when the page build fails
  or its audio answers 403.
- Checked in the debug app on a phone on 2026-12-29. A cold start with a gated visitor
  replaced it 0.2 s after the refusal and played the same song, 4.3 s from tap to
  audio against 3.6 s with a good visitor and a prefetched song. With two gated
  visitors in a row it took 5.3 s. One or two runs each. The Home prefetch usually meets the refusal before the user taps a song.
  With only WEB_REMIX enabled, the page token served the last bytes of the file (206)
  and the same URL without the token answered 403.
- To repeat it, use a debug app installed only for the test, because deleting
  `levyra.db` also erases its playlists, favorites and history. With the app stopped,
  write a gated visitor into `direct_visitor_data` with `run-as`, delete `levyra.db`
  and the `levyra_stream_cache` preferences, and tap a song about 3 s after launch. A gated visitor answers 206 for the first bytes of a stream and 403 for the last.
- `GenerateIT` can answer 200 with `null` in place of the integrity token. Treat it as
  a failed challenge.
- The cut is not a fixed 1 MB. One gated visitor got 206 at 1 MiB and 403 at
  2 MiB on a 4 MB audio stream, and 206 at 16 MiB and 403 at 32 MiB on a 108 MB
  video. Only the tail is a reliable probe.
- With that same gated visitor the YouTube Web SABR URLs answered 403 on a phone
  for all three videos, and they won the client race before VISIONOS returned
  its HLS manifest. In video mode SABR is the last resort, used only when no
  other client returns a stream.
- Audio and video of one session are gated together. 16 sessions on 2026-12-23,
  4 of them gated, had no mixed result across two audio formats, the highest and
  the lowest video of three tracks. One audio probe per client is enough, and a
  confirmed client can skip it for a while.
- The VISIONOS HLS master lists one video-only playlist per resolution and a
  separate audio playlist. Media3 plays the two merged, so they feed the normal
  quality ladder. Dubbed tracks mark no audio as DEFAULT, so pick the original
  from `YT-EXT-XTAGS` instead of leaving the choice to the player.
- A client race that uses blocking `execute()` waits for the losers, because
  `coroutineScope` cannot finish before them. With `Call.await()` the same phone
  went from 858 and 1157 ms to about 250 ms on two tracks.
- A probe that gets 429 or 5xx says nothing about the URL. Skip the stream for that
  attempt and do not quarantine or cache it (`StreamProbeVerdict.Unavailable`).
- Skip the video probe only after a confirmed audio probe. A timeout, or an attested
  link accepted without a request, proves nothing about the session. The extractor
  mixes streams from several clients, so it always probes the video too.
- POST with a `range=` query parameter, `youtubei.googleapis.com` and `cpn` make
  no difference to that 403.
- Pass the request's network scope to `YoutubeRateLimitCooldown`. A late
  response from the previous network must not reset or replace the current
  cooldown.

## Client health score (PR #1685)
- `ClientHealth.failures` is the only penalty for TRANSIENT failures (timeouts,
  408 and 5xx). They add no block and no streak, so halving `failures` alone lets
  a client that times out on every other track score 99 instead of 50.
- An accepted stream halves successes and failures together once the history
  passes 40 entries. The ratio survives, and a client at 0 successes and 59
  failures is back to 50% after 20 accepted streams instead of 59.
- A resolved stream is not an accepted one. Only `acceptClientStream` may shorten
  the history.

## QuickJS cipher runtime
- QuickJS-NG `JSInterruptHandler` takes `JSContext *`, and stack overflow
  reports `RangeError: Maximum call stack size exceeded`. Classify by that text.
- Cancellation is per evaluation (token). Never reset a shared cancel flag at
  eval start, and keep the deadline active until the result string is converted.
- The PO token runtime still loads WebView. Moving the cipher to QuickJS saves
  about 200 ms of prewarm but is memory-neutral: app PSS rises by roughly what
  the renderer loses.

## WebView startup (issue #1569)
- The first WebView in the process starts Chromium on the main thread,
  including a sync `createWindowContext` binder call to WindowManager. Under
  memory pressure that call took over 5 s and caused an input ANR.
- Call `YoutubeWebViewStartup.await` before every `WebView(...)` constructor.
  It runs `WebViewCompat.startUpWebView` (androidx.webkit 1.16+), which moves
  the startup parts that can leave the UI thread. The rest still runs there.
- Prewarming Chromium at app launch was rejected without measurements: it adds
  memory for every user and hurts the low-RAM devices that hit this ANR.

## Spotify library access (2026-12)

- Official OAuth PKCE needs no client secret, but a Personal-tier app serves only
  its owner (Premium) plus five allowlisted users, and the Business tier needs a
  registered business with KYB. A public build cannot ship one shared Client ID
  for every user, so Levyra reads the account data export instead
  (`YourLibrary.json`, `Playlist*.json`, or the ZIP).
- Spotify's terms forbid storing Spotify content indefinitely and require
  deleting a user's data after disconnect. The export import keeps only the
  matched Levyra tracks plus resumable sessions, pruned by age and size.
- Session-cookie token minting and persisted-query hashes get around the access
  model. Do not add them, even though other players ship them.
- Official endpoints if a Client ID path is added later: `/me/tracks` (limit 50),
  `/me/playlists` (limit 50, `items.total` replaces `tracks.total`),
  `/playlists/{id}/items` (limit 100, wrapper has `item`, older `track`).

## AI content disclosure (issue #1475, 2026-12)

- Only the WEB `next` response carries the "Made with AI" disclosure, inside
  `structuredDescriptionContentRenderer.items[].howThisWasMadeSectionViewModel`.
  WEB_REMIX, ANDROID_MUSIC, `player` and `get_queue` do not carry it.
- Match the help link `/answer/15447836`, which stays the same in every UI
  language. The same section also shows "Auto-dubbed" (`/answer/15569972`), so
  the section alone is a false positive.
- Many AI tracks have no disclosure. A missing label means unknown, never human.
  Do not infer AI from words in titles or descriptions.
- `StreamInfo.isSyntheticContentDisclosed` reads the `next` response the
  extractor already downloads, so it adds no request. Related and radio rows have
  no badge, so a track is classified only once it is resolved.
- A `Deferred` reports `isCompleted` before its `invokeOnCompletion` handlers run. A map cleaned only by such a handler can still hand out the settled lookup, so any path that invalidates a result must drop the settled entry itself. To test that window, wrap the parent `Job` and act in the `ChildHandle.dispose` of the child: it runs between the two (PR #1632).

## Offline download sources (issues #1638 and #1640, 2026-12)

- The ANDROID client on `reel/reel_item_watch` (version 21.03.36) now answers
  with SABR only: no `formats`, and `adaptiveFormats` without `url` or
  `signatureCipher`, only `serverAbrStreamingUrl`. Reel muxed and Reel audio give
  no direct URL, so a Reel-only offline gate blocks every YouTube download.
  Checked again on 2026-12-28: 6 of 6 songs had no Reel audio URL and only one
  had a muxed one, so the playback policy tries `PERSISTED` and `DIRECT` first.
- ANDROID_MUSIC answers `LOGIN_REQUIRED` with "Please sign in" to every anonymous
  `player` request (2026-12-28: 8.10.52 on three hosts and 7.21.50 on one, while
  VISIONOS played the same videos). Keep its `player` capability off; `browse` and
  `next` still use the client. A client turned off in `config/playback_policy.json`
  also changes in `PlaybackCompatibilityPolicy.bundled()` and in the matrix of
  `scripts/youtube_canary.py`, with a new `revision`.
- A refresh inherits every client the remote policy leaves out from the policy
  active on the device; loading the cached copy inherits from the bundled one. To
  turn a client back on, publish a higher `revision` with its capability set to
  `true`; leaving the client out keeps it off.
- Age-restricted videos, checked live on 2026-12-28 without an account: VISIONOS,
  IOS and Reel refuse them. The embedded player returned `OK` for a trailer that
  allows embedding, but refused 7 of 7 music videos, and its stream URL answered 403.
  `desktopLegacyAgeGateReason` marks the age gate in every language and is absent
  from bot checks. Check it first and keep the reason text as a fallback for responses
  without it. Audio still has the `SEARCH` strategy, which looks for another upload of the
  same recording.
- "Please sign in" without a bot check means the client needs an account. The
  resolver passes only the reason text, which maps to `ClientRejected`. Keep the raw
  `LOGIN_REQUIRED` status out of that text: it maps to `LoginRequired`, which touches
  the shared guest session and opens the strategy circuit for other tracks.
- ANDROID_VR adaptive URLs carry neither `ratebypass` nor `pot` and answer 403
  to a plain range request. They stay rejected for downloads.
- The offline resolver still finds a complete M4A audio stream from YouTube Music
  Web with a `pot` parameter. `isAllowedOfflineYoutubeSource` accepts a Reel
  source or a `pot`-attested audio-only MP4 on a trusted googlevideo host.
- The offline resolver races must close only on what that gate accepts, through
  `isAttestedOfflineAudio`. Closing on any complete MP4 let the `ratebypass`
  extractor stream or a muxed URL cancel the `pot` Web Music client after 2.5 s,
  and the pipeline then rejected it at 4%. Reuse of a provided stream checks
  `isAllowedOfflineExportSource` for the same reason.
- A single open-ended request for a `pot` audio URL is paced by googlevideo:
  2.7 MB took about 53 s through the continuous prefetch. The same kind of source
  fetched as 1 MB `range` chunks over 4 connections finished 3.5 MB in about 4 s
  on the emulator, so `pot` sources skip the prefetch and use parallel ranges.
- The download preset is a request, not a result. After every export the saved
  message reports the tier, codec and kbps of the stream actually written, from
  `Track.deliveredDownloadQuality()`, so a 48 kbps fallback reads as Data saver.
- Parallel range downloads resume after a pause when resumable downloads are on.
  `ParallelRangeJournal` keeps the bytes in `resume-<task>.<ext>.parallel.part`
  and logs each finished range, after an fsync, in the `.id` sidecar under the
  stream identity. A resume fetches only `missingAudioRanges`; another stream
  identity or an I/O failure discards both files. The sidecar stays until the
  export cleanup deletes it with the staged file, so a stop between the last
  range and the commit keeps the finished bytes. A pause during tagging or
  saving keeps `resume-*` staged files too; success, failure or a task cancel
  deletes them. A resume whose staged file no longer has the full length drops
  the journal instead of counting the logged ranges, and assembly only succeeds
  when the journal still covers the whole file. Range writers open the staged
  file without CREATE, so a cleanup delete fails the range instead of
  recreating an empty file.

- 2026-12-20, lossless sources checked live: Arcod moved its stream URL from `api.arcod.xyz/v2/stream/play` to `relay.arcod.xyz/stream`, so a strict URL check reported `MALFORMED_RESPONSE` while the service worked. Jumo rotated its API paths and now answers them with its HTML home page, so it is detached from both provider lists and its code stays. When a source returns `MALFORMED_RESPONSE` on every track, read the raw response before calling it dead.
- 2026-12-20, segmented lossless relay (`LoudlStreams`): the original TIDAL manifest host answered HTTP 500 after 5 to 7 s on 14 of 15 calls, beyond the 4 s lossless lane, so `TidalAudioProvider` asks `loudl.top` first and keeps the old host as fallback. `/api/download` returns one bearer and one `v` cache key per segment, valid about 13 minutes, and session ids look like `tidal:<track>`. The manifest therefore holds plain segment URLs and an OkHttp interceptor signs each request and renews an expired session. Cronet bypasses OkHttp interceptors, so that host must use the OkHttp path, and libvlc cannot send headers per segment, so desktop playback goes through `DesktopDashRelay`. Only 16-bit FLAC is served there. A provider that fails validation looks like a slow source: check the selected provider name in a live run, never only that some FLAC played. A saved track keeps the `file://` manifest URL but loses its `playbackManifest`, so `withoutPreferredLocalStream()` drops that URL and the track is resolved again. The relay attempt has its own budget, 2.5 s for playback and 15 s for downloads, and a timeout starts the cooldown. Signed requests go through `LoudlStreams.callFactory`, which refuses redirects without changing the other streaming hosts.
- 2026-12-27, `loudl.top` User-Agent: the operator saw `okhttp/5.5.1` on robots.txt, `/api/download` and the segment probes, and our player string only on playback segments. `TidalNetwork` sets no User-Agent, and a grant renewal built inside the interceptor starts a new `Request` without the player's headers. `LoudlStreams.intercept` now stamps `LoudlStreams.USER_AGENT` on every loudl request, renewals included, so resolver, probes, offline downloads, playback and desktop all identify the same way.

## Playlist search failures (issue #1686, 2026-12)

- `PlaylistImportCatalog.search` throws `IOException` when both online branches fail, so an outage stays distinct from an empty catalog. Every caller has to handle it. `viewModelScope` has no exception handler, and the replacement search in `PlaylistLibraryController` closed the app this way.
- The search retries and waits for the backoff. Up to 3.2.12 it kept running after the sheet closed, so the failure could arrive on another screen. The last screen in a crash report may not be the one that started the work. The sheet now cancels the search when it leaves the screen.

## Artist page first paint (issue #1714, 2026-12)

- The artist `browse` response already holds the header, top songs and releases
  and arrives in 0.3-0.5 s. Everything else on the page is optional: publish the
  profile right after it and never make the first paint wait for another request.
- The first preview used to await a portrait lookup through `searchEverything`,
  whose client chain allows 14 s per profile and 35 s in total. One slow or
  throttled search kept the page on its spinner with the data already downloaded.
- The artist-filtered search returns the same portrait as the overview search
  (8 of 8 artists checked live), so the lookup uses `postSearchFast`. A child of
  `coroutineScope` in a blocking call still delays the parent after `cancel()`,
  so the parallel lookup keeps its short timeout. When it fails (`null`, not a
  missing match) the full page is published first and only then `postSearch`
  retries with the long timeouts, so only the photo waits.
- Artists opened by name go through `profileFor`, which has to pass `onPreview`
  too. Desktop publishes the same early page from `CatalogRepository.collection`.
- The artist page never holds every song. Android queue and download actions read
  the whole catalog through `allArtistSongs`, desktop through
  `CatalogRepository.artistSongs`; both follow the songs shelf `VL` playlist up to
  500 songs (YouTube caps that playlist at 150). Desktop starts with the shown
  songs and adds the others only while most started songs are still in the queue.
- A Relay host publishes its state every 500 ms, later than the song list can
  arrive. Wait on the state flow (`RelayEngine.awaitRemote`), without a deadline,
  until its queue shows what was just sent; playing or clearing something else, or
  leaving the device, ends the wait. A fixed deadline loses songs on slow Wi-Fi.
- Each Relay device declares how many queue songs it accepts (`max` in `state` and
  `release`, 500 now); a peer that declares nothing accepts 300 and silently cuts
  longer lists, so size what you send with `maxQueue` instead of the constant.
  `Enqueue` lists in `continues` the songs it follows: the host drops it when its
  queue no longer holds most of them, because another controller can replace the
  music before the next state, and takes only what fits. Drop the songs already
  queued before counting the room, on both sides, and keep the rest off a device
  the action did not start on. With `mix` a shuffled
  desktop queue spreads the songs among the upcoming ones. Judge readiness on the
  current link's snapshot, because the engine keeps the old one while it
  reconnects. Frames stay at 1 MiB, because older versions drop the link above
  it: `encode` leaves out the artwork and album of a queue that does not fit and
  shortens the names, except those of `local:` songs, which the other device
  matches by title and artist. A sent command can be lost with the link, so
  the sender waits for the songs in the next state and sends them again; the
  host ignores repeats. A host without `max` cannot check `continues`: it gets
  the whole artist in one command, never a second one. Android
  mixes every `addLast` while shuffled. Never remix with `Shuffle(false)` then
  `Shuffle(true)`: it brings back songs that already played.
- In `OfflineDownloadController` a cancelled job can still be finishing when the
  same song starts again. The new job joins the old one even when it is
  cancelled too (`ATOMIC` plus `NonCancellable`), and a job writes
  `CANCELLED` only while it owns the song and the record is still active. It
  publishes a finished or failed result, and moves the final file, only if it
  was not cancelled. Files of a deleted download go away when its job completes,
  and at the next start every `.part` file no record claims is removed.

## Artists sharing a name (issue #1746, 2026-12)
- The YouTube Music browse id is the artist. Apple Music and Wikipedia can only
  be searched by name, and the first exact name is often another artist, so any
  photo, video or biography taken from them needs evidence. Wikidata rarely has
  the channel id (`P2397`), so compare release titles.
- `include=albums&fields[albums]=name` on the Apple artist search returns
  album names per artist in the same request, for about 4 KB more. Ask for
  two shared titles: Apple files stray singles under the wrong namesake, and one
  match picked an unrelated profile. A name that is unique on Apple is dropped
  only when both sides list Latin titles and share none. Without evidence
  return nothing and keep the YouTube photo. Compare with the full profile, not
  with its preview, which lists fewer releases.
- Check a Wikipedia article on its full text, because `cleanBiography` drops the
  discography. When it names no release, look for namesakes on Wikidata: a
  unique name keeps its article, otherwise try the English article of the same
  entity before rejecting. A Wikidata answer can be HTTP 200 and still hold an
  `error` or no hits: a name is unique only when the search returned the entity
  of the article itself.
- Never store a result found by browse id under the artist name, and never merge
  two search artists that have different `UC` ids.

## Deadline tests
- In the Arcod fallback race only, `HighQualityAudioResolver` keeps 100 ms
  (`ARCOD_RETURN_MARGIN_MS`) to return a ready stream before a playback
  deadline. Tests that ran those deadlines on the real clock failed on
  slow macOS runners (`Fallback` instead of `Selected`). Run them in `runTest`
  with `backgroundScope` and `testScheduler.timeSource` passed as `timeSource`.

## Catalog search
- User-facing search asks only `WEB_REMIX` and `ANDROID_MUSIC` (`catalogOnly`).
  The generic clients answer with ordinary uploads, which must never be listed
  as songs. Playback matching still uses the full chain, because it scores them.
- `YoutubeMusicResilienceClient.search` returns `null` only for a failure. A
  "no results" page comes back as its own root and is not cached. Keep the two
  apart up to `SearchFailure`, or a refused request reads as "No results".
- When every client is cooling down, one is still probed, so search recovers as
  soon as the network does. Only a 429 keeps a client out until its deadline.
- Android Auto shares `searchOverview` with the phone search. It plays the first
  result unseen, so an upload may only reach it as a video.
- YouTube Music can rank a cover above the original. `originalSongsFirst` (nexus,
  used by Android, Android Auto, and desktop) lifts the song whose artist the
  query names and drops labeled covers. With only a title and no label, nothing
  in the answer tells the original apart, so the service order stays.
- Google refuses a YouTube Music search with HTTP 403 and an HTML "Sorry" page.
  The extractor only checked the content type, so desktop showed "Got HTML
  document, expected JSON response" (issue #1756). `YoutubeMusicSearchExtractor`
  now repeats a 403 once on `youtubei.googleapis.com`, which gives the same
  `WEB_REMIX` page and continuation (checked live 2026-12-31), then throws
  `AntiBotException`. Whether that host also answers a refused network was not
  observed. A foreign `Origin` header gets the same 403 page on demand.
- A 403 on the music client version probe says nothing about the version, so the
  built-in one is used. Before, a cold start on a refused host failed with
  `RegexException` before the search was sent. A 2023 version still got 200 on
  2026-12-31, so keeping the built-in one for the session is safe.

## Strategy attribution (issue #1727)
- `PERSISTED` with nothing saved for the song is not a failure. Counting it as one
  put the strategy behind the others for up to 320 minutes and turned the report
  status to `FALLBACK_HISTORY` while playback was fine. `playbackStrategyFailureKind`
  returns `null` for it, so a real failure in that path must add a line to `errors`.
- A first strategy without history keeps its turn, and the others still follow
  their health. `PERSISTED` can stay without history for long now.
- Resolve times on the API 37 emulator, 2026-12-31, five songs: 9 to 21 ms from a
  valid saved source, 440 to 1052 ms for a new song, 1500 to 3211 ms for an expired
  saved source refreshed one resolver at a time. The refresh now uses the same race
  as a new song.
- `SEARCH` runs the other strategies on up to six results, one at a time. Each try
  gets its own row, `SEARCH#2:DIRECT`, numbered because a video id would leak the song.
- Wrap a strategy in `PlaybackResolutionLog.attempt`. An interrupted one then ends as
  `Timeout` or `cancelled`, not `unfinished`. The client rows come from the resilience
  trace, which keeps 80 events, so an older resolution can lose them.
- Run a client through `PlaybackResilienceEngine.traced`. It writes the end of every
  attempt, offline and cancelled ones included. Client penalties stay in the resolver
  and still depend on a validated network.
- `PlaybackAttribution` carries the resolution id and strategy in the coroutine
  context, so client attempts inherit it through the hedge. Work started in
  `resolveScope` does not inherit it: set it inside the launched block.

# Levyra performance field notes

Measured lessons. The rendering rules themselves live in `app/AGENTS.md`
("Rendering performance guard"); this file covers how to measure and what
caused real regressions.

## Measuring
- Jank: physical phone with `benchmarkRelease`, `dumpsys gfxinfo` reset, then 7
  cycles of 3 swipes down and 3 up; compare janky %, p50/p90/p99 and slow draw
  commands. For player open/close the owner does the gestures and the agent
  reads gfxinfo; adb-driven or recorded runs feel slower than real use.
- The emulator is GPU-bound and invalid for jank. The 4 GB AVD degrades after
  hours; recalibrate with a Settings scroll and restart before A/B numbers. Its
  goldfish H.264 decoder fails on motion artwork.
- Accessibility services on the test phone add Compose semantics cost on the
  main thread; note them in any trace comparison.
- First-run memory: use a throwaway Android user (`pm create-user`,
  `install-existing`), keep the screen on (doze blocks network) and a 4 GB AVD.

## Causes found
- Android regex is ICU native: every `Pattern.matcher` and Kotlin
  `Regex.findAll` allocates native memory freed only by GC. Hot normalizers use
  the reusable matcher helper and one `matcher.find()` loop.
- Composing full Home under the onboarding overlay pushed low-RAM phones into
  lmkd kills; gate heavy screens on onboarding end.
- Low-RAM devices: Coil RGB_565 and no smart crop below a 256 MB large heap.
- Low-RAM decisions read `isMemoryConstrainedDevice()`, not
  `ActivityManager.isLowRamDevice` alone: it also covers TVs with 2.5 GB or
  less, where the OEM-set low-RAM flag is not guaranteed.
- Cold start: an `activity-alias` launcher instead of a trampoline activity
  halved cold start on the test phone.
- Startup baseline profile comes only from the startup journey; the release
  startup profile must be smaller than the full one.
- `TextAutoSize` and eager per-card work in long rails cost frames; load
  per-card covers lazily.

## Rules
- Never trade correctness for speed. OOM must not ship on any phone: measure
  heap with `dumpsys meminfo` when a screen loads large data.
- Reproduce small-heap OOM reports on the emulator with `adb root`,
  `setprop dalvik.vm.heapgrowthlimit 128m`, `setprop dalvik.vm.heapsize 128m`,
  `adb shell stop; adb shell start`; restore 192m/576m afterwards.
- The preferences DataStore can reach about 2 MB, mostly `chart_tracks_v2_*`
  (about 48 KB per language and region). Every edit rewrites the whole file.
- Cold start Java heap peak (debug, Mono, 128 MB limit) is about 85 MB used and
  settles near 52 MB; tracks are retained across many lists (editorial, Orbit,
  Spotlight, Compose state), not one cache.
- Startup OOM on 96-128 MB heaps (#1399) came from a fan-out: the curated
  "everyday" shelf launched `moodPlaylists` for every mood at once, and each
  call held a 2.5M-char FEmusic browse JSON plus its parsed tree. Heavy browse
  parses run behind a shared `Semaphore(2)`; never `async` one network-plus-parse
  per item without a bound.
- Home OOM on 128 MB heaps (#1455, #1459) had three sources. Editorial picks
  fetched every Amazon page at once (3-6 MB each, about 20 MB with its string
  and tree); fetches now share a `Semaphore(1)` on Android and desktop. The
  InnerTube client serialized each parsed tree back to a string three times
  (cache, in-flight sharing, marker scan); it now keeps the raw body. A
  generic-client fallback returned an 8.9M-char page with no music renderers
  (about 48 MB on one thread); InnerTube bodies above 6 MiB now fail that
  attempt and the next profile runs.
- `dumpsys meminfo` Heap Alloc near the limit without an OOM is normal GC
  headroom, not retained memory. Judge fixes on OOM/crash counts over several
  runs and on reachable size in a heap dump.
- Validate low-heap fixes on a build without the update screen
  (`-PlevyraFdroidBuild=true`), or Home never composes and the test is void.
- Heap dumps: `am dumpheap` on the burst (about 11 s after cold start), then
  `hprof-conv` and Eclipse MAT 1.17 headless (needs JDK 21) for the dominator
  tree. A dump started during the burst can be killed mid-write; retry later.
- Remote catalogs refreshed on every start use a conditional GET
  (`CacheControl.maxAge(0)` plus the HTTP cache): a 304 keeps the stored
  snapshot and skips the 16 MB parse.
- An infinite `rotationZ` animation on a clipped shape inside a Dialog was the
  prime suspect for a native RenderThread crash on teardown (#1397); keep
  decorative dialog motion finite.
- Native crashes and ANRs never reach the Java crash handler. On API 30+,
  `ApplicationExitInfo` (`REASON_ANR` trace, `REASON_CRASH_NATIVE`) rebuilds
  them as a crash report on the next launch; test with `kill -SEGV <pid>`, not
  SIGSTOP (that ends as a force stop and spams ANR dialogs).
- On API 31+ a `REASON_CRASH_NATIVE` exit carries the tombstone as protobuf
  (`tombstone.proto`) in `traceInputStream`; `formatNativeTombstone` decodes the
  signal, abort message, causes and the crashing and main thread backtraces
  with the SABR `ProtoReader`. Before #1468 native reports said "no trace".
- The raw ANR dump puts `Debug Store`, `CriticalEventLog` and class-loader
  lines before `"main"`, so a head/tail excerpt of the issue URL lost the main
  stack (#1465). `anrTraceWithSummary` puts the subject, main thread frames and
  lock holder chain before the untouched trace; never filter threads by package
  name, release frames are obfuscated. Exit-rebuilt reports read the screen, trail and
  playback state the dead process saved in `crash-reports/sessions/session-<pid>.txt`.
- Heavy-library OOM (#1431, 256 MB heap): `LevyraPersonalOrbit.build` scored
  every fallback candidate against every taste seed with two `intersect` sets
  per pair. With 3,000 favorites one cold minute allocated 9.5 GB, burned about
  4 cores and peaked at 181 MB live on a 192 MB heap. Score through a seed index
  (artist to seeds, album and mood counts), never a candidate x seed loop.
  Same R8 build and data after the fix: 3.8 GB allocated and 92 s CPU (was
  9.6 GB and 232 s).
- Metadata batches must keep list identity for untouched collections. A fresh
  `map` copy of favorites or playlists makes Home rebuild its derived state and
  rewrites every playlist row in Room.
- Reproduce library-size bugs on the `google_apis` (userdebug) AVD: `adb root`,
  pull `levyra.db`, inflate `favorite_tracks`, `playlist_tracks` and
  `playback_queue_items` with Python `sqlite3`, push it back with the app uid
  and `restorecon`. `am dumpheap` then works on the signed release APK, and
  `retrace` from cmdline-tools decodes thread dumps with the release mapping.
- Before trusting a frame-rate vote, run `adb shell dumpsys display` and read
  `hasArrSupport`. The S25+ (One UI, 1440x3120) reports false: a 60 Hz
  `preferredFrameRate` vote still renders 120 frames per second. To cut
  continuous redraw on every device, update state less often instead.
- Settled-screen check: `dumpsys gfxinfo <pkg> reset`, wait 5 s, read
  `Total frames rendered`. Home showed 600 frames for about 40 s after every
  tab switch (title marquees), and the mini player spin kept 120 fps for as
  long as music played. `uiautomator dump` failing with `could not get idle
  state` is the same symptom.
- `gfxinfo framestats` keeps only the last ~120 frames. To capture the frames
  that open a screen, dump within about 1 s of the tap, and check with a
  screenshot that the tap opened the intended screen. Cold-start layouts
  shift, and a blind tap once started playback or opened Podcast instead of
  Settings.
- The first Settings open after a cold start costs about 4 frames of 33 ms:
  first composition plus first shader use. Later opens show 0-1 slow frames.
- ANR reports blocked in `HardwareRenderer.nSyncAndDrawFrame` (#1476): the main
  thread is only waiting for the RenderThread, so the summary now adds the
  RenderThread state and native frames (GPU driver, hwui). App paths under
  `/data/app` are reduced to `<package>/<file>` instead of being redacted,
  because a fully redacted library path hides which library a stuck thread
  belongs to. The GitHub preview keeps the whole summary at the top and the
  runtime/memory tail at the bottom; the middle of the full trace is what gets
  cut.
- Library ANR/OOM (#1536): `LevyraLibraryScreen` rebuilt the whole catalog in
  composition whenever `LibraryViewModel.browse` was still null, while the
  view model built the same snapshot on `Dispatchers.Default`. Reproduced with
  the signed 3.2.9 APK on the 4 GB API 34 AVD (192 MB heap) and an inflated DB
  (5,000 favorites, 20,000 playlist rows, 30,000 listens): tapping Library 4 s
  after a cold start froze the main thread for about 11 s (Davey 15.5 s, 666
  skipped frames) with the heap at 192 of 196 MB. Opening Library after the
  startup burst settled at 77 MB. Show a loader until the view model snapshot
  exists; never build it during composition. A/B on F-Droid R8 builds of the
  same main, 8 runs each: before, 4 runs froze 12-16 s; after, none passed
  5 s. One run after the fix still hit OOM at 192 MB: the startup live set
  (all 30,000 listen events loaded through Room, 40 playlists at 27.5 MB) is
  the remaining small-heap risk. Loading the 365-day `eventsWindow` after
  `mostPlayedTracks` in `refreshListeningPulse` did not help (8 runs: median
  peak 168 MB and 1 OOM, against 143 MB and 0 OOM); only paging or SQL
  aggregation of listen history would shrink that set. Sample `kill -3` every ~1.2 s
  during a freeze and retrace with the release `mapping.txt` artifact of the
  release run: one sample can blame unrelated startup work.
- Library ANR (#1603): the matching 3.2.11 R8 mapping puts the main-thread GC
  wait in Coil's string-to-URI mapping. Set the shared loader's
  `interceptorCoroutineContext` to `Dispatchers.Default` so URI mapping and cache
  key generation run off main. Coil delivers the result outside that context.
- Download ANR (#1559): every track of a batch download ran its own 500 ms
  WorkManager poll that resumed on the main thread and rebuilt `LevyraUiState`
  even when the progress had not moved. A large album saturated the main
  thread on a slow device. Poll on `Dispatchers.IO` and return the same state
  instance when the value is unchanged, so `MutableStateFlow` emits nothing.
- Native-only ANR dumps (#1556): when tombstoned times out, Android writes no
  Java stacks, only `"<process name>" sysTid=N` native backtraces plus a
  `Waiting Channels` list. The main thread is the one whose `sysTid` equals the
  dumped pid, not a thread named `"main"`. `anrTraceWithSummary` now lifts it
  and its waiting channel above the full trace so the GitHub link keeps it.
- Startup OOM after recreation (#1711): each destroyed activity left its
  library in memory next to the reloaded one. `viewModelScope` is cancelled,
  but threads blocked in `getaddrinfo` and CPU-bound ranking keep the old
  `LevyraViewModel` reachable, and `LevyraUiState` holds every favorite and
  playlist track. `onCleared` now drops the state, except `speedDialPins` and
  `interfaceSettings`: saves already running on IO still read those two after
  the scope is cancelled, and an empty state would erase the pins. Capture any
  other state a background save needs before launching it. The coroutine context also
  carries `LevyraMotionScale`, so building it with the activity's
  `contentResolver` retained the whole Compose tree: pass the application one.
  Measured on debug builds, API 37 AVD without working DNS, 256 MB heap,
  8,000 favorites, 40,000 playlist rows, 30,000 listens, four runs each,
  opening and leaving every 5 s: peak 235-262 MB before, 176-218 MB after.
  Reopening every 3-4 s shows no gain, because each cancelled load keeps its
  own lists until its ranking ends; making that ranking cancellable is the
  next step if it returns. The crash stack (Compose semantics) was only the
  allocation that found the heap full. To reproduce, set
  `always_finish_activities` to 1, wait 6 s, then restart the framework: the
  setting is read only at boot. Count `LevyraViewModel` and `Track` in the
  heap dump, because one extra copy right after reopening can be ranking
  still in progress; dump again at rest.
- Stacked `MainActivity` OOM (#1741): the media notification opens a plain
  `MainActivity` intent, while the task root is a launcher alias. With the
  default launch mode Android treats that as a different intent and adds one
  more activity, each with its own `LevyraViewModel` and library. Release
  3.2.12 on an API 37 AVD: five live activities after four taps, the same
  count as the report. `MainActivity` is `singleTask`, and every entry point
  must work through `onNewIntent`. A restart needs `FLAG_ACTIVITY_CLEAR_TASK`:
  with `CLEAR_TOP` the intent reaches the old screen, which then finishes.
  Read `main activity N live` in the report first: more than one means
  stacking, not a leak.

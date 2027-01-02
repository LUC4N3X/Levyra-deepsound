# Levyra desktop field notes

- Every APK feature or fix also ships on Windows, Linux, and macOS in the same PR
  (`desktop/core` for data, `desktop/app` for UI). State any platform limit in
  the PR.
- Shared i18n under `ui/i18n/**` must not import Android-only types, or desktop
  stops compiling.
- VLC owns desktop audio output, so PCM-based features (spectrum visualizer)
  stay Android-only; output-latency compensation still applies.
- Desktop Home follows the Android Default skin sections.
- Logic shared with Android lives as pure Kotlin under `app/src/main/java`
  and is listed one file at a time in `desktop/core/build.gradle.kts`
  (`sharedCatalogSources`, plus `sharedAudioTests` for its test). Example:
  `domain/PlaylistTrackSort.kt` drives playlist sorting on both platforms.
- Do not run `./gradlew :app:...` and `desktop/gradlew check` at the same
  time in one checkout. Both build `modules/audio-dsp`, and the parallel run
  failed `:app:kspDebugKotlin` with `FileNotFoundException` on
  `levyra-audio-dsp.jar!/META-INF/...kotlin_module`. Run them one after the
  other.
- The app icon choice (`DesktopSettings.appIcon`, #1550) reaches every brand
  surface through `LocalLevyraAppIcon`, and `DesktopLauncherShortcuts` keeps
  the OS entries in sync on each start. On Windows it rewrites `IconLocation`
  of the `.lnk` files whose `TargetPath` is the running `Levyra.exe` (Start
  menu, desktop, pinned taskbar), because an MSI update recreates them with the
  default icon. jpackage shortcuts are not advertised, so `TargetPath` is the
  real exe. On Linux it writes a user override of the packaged `.desktop` file
  in `$XDG_DATA_HOME/applications`, marked `X-Levyra-AppIcon`, and only ever
  deletes overrides that carry that key. The installer file keeps the default
  icon: it exists before the user chooses one.
- Shared Compose UI can also come from `app/src/main/java`: list each file
  with `include(...)` in the `sharedAndroidSources` block of
  `desktop/app/build.gradle.kts`. The daily donation goal does this with
  `data/donation/DonationGoal.kt` and `ui/support/DonationGoalVisuals.kt`.
  Such files may use only OkHttp, `org.json`, coroutines and Compose
  Multiplatform APIs, never `android.*` or `BuildConfig`.

## Queue filters and the handoff path (issue #1475, 2026-12)

- `PrefetchPlanner.handoffTrack` and `nextTrack` read the raw next queue item.
  A skip rule added only to `PlayerQueue.advance` still lets crossfade and
  prewarm prepare the filtered track, and it plays during the fade. Apply the
  same skip predicate where the handoff candidate is chosen.
- Content-filter writes go through `JsonFileStore` and can reach a few hundred
  KB, so UI callers launch them on `Dispatchers.IO`.

## Fedora RPM dependencies (2026-12)

- jpackage builds the RPM with no VLC dependency, so `dnf install` succeeded and the app had no libVLC. `packageReleaseRpm` now passes `--linux-package-deps`.
- Compose writes `freeArgs` into the jpackage argfile unquoted. A value with spaces must carry its own double quotes, or jpackage fails with `Invalid Option: [(vlc-plugins-base]`.
- Fedora 43 splits the plugins: `vlc-plugins-base` (mp4, adaptive, opus, https), `vlc-plugins-extra` (mkv/WebM), `vlc-plugin-ffmpeg` (avcodec) and `vlc-plugin-pulseaudio`. All four are in the official Fedora repositories, not RPM Fusion.
- Every Fedora name sits behind `(pkg if vlc-libs)` and the base requirement is the soname `libvlc.so.5()(64bit)`, so other RPM distributions keep their own VLC packaging.
- Verified: `dnf install` on a clean `fedora:43` container pulled the four plugin packages, and `smoke_installed.py` passed every playback and relaunch check. The `fedora` CI job repeats this check.
- GitHub container jobs run as root with `HOME=/github/home`, which belongs to the runner user, so `pulseaudio -D` fails with `Daemon startup failed`. The smoke step exports `HOME=/root` first; reproduced with podman and a HOME owned by uid 1001.
- `publish` attaches the RPM only when the `fedora` job succeeded, the same way the Flatpak is optional.

## Flatpak sandbox (issue #1620, 2026-12)

- Inside Flatpak the session bus goes through xdg-dbus-proxy, which closes a
  client that sends a serial not greater than its previous one (log line
  `Invalid client serial`). dbus-java 5.2.2 takes the serial when a message is
  built, not when it is written, so replies and signals built on different
  threads can reach the socket out of order. Outside Flatpak the bus accepts
  that, and xdg-dbus-proxy 0.1.6 dropped the check, but 0.1.5 on Ubuntu 24.04
  still has it. `LinuxMprisService` therefore uses one method-call thread, emits every
  signal from one collector, and reconnects with backoff when the bus drops.
- `HOST_XDG_CONFIG_HOME` is empty when the host never set `XDG_CONFIG_HOME`,
  while `XDG_CONFIG_HOME` points into `~/.var/app/<id>/config`. Host browser
  profiles are read from `HOST_XDG_CONFIG_HOME`, else `~/.config`.
- The Flatpak keeps its data in the host `~/.local/share/Levyra` through
  `--filesystem=xdg-data/Levyra:create`, like DEB and RPM. `AppPaths.linuxRoot`
  reads `HOST_XDG_DATA_HOME` inside the sandbox for the same reason as above.
- `JFileChooser` is not a portal, so the sandbox only sees folders the manifest
  grants. The manifest grants Music and Downloads.
- `org.freedesktop.Platform` ships no `secret-tool`; the manifest builds
  libsecret so `SecretBox` finds `/app/bin/secret-tool`.
- libebml and libmatroska install into `lib64` by default, and VLC then builds
  without its Matroska demuxer and without an error. The manifest sets
  `CMAKE_INSTALL_LIBDIR=lib`, and CI fails if a required VLC plugin is missing.
- The in-app update check is off in Flatpak; updates come from the next bundle.
- `awaitApplication` builds its recomposer from the caller's coroutine context,
  and windows compose under it. `runBlocking(DesktopMotionScale())` therefore
  reaches every desktop animation; `DesktopMotionScaleTest` checks a real
  window when a display is present.

## Local files screen (PR #1679, 2026-12)

- The desktop `LevyraStrings` constructor sits at the JVM limit of 245
  parameters. Add a label as a getter in the class body that reads the shared
  strings, as `filterFolders` does.
- An `ImageComposeScene` preview needs a `Surface` around the screen. Without
  it the default content color is black and dark theme text disappears.

## Collection history and navigation (PR #1704, 2026-12)

- A collection history snapshot taken while it was still loading has no job
  behind it. `CatalogController.back()` restarts that load.
- `DestinationTrail` keeps the screen Now Playing was opened from, so a visit to
  another screen and back still collapses the player.

## Listening time (2026-12)

- Playback writes to `LibraryStore` can throw when the disk refuses them. In
  `shutdown()` an unguarded write skipped the session save and left the player
  open.
- `library.json` keeps one history entry per track, so repeated plays live in
  `listeningEvents`. That list is capped, so a missing event proves nothing: a
  history entry counts at full track length only when it is not `tracked` and is
  newer than the last event of that track.
- Stream recovery reopens the same song, so it keeps the running event; only a
  new start may call `recordPlayback`. During a crossfade the clock stays on the
  outgoing song, so the total matches real time.
- A launched write can still be queued when the next song starts, and
  `shutdown()` cancels it. Finished plays wait in `unsavedListens` until a write
  succeeds, and `shutdown()` writes what is left.
- On macOS never call `InetAddress.getLocalHost()`: a `.local` name goes through
  multicast DNS, which can block startup for tens of seconds and opens the "find
  devices on local networks" prompt over the window. Use `localHostName()`.
- macOS runners coalesce timers, so tests with 100 ms margins fail there. CI sets
  `kern.timer.coalescing_enabled=0` before the desktop tests.
- macOS Keychain access goes through `/usr/bin/security`, with secrets on stdin.
  The app is ad-hoc signed, so its code hash changes on every update and an
  item owned by the app itself would ask for the password after each one.
- Never add a `RelayPlatform` id. The host signs it in the handshake and older
  clients read an unknown id as `other`, so they reject the signature and cannot
  connect. A Mac keeps `other`, which shows the computer icon.
- To press a media key in a macOS test, build the `NSEvent` through ctypes and
  post its `CGEvent`. The same event posted from JavaScript for Automation
  returned no error and never reached the app.
- Set `apple.awt.fullWindowContent` in the `init` of `SwingWindow`, before the
  native window exists. Compose creates that window in `pack()` and applies the
  size and position after it, so changing the property from the content makes AWT
  report the still tiny frame in between, and on some starts the window stays at
  80x66 in the right position. Waiting for `isVisible` before adding the
  `NSToolbar` did not fix it. The smoke test starts the app 20 times to catch it.
- The Mac app supports macOS 11, but the runners are newer. Check when a system
  tool first shipped before a script uses it: `lockf` arrived in macOS 13, so the
  updater locks with `shlock`, which is there from macOS 11.
- `WindowDraggableArea` reads the pointer when it handles the press. On a slow
  Mac a scripted drag has already moved by then, so pause after the mouse down.
- System play, pause and stop go through `PlaybackController.play`, `pause` and
  `stopFromSystem`. They route to the Relay device first; `stop()` is local only,
  and Relay has no stop command, so a remote stop is a pause.
- When the keyring holds the key of an existing Relay file and does not answer,
  the store keeps its values in memory for that run and leaves the file alone.
  Writing after the key comes back replaced the saved identity and unpaired every
  device. A new install without a keyring uses the key file instead.

- A dragged window follows the pointer, so `detectTapGestures` sees each drag as a tap.
  Two drags within 300 ms zoomed the macOS window until the title bar compared
  the window position at both presses (PR #1717).

## Local YouTube decoder (2026-12)

- `LocalStreamDecoder` matched the synced registry on 45 of 45 real player
  scripts, cold and from its disk cache. Preparing a new player takes about
  2 s on a desktop PC, so `keepReady` does it in the background and the previous
  player keeps answering. A caller never waits: not ready means remote.
- The local self-test accepts a wrong value that looks right. Before a player is
  used, its probe results are compared with the remote decoder. A mismatch keeps
  the remote decoder and is remembered on disk; an unreachable remote is asked
  again at the next refresh.
- With `api.pipepipe.dev` blocked and no local decoder, public tracks still
  played: VISIONOS and ANDROID_VR URLs carried no `n`. The decoder is a safety
  net for clients that need `n` or `sig`, not a fix for a visible failure.
- Made-for-kids videos did not resolve on desktop with or without it: VISIONOS
  answers `UNPLAYABLE` and the extractor returns no direct audio URL.
- A file built on Ubuntu 24.04 can need glibc 2.38. Building in `ubuntu:22.04`
  keeps the requirement at 2.35.
- The analyzer regexes are quadratic on one very long identifier. Pad fake
  player scripts with spaced text, or the test hits the 7 s limit.

## Fedora smoke job flakes (2026-12)

- Both happen with the package built from `main` in a Fedora 43 container, so
  compare the failing step before blaming a change.
- Quit hang, 3 in 147 launch and quit loops: `exit()` runs the libGLX handler,
  which waits for the X11 display lock while its owner is frozen by the JVM exit
  safepoint. `Runtime.halt` takes the same path and does not avoid it.
  `exitDesktop` registers `_exit` with `on_exit` right before leaving, so it runs ahead
  of the libGLX handler. Do not call `_exit` directly: that skips the Java cleanup, and
  the SQLite driver leaves its temporary library behind.
- `Timeout during pause`, 5 in 60 full smoke runs. Likely cause, read in the code
  and not reproduced: libVLC keeps buffering after a seek, and a late `Buffering`
  event replaced the paused status, so MPRIS kept reporting `Playing`.
  `PlaybackController` now ignores `Buffering` while playing or paused.

## Tests that write to a temporary folder (PR #1717, 2026-12)

- `UncaughtExceptionsBeforeTest` blames the wrong test. The real error is under
  `Suppressed` in the HTML report that CI uploads, and it comes from an earlier test.
- A test that runs work on `Dispatchers.Default` must end with `cancelAndJoin()`.
  With `cancel()` alone the folder can be deleted while a store is still saving.

## Startup cleanup of partial downloads (PR #1717, 2026-12)

- The sweep may only trust a download list that names every download. A corrupt or empty
  list is moved to `.invalid`, and the next download saves a new list that decodes fine but
  misses the older ones, so the sweep stays off while an `.invalid` copy exists.

## Android files compiled by desktop (PR #1753, 2026-12)

- `sharedAndroidSources` in `desktop/app/build.gradle.kts` lists the Android files that
  desktop compiles too, such as `SmartOffline.kt`. There `Track` is the Android class and
  some helpers are missing, like the `reasonFor(track)` extension. Check that list before
  a shared file starts using another Android class, and pass a lambda instead.

## WinGet package (2026-12)

- The jpackage MSI installs per user without `ALLUSERS`, so Windows lists it under the machine
  `ARP` view. The manifest has no `Scope`, because `winget upgrade` rejects an installer whose
  scope differs from the installed one.
- `ProductCode` changes with every version and `upgradeUuid` never does. `winget.ps1` reads both
  from the released MSI, so never type them into the templates.
- In PowerShell, assign `$view.Execute()` of the Windows Installer COM object to `$null`. Its
  empty output otherwise joins the returned property, and `winget validate` accepts the leading space.
- The MSI does not contain libVLC. The manifest declares `VideoLAN.VLC` as a dependency.
- A merged `winget-pkgs` pull request is not installable at once. `winget show` found nothing right
  after the first merge, so check it before telling users the package is there.
- The desktop service table in `docs/site/privacy.md` must cover every source the desktop compiles.
  Read the `include(...)` lists in both desktop build files, `providers/`, and the Java extractor,
  which is where `api.pipepipe.dev` lives.
- YouTube Music sign-in on Windows: Google rejects the login ("This browser or app may not be
  secure") in any browser started with `--remote-debugging-port`, even with nothing attached
  to the page. `BrowserWindowSignIn.kt` therefore signs in through a plain window on a throwaway
  profile, closes it with `WM_CLOSE` once the title shows YouTube Music so the cookies reach disk,
  then reopens the same profile `--headless=new` with DevTools to read them. Verified live with Edge
  and Chrome on 2027-01-01: `account_menu` answered 200 with the captured cookie.
- The headless reader listens on a loopback DevTools port for the second or two it lives. Other
  Windows accounts on the same machine can reach loopback, and `--remote-debugging-pipe` needs
  inherited handles that `ProcessBuilder` cannot pass, so keep the reader's lifetime minimal.
- Each launch writes the browser PID, start time and executable to `levyra-browser` in the profile,
  so the startup sweep can stop a browser a crash left running before it deletes the locked profile.
  The start time matters because Windows reuses PIDs, and after a reboot the same PID can belong to
  the user's own Edge or Chrome at the same path.
- The sweep runs only on Windows, where `%TEMP%` belongs to one user and the sign-in window exists.
  On Linux `/tmp` is shared, so another account could plant a `levyra-sign-in*` record there.
- Chromium keeps `Network/Cookies` exclusively locked on Windows while it runs, so the profile
  cannot be polled from disk during sign-in.
- On Windows `ProcessHandle.info().commandLine()` is empty for processes Levyra did not start.
  Check leftover browser processes with `Get-CimInstance Win32_Process`.
- Compose `FilterQuality.Medium` picks one mipmap level, rounded down, so a logo drawn at a quarter
  of its size skips pixels and its edges turn jagged. Brand images go through `TrilinearPainter` in
  `LevyraDesktopResources.kt`, which blends two levels.
- On Linux the window class must equal the launcher file name (`levyra-Levyra`, or `FLATPAK_ID`), or
  the desktop shows a second entry with a small icon. AWT derives it from the main class and has no
  public setter, so `LinuxDesktopIntegration` sets `awtAppClassName` and the Linux package opens
  `sun.awt.X11`. Measured with `xprop` on a live window under WSLg on 2027-01-02.
- GDI+ uses `0D0B0C` as its own transparency key, so `CopyFromScreen` and `PrintWindow` into a
  `System.Drawing.Bitmap` turn that exact color into a hole. The player bar gradient crosses it on a
  red cover. Capture with `java.awt.Robot` before treating such a block as a rendering bug.
- AWT applies `minimumSize` in physical pixels on Windows, so at 130% scaling a 960x640 minimum
  allows 738x492 dp. `WindowsCaption` multiplies the limits by the window DPI in `WM_GETMINMAXINFO`.
- `DropdownMenuGroup` casts a shadow that the popup clips to a rectangle. Keep it at 0 dp and give the
  items the same container color as the group, because their default tone differs in the light theme.
- Desktop screens stay Material 3 Expressive and keep the phone app's look: evolve them, never replace it.
- `JsonFileStore` drops null fields, so a nullable setting with a non-null default comes back as the
  default after a restart. Use an enum, and set the new-install value in `SettingsStore.create`.
- In `build.gradle.kts` the bare name `OperatingSystem` is Gradle's `org.gradle.platform` type, which has
  no `current()`. Check `System.getProperty("os.name")` instead. Only CI compiles the build script.

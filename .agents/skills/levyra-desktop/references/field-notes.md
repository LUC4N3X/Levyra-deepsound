# Levyra desktop field notes

- Every APK feature or fix also ships on Windows and Linux in the same PR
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

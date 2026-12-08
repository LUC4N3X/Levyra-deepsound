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

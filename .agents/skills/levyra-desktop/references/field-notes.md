# Levyra desktop field notes

- Every APK feature or fix also ships on Windows and Linux in the same PR
  (`desktop/core` for data, `desktop/app` for UI). State any platform limit in
  the PR.
- Shared i18n under `ui/i18n/**` must not import Android-only types, or desktop
  stops compiling.
- VLC owns desktop audio output, so PCM-based features (spectrum visualizer)
  stay Android-only; output-latency compensation still applies.
- Desktop Home follows the Android Default skin sections.

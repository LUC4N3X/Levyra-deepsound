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
- Cold start: an `activity-alias` launcher instead of a trampoline activity
  halved cold start on the test phone.
- Startup baseline profile comes only from the startup journey; the release
  startup profile must be smaller than the full one.
- `TextAutoSize` and eager per-card work in long rails cost frames; load
  per-card covers lazily.

## Rules
- Never trade correctness for speed. OOM must not ship on any phone: measure
  heap with `dumpsys meminfo` when a screen loads large data.

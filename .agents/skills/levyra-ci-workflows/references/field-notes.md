# Levyra build and CI field notes

## Gradle
- The Compose and Coil AARs in #1600 and #1601 require Android SDK 37.1
  for compilation. Install both 37.0 and 37.1 in Android jobs because the
  library modules still compile with 37.0. The APK keeps minSdk 26 and
  targetSdk 37. The F-Droid renderer also accepts the 37.0-only command in
  templates selected for retries of earlier releases. Use the existing
  whitespace marker for the line break that `fdroid rewritemeta` emits in
  the two-platform prebuild command.
- Never pass `--no-daemon`; keep the daemon warm and reuse the same checkout.
- If Gradle reports "The supplied javaHome seems to be invalid" after a JDK
  update, an idle daemon still points at the removed JDK: stop the stale Gradle
  and Kotlin daemons and move the stale `~/.gradle/daemon/<version>/registry.bin`
  aside.
- Never pipe Gradle into `tail`/`grep` when the exit code matters: redirect to a
  log file and print the exit code first, then confirm the APK timestamp.
- Kotlin daemon OOM on large compiles: `-Pkotlin.daemon.jvmargs=-Xmx8g`, or
  in-process compilation with a larger `org.gradle.jvmargs`.
- Worktrees cannot copy `local.properties`; export `ANDROID_HOME` instead.

## Quality gate
- Run `scripts/ai_quality_gate.py` with Python 3.11+ (3.14 here); 3.10 fails on
  `tomllib` and looks like a real failure.
- The gate flags parameters whose names look like credentials (a key-typed
  parameter named after a private key); rename them, never weaken the gate.
- The Stop audit needs a plain `git diff` after the last edit; a command
  containing `--check` does not count as a diff review.

## Reviews
- CodeRabbit CLI: `coderabbit review --agent --uncommitted` (the old `--plain`
  flag is gone).
- Greptile re-reviews a draft PR only when asked (`@greptileai review`); reply
  to each thread with the fixing commit and the concrete change.
- CodeFactor runs detekt beyond method complexity: on #1706 it reported `UnnecessaryParentheses` for same-precedence arithmetic (`(a % b) * c`, `(a / 2) * w`) and for an infix call inside `in` (`(x ushr 24) in 40..215`), while parentheses that clarify bitwise infix chains (`(c shr 16) and 0xFF`) passed. Before pushing Kotlin, remove parentheses Kotlin precedence already implies, and read the check-run annotations (`gh api --paginate repos/<repo>/check-runs/<id>/annotations`) for the full list.
- CodeFactor's complexity count can exceed detekt 1.23.8: one method scored 14 locally and 16 there, for an unknown reason (detekt already counts `?:`, `&&` and `||`). Keep changed methods at 13 or lower locally.
- CI failures in plugin resolution (for example KSP) can be environmental;
  retrigger before changing code.

## Git hygiene
- The Gradle 9.9.4 Dependabot update in #1602 rewrote both Windows wrappers
  with CRLF without changing their commands. Keep the scripts normalized to
  LF in Git so the branch passes `git diff --check` on Linux.
- Parallel sessions share the main checkout: use one worktree per task.
- Never `git stash` in a worktree; use a throwaway detached worktree to test a
  clean base.
- Bash heredocs containing apostrophes break the command hook here; write files
  with an editor tool or a script file instead.
- `release-apk.yml` runs on every push to `main` that touches
  `gradle.properties` or `docs/RELEASE_NOTES.md`. Keep feature flags and
  endpoint URLs out of `gradle.properties`: use a `buildConfigField` in
  `app/build.gradle.kts` or a Kotlin constant, so a config change does not
  start a release build.

## Issue assistant
- GitHub Models was retired on 2026-07-30. `models.github.ai` now answers
  `200 text/plain` `OK` to every path, so the model call never produced a
  reply. The issue assistant now sends a fixed acknowledgment only. It must
  not ask for details, classify reports, infer diagnoses, or promise fixes.
  The maintainer handles follow-up. Keep the existing author filters, dry-run,
  trusted comment markers, and duplicate protection.
- `blank_issues_enabled: false` only hides the blank option in the issue
  chooser. A direct `issues/new?template=&title=...&body=...` link still opens
  a prefilled blank issue for non-members (checked 2026-12-10 on a repository
  with blank issues disabled), so the in-app crash report link keeps working.

## Following a release from another workflow (PR #1760, 2026-12)

- CodeFactor reports `workflow_run` as `dangerous-triggers`, and a release created with
  `GITHUB_TOKEN` fires no `release` event. `winget.yml` therefore polls on `schedule`.
- A scheduled publisher must count closed pull requests as already sent, or it reopens a rejected
  one every day. Only a manual run passes `-RetryClosed`.
- The `windows-latest` image ships WinGet 1.11.510, where `winget validate` fails on 1.28
  manifests with a schema header warning. The workflow installs the current WinGet first.
- With `--manifest`, WinGet finds an installed app by `ProductCode` or Id, never by
  `UpgradeCode`, so `winget upgrade --manifest` cannot see an older MSI version. The workflow
  installs the new manifest over the old one; `winget upgrade` needs the published package.

## Planted bugs (2026-12-31)
- Five bugs were planted in playback, queue and import code. Existing tests caught
  the retry limit, the hidden queue read error and the unsafe playlist link. Nothing
  caught a playlist id saved after the playlist was written, or a `player` file that
  imported a view model. Both now have a check.
- `pr-check.yml` does not run the `modules/nexus` tests. `desktop/core` compiles them
  into its own test source set, so they run in the desktop workflows.
- The nightly YouTube canary workflow ends green even when `youtube_canary.py probe`
  decides `blocked`, so run conclusions say nothing about YouTube. Read the decision
  from the run log. All 100 runs from 2026-12-11 to 2026-12-31 decided `blocked` and
  the baseline was never seeded. The required probe that fails is `iframe-api-demo`;
  `stable-music-video` passes. Per-probe results are in `observation.json` inside the
  run artifact, not in the log.

## F-Droid pickup (2026-12)

- The live fdroiddata recipe checks tags with `^fdroid-[\d.]+$` since 2026-12-25, when F-Droid
  skipped 3.2.13, which never got a reference APK. `fdroid-<version>-r6` does not match and still
  hosts the APK that `Binaries` downloads, so the release job adds a plain `fdroid-<version>`
  tag after it has verified the published APK.
- Read the live recipe before trusting our template. F-Droid maintainers edit it in their own
  merge requests, and `https://gitlab.com/fdroid/fdroiddata/-/merge_requests/<id>/discussions.json`
  shows the review without a login.
- The first F-Droid job failed to find `org.jetbrains.kotlin.plugin.compose` on 3.2.13 and 3.3.0,
  and the same source resolved on a later run. The cause is unknown. The job resolves plugins with
  three attempts before it writes the signing key, so a real compile error is never retried.
- `gh release create` answered 403 for 3.2.13 in a run where main had newer workflow files than the
  release commit. The link is likely, not proven. Finish the F-Droid release before merging
  workflow changes.

# Levyra build and CI field notes

## Gradle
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
- CodeFactor reports only method complexity; check check-run annotations first.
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

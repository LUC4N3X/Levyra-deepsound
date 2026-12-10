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
- Parallel sessions share the main checkout: use one worktree per task.
- Never `git stash` in a worktree; use a throwaway detached worktree to test a
  clean base.
- Bash heredocs containing apostrophes break the command hook here; write files
  with an editor tool or a script file instead.

## Issue assistant
- GitHub Models was retired on 2026-07-30. `models.github.ai` now answers
  `200 text/plain` `OK` to every path, so the model call never produced a
  reply. The owner chose rule-based replies only, and `issue_assistant.mjs`
  no longer calls a model. `buildReply` must read the title too: app crash
  reports put the version in the title and carry logs and device in the body.
  An attached video or screenshot counts as reproduction evidence, so the
  reply asks only for the version and device it still lacks.
- `blank_issues_enabled: false` only hides the blank option in the issue
  chooser. A direct `issues/new?template=&title=...&body=...` link still opens
  a prefilled blank issue for non-members (checked 2026-12-10 on a repository
  with blank issues disabled), so the in-app crash report link keeps working.

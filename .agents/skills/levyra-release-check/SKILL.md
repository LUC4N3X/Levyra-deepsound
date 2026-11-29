---
name: levyra-release-check
description: Automatically use for Levyra pre-merge/pre-release validation, Android emulator or physical-device runtime verification, versions, signing, builds, packaging, artifacts, checksums, workflows, secrets, release-note authoring, and truthful manual evidence.
---

# Levyra release validation workflow

## Required context

1. Read the root `AGENTS.md`, `app/AGENTS.md`, `desktop/AGENTS.md`, and `.github/AGENTS.md` as applicable.
2. Read `.agents/claude/rules/testing-release.md`.
3. Read `docs/ai/RELEASE_NOTES_STYLE.md` whenever preparing, rewriting, reviewing, or publishing release notes.
4. Load `.agents/skills/levyra-humanizer/SKILL.md` whenever authoring or rewriting release notes, Fastlane changelogs, release descriptions, or other product-facing release prose.
5. Inspect the complete diff, version files, build configuration, signing inputs, release workflows, artifact paths, and release notes.

## Boundaries

Do not change versions, publish, tag, merge, upload, or release unless those actions are separately and explicitly authorized.

Android, Windows, and Linux use `levyraVersionName` from the root `gradle.properties`. Android uses `levyraVersionCode` for APK upgrades.

Verify the `v<version>` APK release, then attach Windows and Linux packages built from the same commit. The initial 3.2.5 Desktop packages use the commit enabling the shared release.

## Release-note authoring contract

Treat release notes as a product-facing artifact, not a generated commit summary.

Follow `docs/ai/RELEASE_NOTES_STYLE.md` as the canonical Levyra editorial contract, then apply `levyra-humanizer` in embedded mode as the mandatory final prose pass.

Authoring order:

1. build the factual release story from the current repository, merged changes, version wiring, and direct validation evidence;
2. write the release notes in Levyra's product voice, preserving every workflow-required heading and exact version field;
3. run `levyra-humanizer` over the user-facing prose to remove AI-sounding patterns, filler, inflated claims, repetitive structure, stock wording, forced punchlines, unnecessary bold, and chatbot artifacts;
4. compare the humanized result against the factual draft and restore any claim, caveat, version value, validation detail, Markdown target, or required heading that was accidentally changed or removed;
5. read the complete final notes once as a user and once as a release reviewer before publication.

The Humanizer pass may rewrite prose and paragraph structure, but it must not:

- invent or strengthen facts, validation, compatibility, privacy, migration, performance, signing, or publication claims;
- remove a real limitation, failed check, blocked check, unperformed test, or compatibility caveat;
- alter `# Levyra <version>`, `## Highlights`, `## Validation`, `## Versioning`, `## Upgrade notes`, `## Final note`, version name/code lines, code blocks, Markdown link targets, hashes, artifact names, commands, or machine-required text;
- turn technical evidence into marketing language;
- erase intentional Levyra house style merely because a generic Humanizer pattern would normally avoid it. In particular, the `✦` section marker is an allowed Levyra editorial convention when used sparingly and consistently.

Follow these editorial rules:

- write natural, professional English that sounds human rather than AI-generated;
- open with what the release changes for users, not commit counts, hashes, PR numbers, or file wiring;
- group meaningful changes into reader-facing sections and prefer `## ✦ ...` headings for those sections when the release benefits from them;
- explain both what changed and why it matters in ordinary use;
- keep low-level architecture detail only when it explains reliability, compatibility, privacy, performance, or a deliberate design choice;
- keep exact commit ranges, SHAs, test inventory, workflow responsibilities, and unperformed checks in `## Validation`;
- preserve the exact workflow-required headings `## Highlights`, `## Validation`, `## Versioning`, `## Upgrade notes`, and `## Final note`;
- keep Fastlane changelogs compact and user-facing instead of duplicating the full GitHub release body;
- never invent validation, device evidence, compatibility, privacy, migration, or publication claims to make the release sound stronger.

Before publication, read the complete release notes once as a user. Rewrite any section that still reads like `git log`, an internal engineering ticket, a mechanical list of commits, or generic AI product copy.

## Validation checklist

- inspect repository status/diff for unrelated edits, conflict markers, secrets, keystores, APKs, ZIPs, generated output, and private configuration;
- verify version changes are intentional, monotonic, and limited to the requested platform;
- verify release notes follow `docs/ai/RELEASE_NOTES_STYLE.md` and `levyra-humanizer`, remain truthful, and match the current repository;
- compare the pre-humanizer and post-humanizer factual claims when release prose was rewritten;
- run focused tests first;
- run the applicable Android or Desktop wrapper checks when the environment supports them;
- verify signing and API inputs are supplied only through approved local or CI mechanisms;
- compare workflow changes with existing Android release, Desktop release, F-Droid, extractor sync, duplicate guards, and artifact conventions;
- verify package names, filenames, checksums, update metadata, release tags, and expected output paths;
- distinguish CI evidence, local evidence, emulator/device evidence, and unperformed checks.

## Android emulator and device evidence

When an Android change needs runtime verification, prefer semantic, reproducible interaction over screen-coordinate automation.

- Confirm `adb`, the intended SDK/JDK, the connected target, and the exact app/build variant before testing.
- If more than one device or emulator is connected, select the serial explicitly; never assume the first target is correct.
- Separate build, install, launch, interaction, log inspection, and final-state evidence so a successful earlier step is not mistaken for end-to-end success.
- Prefer UI hierarchy, resource IDs, visible text, and accessibility/content descriptions for navigation and assertions. Use raw coordinates only when no stable semantic target exists, and record that limitation.
- Capture focused logcat for the app/process around the reproduction window. Compact repetitive success noise when useful, but keep complete failure, crash, stacktrace, security, and exact-reproduction evidence available raw.
- For playback changes, verify the exact affected path (song/audio mode, native-video mode, queue transition, background/foreground, notification, or other relevant behavior) rather than treating a successful app launch as playback validation.
- Emulator success does not prove physical-device, Android Auto, notification, Bluetooth/media-key, battery, OEM, or hardware-decoder behavior. Report each category separately.

## Field lessons for local Android evidence

- Drive `com.luc4n3x.levyra.debug` (the debug `applicationIdSuffix`); a release `com.luc4n3x.levyra` may share the device.
- Build local debug APKs with `-PlevyraFdroidBuild=true` so InnerTube search, album and playlist tracks load without CI secrets. Without it, album-track checks are BLOCKED by environment, not app failures.
- Never pipe Gradle into `tail`/`grep` when its status matters: log to a file, print the exit code, and confirm the APK timestamp changed before installing.
- In Git Bash, export `MSYS_NO_PATHCONV=1` before `adb` commands with device paths such as `/sdcard/...`; otherwise they are rewritten to Windows paths.
- Confirm `mCurrentFocus` is the Levyra activity before recording; a stray `BACK` leaves the app and the capture shows the launcher.
- Read playback state per package from `dumpsys media_session`; the first `state=` line may belong to another session.
- Clear text fields with `input keyevent 123` then repeated `67`; `input keycombination` injects stray characters. Close the IME (`mInputShown=false`) before any swipe, or glide typing corrupts the field.
- Levyra requests `FULL_USER` orientation outside PiP, so test phone landscape at the device's normal size with `wm user-rotation lock 1`. Check adaptive tablet layouts separately with `wm size 1600x2560` and `wm density 320`. Reset size, density and rotation afterwards.
- Inject motion with `adb emu sensor set acceleration x:y:z`. The emulator accelerometer reports about every 66 ms, so hold each shake direction about 90 ms. `dumpsys sensorservice` lists registrations with batching and result (`OK`/`BAD_VALUE`).
- Emulator frame time sits near 20 ms at p50 even at rest. Compare `gfxinfo` before and after on the same target and never present emulator jank as device performance.
- Frame-by-frame review: `screenrecord` then `ffmpeg -vf "fps=30,crop=...,tile=12x6"` contact sheets of the changed region.

## Reporting

List every command/check with its result. A blocked or skipped check is not a pass. Report manual playback, Android Auto, notification, PiP, Windows installer, update, protocol, media-key, and native VLC checks as unverified unless actually performed.

## Field notes

Read `references/field-notes.md` in this skill for wireless adb, DHU, emulator and release-notes procedures verified on Levyra. It holds owner rulings and measured facts; current code and tests still win when they disagree.

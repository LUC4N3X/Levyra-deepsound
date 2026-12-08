# Contributing to Levyra

I maintain Levyra for Android, Windows, and Linux and review pull requests here. You can contribute a bug fix, a translation, documentation, accessibility work, or a UI improvement. You do not need to work on every platform to open a pull request.

## Levyra First Steps

If this is your first contribution to Levyra, start with a small, self-contained task rather than a large change.

### 1. Find a task

- Open the [GitHub Contribute page](https://github.com/LUC4N3X/Levyra-deepsound/contribute) to see tasks ready for newcomers.
- Filter by [`good first issue`](https://github.com/LUC4N3X/Levyra-deepsound/issues?q=is%3Aissue+is%3Aopen+label%3A%22good+first+issue%22) for scoped tasks in documentation, templates, accessibility, and small UI fixes.
- Filter by [`help wanted`](https://github.com/LUC4N3X/Levyra-deepsound/issues?q=is%3Aissue+is%3Aopen+label%3A%22help+wanted%22) if you already know Kotlin, Jetpack Compose, or Compose Multiplatform and want a larger task.
- Translate strings in your browser on [Weblate](https://hosted.weblate.org/projects/levyra/android/) without any local Git setup.
- Check the [contributor roadmap section](../docs/site/roadmap.md#open-to-contributors) to see which project tracks are open to community pull requests.

Before starting on an issue, read its comments to confirm nobody is already working on it, and leave a short note if you plan to take it.

For a small fix, documentation update, translation, or UI polish, you can open a pull request directly. If a change touches playback, audio DSP, stream extraction, Room migrations, security, or multiple modules, open an [issue](https://github.com/LUC4N3X/Levyra-deepsound/issues) or ask in [GitHub Discussions](https://github.com/LUC4N3X/Levyra-deepsound/discussions) before writing code.

### 2. Set up your environment

Fork the repository on GitHub, clone your fork, and add the main repository as `upstream`:

```bash
git clone https://github.com/<your-username>/Levyra-deepsound.git
cd Levyra-deepsound
git remote add upstream https://github.com/LUC4N3X/Levyra-deepsound.git
```

Install only the toolchain needed for the area you plan to change:

- **Android (`app/`).** Install JDK 17 and Android SDK Platform 37. Build with `./gradlew :app:assembleDebug` on Linux/macOS or `.\gradlew.bat :app:assembleDebug` in Windows PowerShell.
- **Desktop (`desktop/`).** Install JDK 21 LTS and VLC 3.0.x / libVLC on Windows or Linux. Run `cd desktop` followed by `./gradlew check` on Linux or `.\gradlew.bat check` on Windows.
- **Documentation (`docs/`, `docs/site/`, `.github/`).** You do not need an Android SDK or JDK. Install `docs/requirements.txt` and run `mkdocs build --strict` when editing pages under `docs/site/`.

Always use the repository's Gradle wrapper instead of a system Gradle installation. See the [development guide](../docs/site/development.md), [desktop/README.md](../desktop/README.md), and [docs/ARCHITECTURE.md](../docs/ARCHITECTURE.md) for platform toolchains and module boundaries.

### 3. Make one focused change

Sync with `upstream/main` and create a dedicated branch:

```bash
git fetch upstream
git checkout -b fix/short-description upstream/main
```

Keep each pull request focused on one problem. Leave unrelated refactors, formatting changes, dependency bumps, file moves, and generated files out of your diff.

Follow the conventions of the module you edit. Preserve existing behavior and user data outside your fix, especially in playback, queues, Room migrations, downloads, playlists, credentials, provider fallbacks, and lifecycle state. Never reset a database or user preferences to simplify an implementation.

For UI changes, follow Levyra's existing spacing, typography, shapes, motion, and accessibility labels. Avoid blocking work on the UI thread and avoid unnecessary recomposition.

The full repository engineering rules live in [AGENTS.md](../AGENTS.md).

### 4. Verify locally

Run the narrowest checks that cover your change first, such as module unit tests, a debug build, or `mkdocs build --strict`.

Before committing and before opening a pull request, run the fast quality gate:

```bash
python3 scripts/ai_quality_gate.py --profile fast
```

CI runs the full validation suite on your pull request. Run `python3 scripts/ai_quality_gate.py --profile full` locally when a maintainer asks for it or when your change touches multiple modules.

For Android changes affecting playback, MediaSession, startup, lifecycle, or memory use, also run `.\scripts\levyra-device-qualification.ps1` in PowerShell when a test device is available.

If a check cannot run in your environment, say which check did not run and why. Only report checks as passed when you ran them and saw them pass.

### 5. Push and open your pull request

Push your branch to your fork:

```bash
git push -u origin fix/short-description
```

Open a pull request against `main` on `LUC4N3X/Levyra-deepsound` and fill in `.github/pull_request_template.md`:

- State what was wrong or missing, what you changed, and what users will see.
- List the exact checks you ran and any checks you could not run.
- Link the related issue (`Closes #123` or `Related to #123`).
- Include before-and-after screenshots or a short recording for visual changes.

If review turns up an unrelated bug or improvement, open a separate issue or pull request for it.

## AI tools

You can use AI coding tools, but you are responsible for every line you submit. Read the generated diff, remove unrelated changes, verify APIs against the codebase, and run the tests yourself. Do not submit invented APIs, proprietary code, or code under an incompatible license. A model saying a change works is not a test.

## Security and licensing

Do not commit tokens, passwords, keystores, signing keys, populated `.env` or `local.properties` files, or user data. Report security vulnerabilities privately through [SECURITY.md](SECURITY.md).

Levyra uses the [GNU GPL v3.0](../LICENSE). Verify that any reused code is GPL-3.0 compatible and preserve required copyright notices and attribution.

Keep all discussions respectful. The [Code of Conduct](CODE_OF_CONDUCT.md) applies across issues, pull requests, and discussions.

# Localization

Levyra's text for Android, Windows and Linux lives in Android XML resource files under `l10n/`. Translators work on Crowdin. Nobody needs to edit Kotlin to add or fix a translation.

Project page: https://crowdin.com/project/levyra

## Translating

1. Open the Crowdin project and pick your language.
2. Translate or review strings in the editor. Context, character limits and placeholders are shown next to each string.
3. Crowdin opens a pull request with the finished translations. A maintainer reviews and merges it.

If your language is missing, ask for it in an issue and a maintainer will add it to the project.

Rules for translators:

- Keep placeholders exactly as they appear: `%1$d`, `%2$s`, `%s`, `%d`, `{name}`, `{count}`. You can move them to fit your grammar.
- Keep `%%` as is. It prints a single percent sign.
- Plurals use the plural forms of your language. Fill every form Crowdin shows.
- Some strings contain product names (Levyra, YouTube Music, Qobuz). Leave those as they are.
- A text that is the same in your language as in English still needs a translation entry. Confirm it as is.

## Layout

```
l10n/
  app/                shared by Android, Windows and Linux
    values/           English source (strings.xml, strings_features.xml, strings_skins.xml)
    values-<locale>/  translations, one folder per language
  desktop/            labels that exist only on Windows and Linux
    values/
    values-<locale>/
app/src/main/res/
  values/             Android system surfaces: widgets, Android Auto, notifications, shortcuts
  values-<locale>/
```

The last folders are normal Android resources because the system reads them directly. They are in the same Crowdin project.

Folder names follow Android qualifiers: `values-pt-rBR` for Brazilian Portuguese, `values-pt` for European Portuguese, `values-b+zh+Hans` and `values-b+zh+Hant` for Chinese, `values-b+he`, `values-b+id` and `values-b+fil` for Hebrew, Indonesian and Filipino. `crowdin.yml` maps each Crowdin language to its folder.

There are 47 languages. English is the source and the final fallback.

## Keys

- Keys are snake_case and start with the feature name: `player_queue_empty`, `core_download_progress_format`.
- Desktop-only keys start with `desktop_`.
- A list of values uses numbered keys: `mood_style_values_0`, `mood_style_values_1`.
- A string with a count has a plain key for the general case and a `_one` key when the singular differs, for example `qobuz_skin_items_count` and `qobuz_skin_items_count_one`. Strings that need real plural rules use `<plurals>`.
- Text inserted by code uses numbered placeholders, `%1$s` and `%1$d`, or named ones, `{name}`, when the text is filled in by hand.

## Adding or changing a string

1. Add the key to the English file in `l10n/app/values/` (or `l10n/desktop/values/` for Windows and Linux only).
2. Read it through the existing accessor in `app/src/main/java/com/luc4n3x/levyra/ui/i18n/`. Packs are loaded by `LevyraL10n.app(code)` and `LevyraL10n.desktop(code)`.
3. Do not write translations by hand. Crowdin picks up the new English string and translators fill the rest. Until then every language falls back to English for that key.
4. Do not add a user-visible string in Kotlin. Text that the system reads directly (a widget label, an Android Auto row, a notification action, a shortcut) goes in `app/src/main/res/values/strings.xml`.

Escaping follows Android rules: `\'` for an apostrophe, `\"` for a quote, `\n` for a line break, `\u0020` (or enclosing double quotes) to keep a leading or trailing space, `&amp;` and `&lt;` in XML. A literal `%` in a formatted string is written `%%`.

## How it reaches the app

A Gradle task, `compileAppL10n` (and `compileDesktopL10n` on desktop), reads the XML at build time and writes one compact binary pack per language. The app opens the pack for the selected language and falls back per key: the language, then the regional base (Brazilian Portuguese falls back to Portuguese), then English. Nothing parses XML at runtime, so there is no startup cost and no new dependency.

Values identical to English are dropped from the packs, so a Crowdin export that fills untranslated strings with English does not grow the APK.

## Checks

- `LevyraL10nParityTest` verifies that every translated key exists in the source file, that placeholders match the English string, that XML is well formed and that all 47 languages resolve every key.
- The build fails on malformed XML or on duplicate keys inside a language folder.
- `node scripts/update-translation-pulse.mjs` rebuilds the coverage graphic from `l10n/`. The README badge workflow runs it when `l10n/**` changes on `main`.

## Crowdin integration

Maintainer notes for the project settings:

- Source language English. `crowdin.yml` at the repository root holds the file mapping.
- GitHub integration in the Crowdin project, branch `main`, service branch `l10n_crowdin`. Crowdin pushes translations to that branch and opens a pull request into `main`. It never commits to `main` directly.
- Credentials are never stored in the repository. The CLI reads `CROWDIN_PROJECT_ID` and `CROWDIN_PERSONAL_TOKEN` from the environment.
- Do not add a GitHub Actions job that duplicates the integration. One sync path avoids duplicate pull requests.

### Protecting existing translations

The export fills untranslated strings with English, and the integration writes that export over the files in the repository. A translation that exists only in the repository, and was never imported into Crowdin, is therefore replaced by English at the next sync. This is what happened in pull request 1538.

- Never edit `values-*` files by hand, and do not merge a pull request that adds translations for source strings Crowdin does not know yet, unless those translations are imported into Crowdin first (Crowdin project, Translations, Upload existing translations, or `crowdin upload translations`).
- Keep `skipUntranslatedStrings` off. Turning it on deletes strings from the exported files instead of protecting them, and the translation pulse script counts the missing keys as untranslated.
- Before enabling or resuming the GitHub integration, and before merging a pull request that touches `l10n/**`, run the guard:

```bash
CROWDIN_PROJECT_ID='<id>' CROWDIN_PERSONAL_TOKEN='<token>' node scripts/check-crowdin-export.mjs
```

It builds an export through the API and compares it with the files in the checkout. It fails when a translation in the repository would become English or disappear, and it prints the affected language, file and key. It needs only Node, writes nothing, and reads the credentials from the environment.

### Context for translators

The project carries its own translator material, so new strings need no extra work beyond a clear key name:

- An AI context description on every string, derived from where the string is used in the Android, Windows and Linux code. Ambiguous one-word strings (`Off`, `Light`, `Source`, `Seek`) carry an extra "Meaning:" line that says which sense the app uses.
- A file description for each source file, and a project description.
- A style guide with the Levyra voice, placeholder and escaping rules, and a glossary of music and product terms (terms the glossary marks as untranslatable, such as the app name, stay in English).
- Screenshots of the app screens, tagged to the strings they show.
- Character limits only on surfaces with a fixed width.

#### Character limits

A limit is enforced as a QA "Length issues" check and blocks translators whose language is longer than English, so it is applied only where text really cannot grow. `scripts/crowdin/limits.json` holds the rules and the reason for each:

- `launcher-shortcut-labels`: 25 characters. `app/src/main/res/xml-v25/shortcuts.xml` uses the same string as short and long label, and launchers cut it.
- `navigation-dock-labels`: 14 characters. The bottom navigation shrinks the label to 9 sp and then ellipsizes, about 67 dp per tab on a 360 dp phone.

Free-flowing text (settings rows, descriptions, dialogs) wraps, so it has no limit. The Crowdin Context Advisor keeps reporting "missing character limits" for those strings. That is intended.

#### Glossary

`scripts/crowdin/glossary.csv` mirrors the Crowdin glossary: one row per English term with description and part of speech. Terms the app must never translate start with "Do not translate; keep exactly as written." To add a term, add a row and run the sync below. Translations of a term are added in Crowdin, not in the CSV.

#### Keeping it in sync

```bash
CROWDIN_PROJECT_ID='<id>' CROWDIN_PERSONAL_TOKEN='<token>' node scripts/crowdin-metadata.mjs report
CROWDIN_PROJECT_ID='<id>' CROWDIN_PERSONAL_TOKEN='<token>' node scripts/crowdin-metadata.mjs sync --apply
```

`report` prints limits, context, glossary and screenshot coverage. `sync` shows what would change and applies it only with `--apply`; `limits`, `context` and `glossary` run one part. `--check` exits with 1 when Crowdin differs from `scripts/crowdin`. Context hints live in `scripts/crowdin/context-hints.json` (by key, key prefix or exact English text) and are appended to the existing AI context once, so running the sync again changes nothing. Existing translations are never touched.

The workflow `.github/workflows/crowdin-metadata.yml` runs `sync --apply` every Monday and when the English files or `scripts/crowdin/**` change on `main`. It needs the repository secrets `CROWDIN_PROJECT_ID` and `CROWDIN_PERSONAL_TOKEN` and skips itself when they are missing. It writes only Crowdin metadata, never the repository or translations, so it does not compete with the GitHub integration.

#### Screenshots

`scripts/crowdin-screenshots.mjs` needs Node, `adb` and a running emulator or phone with the app installed.

```bash
node scripts/crowdin-screenshots.mjs capture --dir .crowdin/screenshots
CROWDIN_PROJECT_ID='<id>' CROWDIN_PERSONAL_TOKEN='<token>' node scripts/crowdin-screenshots.mjs upload --dir .crowdin/screenshots --dry-run
```

`capture` opens Settings and walks through its screens, skipping the ones that change data, sign in, or open another app, and writes a PNG plus the UI tree for each screen. `upload` matches the visible text of each tree with the English strings (placeholders and plurals included) and creates or updates one Crowdin screenshot per file with the strings tagged at their exact bounds. It keeps an existing screenshot when the new capture would tag fewer strings, unless `--force` is passed. Run it again after a UI change. Captures stay in `.crowdin/`, which Git ignores. Screens that show third-party artwork are not uploaded.

Coverage stays below 100% by design: strings that only appear in plural or runtime-formatted text, system surfaces such as notifications and Android Auto, and desktop-only labels need their own captures.

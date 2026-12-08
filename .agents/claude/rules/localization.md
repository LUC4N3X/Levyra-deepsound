---
paths:
  - "l10n/**/*.xml"
  - "crowdin.yml"
  - "gradle/levyra-l10n.gradle.kts"
  - "app/src/main/res/values*/strings.xml"
  - "app/src/main/java/com/luc4n3x/levyra/ui/i18n/**/*.kt"
  - "app/src/main/java/com/luc4n3x/levyra/ui/**/*.kt"
  - "desktop/app/src/main/kotlin/**/ui/**/*.kt"
  - "skins/*/src/main/java/**/*.kt"
---

# Localization

- `l10n/app` (Android, Windows, Linux) and `l10n/desktop` (Windows and Linux only) hold the Android XML sources. Crowdin owns every translation. Read `docs/LOCALIZATION.md` before changing them.
- Add user-visible text as a key in the English file, read it through the accessor in `ui/i18n`, and leave other languages to Crowdin. Never hardcode text in composables or ViewModels and never add per-language Kotlin tables.
- Text that the system reads directly (widgets, Android Auto, notifications, shortcuts) stays in `app/src/main/res/values/strings.xml`.
- Preserve the fallback chain: language, regional base (Brazilian Portuguese falls back to Portuguese), English. Packs are generated at build time by `gradle/levyra-l10n.gradle.kts`; nothing parses XML at runtime.
- Keep placeholders identical across languages. `LevyraL10nParityTest` enforces keys, placeholders, XML validity and the 47 languages.
- Keep the Crowdin mapping in `crowdin.yml` in step with any folder rename.
- Check long text, RTL layout, plural/number formatting, and accessibility labels when the change affects them.
- Do not claim language switching was tested unless it was exercised on a running app or instrumentation environment.
- Never put Crowdin credentials in the repository. The CLI reads them from the environment.

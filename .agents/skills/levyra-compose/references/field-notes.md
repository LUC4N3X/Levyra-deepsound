# Levyra Compose field notes

Hard limits and traps found in Levyra Compose code.

## JVM and ART limits
- `LevyraAppKt` is at the JVM "Class too large" limit. New composables go in new
  files under `ui/`; move code out before adding.
- `LevyraUiState` is at the 255-slot constructor/register limit. Adding a field
  compiles and then fails at startup with `VerifyError`. Put new state in a
  separate `StateFlow`; `LevyraUiStateRegisterBudgetTest` guards it.
- CodeFactor flags methods above about 15 complexity; split helpers early.

## State and lists
- Many `rememberSaveable` values under one composite key restore by position and
  crash when early returns change the order. Split screens so each branch owns
  its saveables.
- Lazy keys must be unique: deduplicate by the same id the list uses as key.
- The Default skin Home renders through the classic `HomeScreen` builder in
  `LevyraApp.kt` and through `studioHomeSections`; add sections to both.
- Shadow elevation on concave expressive shapes caused a RenderThread ANR
  (`computeConcaveShadow`); avoid shadows on those shapes.
- Use `absoluteOffset` where the offset must ignore RTL mirroring.

## Platform compatibility
- ICU on API 26-28 rejects `\p{IsLatin}`; use `Character.UnicodeScript`.
- Wallpaper-derived color and glass blur need explicit fallbacks below API 31.

## Localization
- Copy ships in every supported language (41 codes plus explicit pt-BR).
  `require(keys == supportedLocalizationCodes())` checks fail on a missing code.
- Portuguese and Brazilian Portuguese are different languages. Data-class copy
  is not adapted by `LevyraBrazilianPortuguese.adapt`; provide explicit pt-BR
  values (`.forBrazil(code)`).
- UI copy never names the provider a skin resembles.

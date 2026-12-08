package com.luc4n3x.levyra.ui.i18n

internal val themeStudioKeys: Set<String> = linkedSetOf(
    "themeStudio",
    "themeStudioSubtitle",
    "themeStudioPreview",
    "themeAccent",
    "themeAccentFromPreset",
    "themeAccentBlue",
    "themeAccentGreen",
    "themeAccentIndigo",
    "themeAccentOrange",
    "themeAccentPink",
    "themeAccentCyan",
    "themeAccentPurple",
    "themeAccentYellow"
)

internal fun themeStudioLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, themeStudioKeys)

internal fun themeStudioLocalizationCodes(): Set<String> = supportedLocalizationCodes()

package com.luc4n3x.levyra.ui.i18n

internal val keepScreenOnKeys = setOf(
    "keepScreenOn",
    "keepScreenOnSubtitle"
)

internal fun keepScreenOnLocalizationEntries(code: String): Map<String, String> = coreOverlayEntries(code, keepScreenOnKeys)

internal fun keepScreenOnLocalizationCodes(): Set<String> = supportedLocalizationCodes()

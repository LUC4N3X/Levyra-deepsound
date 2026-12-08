package com.luc4n3x.levyra.ui.i18n

internal val settingsSearchKeys: Set<String> = linkedSetOf(
    "settingsSearchPlaceholder",
    "settingsSearchEmpty"
)

internal fun settingsSearchLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, settingsSearchKeys)

internal fun settingsSearchLocalizationCodes(): Set<String> = supportedLocalizationCodes()

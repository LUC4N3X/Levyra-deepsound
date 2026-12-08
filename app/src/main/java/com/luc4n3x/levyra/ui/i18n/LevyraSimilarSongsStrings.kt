package com.luc4n3x.levyra.ui.i18n

internal val similarSongsKeys: Set<String> = linkedSetOf(
    "startRadio"
)

internal fun similarSongsLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, similarSongsKeys)

internal fun similarSongsLocalizationCodes(): Set<String> = supportedLocalizationCodes()

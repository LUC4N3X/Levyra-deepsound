package com.luc4n3x.levyra.ui.i18n

internal val liquidGlassKeys: Set<String> = linkedSetOf(
    "liquidGlass",
    "liquidGlassSubtitle"
)

internal fun liquidGlassLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, liquidGlassKeys)

internal fun liquidGlassLocalizationCodes(): Set<String> = supportedLocalizationCodes()

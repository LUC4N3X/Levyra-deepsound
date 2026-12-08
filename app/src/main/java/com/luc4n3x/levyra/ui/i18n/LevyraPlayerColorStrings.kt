package com.luc4n3x.levyra.ui.i18n

internal val playerColorKeys: Set<String> = linkedSetOf(
    "playerColors",
    "playerColorsSubtitle",
    "playerColorsDynamic",
    "playerColorsTheme",
    "playerColorsCustom",
    "playerColorsDynamicHint",
    "playerColorsThemeHint",
    "playerColorsCustomHint"
)

internal fun playerColorLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, playerColorKeys)

internal fun playerColorLocalizationCodes(): Set<String> = supportedLocalizationCodes()

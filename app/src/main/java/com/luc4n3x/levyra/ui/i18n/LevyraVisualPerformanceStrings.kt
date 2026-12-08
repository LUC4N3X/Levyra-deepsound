package com.luc4n3x.levyra.ui.i18n

internal val visualPerformanceKeys: Set<String> = linkedSetOf(
    "visualPerformance",
    "visualPerformanceFull",
    "visualPerformanceAuto",
    "visualPerformanceSmooth",
    "visualPerformanceFullSubtitle",
    "visualPerformanceAutoSubtitle",
    "visualPerformanceSmoothSubtitle",
    "playerLyricsShowArtwork",
    "playerLyricsOpenFull",
    "playerLyricsSearching",
    "playerLyricsUnavailable"
)

internal fun visualPerformanceLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, visualPerformanceKeys)

internal fun visualPerformanceLocalizationCodes(): Set<String> = supportedLocalizationCodes()

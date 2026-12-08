package com.luc4n3x.levyra.ui.i18n

private val playerExperienceOverlayKeys: Set<String> = linkedSetOf(
    "introHeadline",
    "introBody",
    "introFeatureSound",
    "introFeatureLyrics",
    "introFeatureOffline",
    "introStart",
    "expandPlayer",
    "collapsePlayer",
    "lyricsFocus"
)

internal fun playerExperienceLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, playerExperienceOverlayKeys)

internal fun playerExperienceLocalizationCodes(): Set<String> = supportedLocalizationCodes()

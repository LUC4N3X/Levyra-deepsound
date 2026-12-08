package com.luc4n3x.levyra.ui.i18n

internal val ambientModeKeys = setOf(
    "ambientLayout",
    "ambientLayoutSubtitle",
    "ambientModeMinimal",
    "ambientModeArtwork",
    "ambientModeSpotlight",
    "ambientModeLyrics",
    "ambientShowClock",
    "ambientShowClockSubtitle",
    "ambientShowTitle",
    "ambientShowTitleSubtitle",
    "ambientShowProgress",
    "ambientShowProgressSubtitle",
    "ambientAmoledBlack",
    "ambientAmoledBlackSubtitle"
)

internal fun ambientModeLocalizationEntries(code: String): Map<String, String> = coreOverlayEntries(code, ambientModeKeys)

internal fun ambientModeLocalizationCodes(): Set<String> = supportedLocalizationCodes()

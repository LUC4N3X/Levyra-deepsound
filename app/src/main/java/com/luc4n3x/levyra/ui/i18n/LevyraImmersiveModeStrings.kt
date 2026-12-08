package com.luc4n3x.levyra.ui.i18n

internal val immersiveModeKeys = setOf(
    "immersiveSection",
    "immersiveHideStatusBar",
    "immersiveHideStatusBarSubtitle",
    "immersiveHideNavigationBar",
    "immersiveHideNavigationBarSubtitle",
    "immersiveFull",
    "immersiveFullSubtitle",
    "immersiveEverywhere",
    "immersiveEverywhereSubtitle"
)

internal fun immersiveModeLocalizationEntries(code: String): Map<String, String> = coreOverlayEntries(code, immersiveModeKeys)

internal fun immersiveModeLocalizationCodes(): Set<String> = supportedLocalizationCodes()

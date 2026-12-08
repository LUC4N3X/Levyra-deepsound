package com.luc4n3x.levyra.ui.i18n

internal val exploreKeys = listOf(
    "exploreMoods",
    "exploreMoodSection",
    "exploreSamples",
    "exploreSamplesSubtitle",
    "exploreSamplesError",
    "exploreSamplesRetry",
    "exploreAfrobeats"
)

internal fun exploreLocalizationEntries(code: String): Map<String, String> = coreOverlayEntries(code, exploreKeys)

internal fun exploreLocalizationCodes(): Set<String> = supportedLocalizationCodes()

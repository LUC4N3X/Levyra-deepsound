package com.luc4n3x.levyra.ui.i18n

private val recapOverlayKeys: Set<String> = linkedSetOf(
    "listeningRecap",
    "recapSubtitle",
    "recapPeriod7Days",
    "recapPeriod30Days",
    "recapPeriod365Days",
    "recapPeriodAllTime",
    "topTracksTitle",
    "topArtistsTitle",
    "topAlbumsTitle",
    "highlightsTitle",
    "streakHighlight",
    "favoriteTimeHighlight",
    "mostActiveDayHighlight",
    "replayHighlight",
    "discoveryHighlight",
    "emptyRecapTitle",
    "emptyRecapSubtitle",
    "openRecap",
    "pulseProPeak",
    "pulseProAverage",
    "pulseProActivity",
    "daypartMorning",
    "daypartAfternoon",
    "daypartEvening",
    "daypartNight",
    "recapStreakMax",
    "recapUnitDays",
    "recapUnitHours",
    "recapUnitMinutes",
    "recapRecentActivity",
    "recapActivityLast30Days",
    "recapCompletionRate",
    "recapRepeatLabel"
)

internal fun recapLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, recapOverlayKeys)

internal fun recapLocalizationCodes(): Set<String> = supportedLocalizationCodes()

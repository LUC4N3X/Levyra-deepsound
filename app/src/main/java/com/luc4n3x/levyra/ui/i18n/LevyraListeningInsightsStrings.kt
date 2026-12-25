package com.luc4n3x.levyra.ui.i18n

internal val listeningInsightsKeys: Set<String> = linkedSetOf(
    "listeningInsights",
    "listeningInsightsSubtitle",
    "insightsPeriod24h",
    "insightsPeriod7d",
    "insightsPeriod30d",
    "insightsPeriod6m",
    "insightsPeriodAll",
    "insightsListened",
    "insightsPrevious",
    "insightsActivity",
    "insightsRhythm",
    "insightsActiveAround",
    "insightsDiscovery",
    "insightsNewTracks",
    "insightsHistory",
    "insightsSearchHistory",
    "insightsToday",
    "insightsYesterday",
    "insightsLoadMore",
    "insightsDetailAvailable",
    "insightsError",
    "insightsEmpty",
    "insightsLifetime",
    "insightsDetailedTimeline",
    "insightsSessions",
    "insightsSessionsShort",
    "insightsSessionAverage",
    "insightsLongestSession",
    "insightsTopGenres",
    "insightsGenreCoverage"
)

internal fun listeningInsightsLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, listeningInsightsKeys)

internal fun listeningInsightsLocalizationCodes(): Set<String> = supportedLocalizationCodes()

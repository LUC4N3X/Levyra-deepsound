package com.luc4n3x.levyra.ui.i18n

internal val librarySortKeys: Set<String> = linkedSetOf(
    "librarySortBy",
    "librarySortDirection",
    "librarySortNewestFirst",
    "librarySortOldestFirst",
    "librarySortLongestFirst",
    "librarySortShortestFirst",
    "librarySortAscending",
    "librarySortDescending",
    "librarySortCustomOrder"
)

internal fun librarySortLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, librarySortKeys)

internal fun librarySortLocalizationCodes(): Set<String> = supportedLocalizationCodes()

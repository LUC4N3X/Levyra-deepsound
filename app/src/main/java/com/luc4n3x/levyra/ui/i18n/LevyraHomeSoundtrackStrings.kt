package com.luc4n3x.levyra.ui.i18n

private val homeSoundtrackKeyOrder = listOf(
    "homeSoundtrackRadio",
    "homeSoundtrackTitle",
    "homeSoundtrackLeadArtists",
    "homeSoundtrackLeadFallback",
    "homeSoundtrackListSeparator",
    "homeSoundtrackListLastSeparator",
    "homeSoundtrackTodayTitle"
)

internal val homeSoundtrackKeys: Set<String> = homeSoundtrackKeyOrder.toSet()

internal fun homeSoundtrackLocalizationEntries(code: String): Map<String, String> = coreOverlayEntries(code, homeSoundtrackKeyOrder)

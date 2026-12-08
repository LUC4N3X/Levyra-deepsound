package com.luc4n3x.levyra.ui.i18n

internal val chartMarketKeyOrder = listOf(
    "chartMarketTitle",
    "chartMarketChange",
    "chartMarketSheetTitle",
    "chartMarketSearchHint",
    "chartMarketSuggested",
    "chartMarketYourRegion",
    "chartMarketAllCountries",
    "chartMarketNoResults"
)

internal val chartMarketKeys: Set<String> = chartMarketKeyOrder.toSet()

internal fun chartMarketLocalizationEntries(code: String): Map<String, String> = coreOverlayEntries(code, chartMarketKeyOrder)

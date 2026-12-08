package com.luc4n3x.levyra.ui.i18n

internal data class CityChartsCopy(
    val title: String,
    val subtitle: String
)

internal fun cityChartsCopy(code: String): CityChartsCopy =
    LevyraL10n.app(code).memo("city_charts") { p ->
        CityChartsCopy(
            title = p["city_charts_title"],
            subtitle = p["city_charts_subtitle"]
        )
    }

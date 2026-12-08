package com.luc4n3x.levyra.ui.i18n

internal data class GenreChartCopy(
    val title: String,
    val subtitle: String,
    val credit: String,
    val loading: String,
    val showAll: String,
    val showLess: String,
    val shelfTitle: String,
    val shelfSubtitle: String
)

internal fun genreChartCopy(code: String): GenreChartCopy =
    LevyraL10n.app(code).memo("genre_chart") { p ->
        GenreChartCopy(
            title = p["genre_chart_title"],
            subtitle = p["genre_chart_subtitle"],
            credit = p["genre_chart_credit"],
            loading = p["genre_chart_loading"],
            showAll = p["genre_chart_show_all"],
            showLess = p["genre_chart_show_less"],
            shelfTitle = p["genre_chart_shelf_title"],
            shelfSubtitle = p["genre_chart_shelf_subtitle"]
        )
    }

internal fun genreChartLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

internal data class GenreChartGenreNames(
    val kpop: String,
    val metal: String,
    val indie: String,
    val jazz: String
)

internal fun genreChartGenreNames(code: String): GenreChartGenreNames =
    LevyraL10n.app(code).memo("genre_chart_genre_names") { p ->
        GenreChartGenreNames(
            kpop = p["genre_chart_genre_names_kpop"],
            metal = p["genre_chart_genre_names_metal"],
            indie = p["genre_chart_genre_names_indie"],
            jazz = p["genre_chart_genre_names_jazz"]
        )
    }

internal fun genreChartGenreNameCodes(): Set<String> = LevyraL10n.appLocales()

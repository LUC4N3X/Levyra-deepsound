package com.luc4n3x.levyra.ui.i18n

internal data class SearchBrowseCopy(
    val browseTitle: String,
    val newReleasesDetail: String,
    val moodsAndGenres: String,
    val levyraPicks: String
)

internal fun searchBrowseCopy(code: String): SearchBrowseCopy =
    LevyraL10n.app(code).memo("search_browse") { p ->
        SearchBrowseCopy(
            browseTitle = p["search_browse_browse_title"],
            newReleasesDetail = p["search_browse_new_releases_detail"],
            moodsAndGenres = p["search_browse_moods_and_genres"],
            levyraPicks = p["search_browse_levyra_picks"]
        )
    }

internal fun searchBrowseLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

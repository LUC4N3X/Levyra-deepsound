package com.luc4n3x.levyra.ui.i18n

internal data class SearchDiscographyCopy(
    val discography: String,
    val album: String,
    val single: String,
    val featuredOn: String,
    val playlist: String
)

internal fun searchDiscographyCopy(code: String): SearchDiscographyCopy =
    LevyraL10n.app(code).memo("search_discography") { p ->
        SearchDiscographyCopy(
            discography = p["search_discography_discography"],
            album = p["search_discography_album"],
            single = p["search_discography_single"],
            featuredOn = p["search_discography_featured_on"],
            playlist = p["search_discography_playlist"]
        )
    }

internal fun searchDiscographyLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

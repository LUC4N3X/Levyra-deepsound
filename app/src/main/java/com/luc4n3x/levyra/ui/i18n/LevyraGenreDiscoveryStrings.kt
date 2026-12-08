package com.luc4n3x.levyra.ui.i18n

internal data class GenreDiscoveryCopy(
    val aboutTitle: String,
    val readMore: String,
    val readLess: String,
    val aboutCredit: String,
    val artistsTitle: String,
    val albumsTitle: String,
    val appleCredit: String
)

internal fun genreDiscoveryCopy(code: String): GenreDiscoveryCopy =
    LevyraL10n.app(code).memo("genre_discovery") { p ->
        GenreDiscoveryCopy(
            aboutTitle = p["genre_discovery_about_title"],
            readMore = p["genre_discovery_read_more"],
            readLess = p["genre_discovery_read_less"],
            aboutCredit = p["genre_discovery_about_credit"],
            artistsTitle = p["genre_discovery_artists_title"],
            albumsTitle = p["genre_discovery_albums_title"],
            appleCredit = p["genre_discovery_apple_credit"]
        )
    }

internal fun genreDiscoveryLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

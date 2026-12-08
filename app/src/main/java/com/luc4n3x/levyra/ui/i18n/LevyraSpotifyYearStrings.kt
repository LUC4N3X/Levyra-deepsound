package com.luc4n3x.levyra.ui.i18n

internal data class SpotifyYearCopy(val topOfYear: String, val topTracks: String)

internal fun spotifyYearCopy(code: String): SpotifyYearCopy =
    LevyraL10n.app(code).memo("spotify_year") { p ->
        SpotifyYearCopy(
            topOfYear = p["spotify_year_top_of_year"],
            topTracks = p["spotify_year_top_tracks"]
        )
    }

internal fun spotifyYearLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

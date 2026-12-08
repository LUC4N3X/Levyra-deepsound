package com.luc4n3x.levyra.ui.i18n

internal data class SpotifyHomeCopy(
    val popularRadio: String,
    val popularAlbums: String,
    val popularArtists: String,
    val latestReleases: String,
    val betterRecommendations: String,
    val chooseDescription: String,
    val chooseArtists: String
)

internal object LevyraSpotifyHomeStrings {
    fun forCode(code: String): SpotifyHomeCopy = LevyraL10n.app(code).memo("spotify_home") { p ->
        SpotifyHomeCopy(
            popularRadio = p["spotify_home_popular_radio"],
            popularAlbums = p["spotify_home_popular_albums"],
            popularArtists = p["spotify_home_popular_artists"],
            latestReleases = p["spotify_home_latest_releases"],
            betterRecommendations = p["spotify_home_better_recommendations"],
            chooseDescription = p["spotify_home_choose_description"],
            chooseArtists = p["spotify_home_choose_artists"]
        )
    }
}

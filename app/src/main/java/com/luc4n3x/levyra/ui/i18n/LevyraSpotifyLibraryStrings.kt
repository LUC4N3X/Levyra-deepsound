package com.luc4n3x.levyra.ui.i18n

internal data class SpotifyLibraryCopy(
    val sortBy: String,
    val recents: String,
    val recentlyAdded: String,
    val alphabetical: String,
    val creator: String,
    val playlist: String,
    val gridView: String,
    val listView: String
)

internal fun spotifyLibraryCopy(code: String): SpotifyLibraryCopy =
    LevyraL10n.app(code).memo("spotify_library") { p ->
        SpotifyLibraryCopy(
            sortBy = p["spotify_library_sort_by"],
            recents = p["spotify_library_recents"],
            recentlyAdded = p["spotify_library_recently_added"],
            alphabetical = p["spotify_library_alphabetical"],
            creator = p["spotify_library_creator"],
            playlist = p["spotify_library_playlist"],
            gridView = p["spotify_library_grid_view"],
            listView = p["spotify_library_list_view"]
        )
    }

internal fun spotifyLibraryLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

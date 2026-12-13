package com.luc4n3x.levyra.ui.i18n

internal data class LocalModeCopy(
    val title: String,
    val subtitle: String,
    val activeBannerTitle: String,
    val activeBannerSubtitle: String,
    val homeTitle: String,
    val tracksCountOne: String,
    val tracksCount: String,
    val albumsCountOne: String,
    val albumsCount: String,
    val artistsCountOne: String,
    val artistsCount: String,
    val permissionTitle: String,
    val permissionBody: String,
    val openAppSettings: String,
    val emptyTitle: String,
    val emptyBody: String,
    val exitAction: String,
    val searchPlaceholder: String,
    val searchEmptyTitle: String,
    val searchEmptyBody: String,
    val searchNoResults: String,
    val recentlyAdded: String,
    val noPlaylists: String,
    val noFavorites: String,
    val sortTitle: String,
    val hiddenFoldersOne: String,
    val hiddenFolders: String,
    val restoreFolders: String,
    val allResults: String,
    val shuffle: String
) {
    fun formatTrackCount(count: Int): String =
        formatSafe(if (count == 1) tracksCountOne else tracksCount, count)

    fun formatAlbumCount(count: Int): String =
        formatSafe(if (count == 1) albumsCountOne else albumsCount, count)

    fun formatArtistCount(count: Int): String =
        formatSafe(if (count == 1) artistsCountOne else artistsCount, count)

    fun formatHiddenFolders(count: Int): String =
        formatSafe(if (count == 1) hiddenFoldersOne else hiddenFolders, count)

    fun formatNoResults(query: String): String =
        formatSafe(searchNoResults, query)

    private fun formatSafe(template: String, arg: Any): String =
        runCatching { String.format(template, arg) }.getOrElse { "$template $arg" }
}

internal fun localModeCopy(code: String): LocalModeCopy =
    LevyraL10n.app(code).memo("local_mode") { p ->
        LocalModeCopy(
            title = p["local_mode_title"],
            subtitle = p["local_mode_subtitle"],
            activeBannerTitle = p["local_mode_active_banner_title"],
            activeBannerSubtitle = p["local_mode_active_banner_subtitle"],
            homeTitle = p["local_mode_home_title"],
            tracksCountOne = p["local_mode_tracks_count_one"],
            tracksCount = p["local_mode_tracks_count"],
            albumsCountOne = p["local_mode_albums_count_one"],
            albumsCount = p["local_mode_albums_count"],
            artistsCountOne = p["local_mode_artists_count_one"],
            artistsCount = p["local_mode_artists_count"],
            permissionTitle = p["local_mode_permission_title"],
            permissionBody = p["local_mode_permission_body"],
            openAppSettings = p["local_mode_open_app_settings"],
            emptyTitle = p["local_mode_empty_title"],
            emptyBody = p["local_mode_empty_body"],
            exitAction = p["local_mode_exit_action"],
            searchPlaceholder = p["local_mode_search_placeholder"],
            searchEmptyTitle = p["local_mode_search_empty_title"],
            searchEmptyBody = p["local_mode_search_empty_body"],
            searchNoResults = p["local_mode_search_no_results"],
            recentlyAdded = p["local_mode_recently_added"],
            noPlaylists = p["local_mode_no_playlists"],
            noFavorites = p["local_mode_no_favorites"],
            sortTitle = p["local_mode_sort_title"],
            hiddenFoldersOne = p["local_mode_hidden_folders_one"],
            hiddenFolders = p["local_mode_hidden_folders"],
            restoreFolders = p["local_mode_restore_folders"],
            allResults = p["local_mode_all_results"],
            shuffle = p["local_mode_shuffle"]
        )
    }

internal fun localModeLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

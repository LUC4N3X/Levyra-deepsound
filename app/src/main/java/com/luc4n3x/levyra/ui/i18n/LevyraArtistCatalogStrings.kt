package com.luc4n3x.levyra.ui.i18n

data class ArtistCatalogCopy(
    val playAllSongs: String,
    val downloadAllSongs: String,
    val cancelDownload: String,
    val cancelDownloadTitle: String,
    val cancelDownloadBody: String,
    val keepDownloading: String,
    val downloadStartedHint: String
)

fun LevyraStrings.artistCatalogCopy(): ArtistCatalogCopy =
    LevyraL10n.app(code).memo("artist_catalog") { p ->
        ArtistCatalogCopy(
            playAllSongs = p["artist_catalog_play_all_songs"],
            downloadAllSongs = p["artist_catalog_download_all_songs"],
            cancelDownload = p["artist_catalog_cancel_download"],
            cancelDownloadTitle = p["artist_catalog_cancel_download_title"],
            cancelDownloadBody = p["artist_catalog_cancel_download_body"],
            keepDownloading = p["artist_catalog_keep_downloading"],
            downloadStartedHint = p["artist_catalog_download_started_hint"]
        )
    }

package com.luc4n3x.levyra.ui.i18n

internal class AppleSearchCopy(
    val hint: String,
    val inCatalog: String,
    val topResults: String,
    val song: String,
    val artist: String,
    val album: String,
    val playlist: String,
    val musicVideo: String
)

internal object LevyraAppleMusicSearchStrings {
    fun forCode(code: String): AppleSearchCopy =
        LevyraL10n.app(code).memo("apple_music_search") { p ->
            AppleSearchCopy(
                hint = p["apple_music_search_hint"],
                inCatalog = p["apple_music_search_in_catalog"],
                topResults = p["apple_music_search_top_results"],
                song = p["apple_music_search_song"],
                artist = p["apple_music_search_artist"],
                album = p["apple_music_search_album"],
                playlist = p["apple_music_search_playlist"],
                musicVideo = p["apple_music_search_music_video"]
            )
        }
}

package com.luc4n3x.levyra.ui.i18n

internal data class MonoPlayerCopy(
    val upNext: String,
    val lyricsTab: String,
    val similar: String,
    val lyricsPreview: String,
    val showLyrics: String,
    val aboutArtist: String,
    val credits: String,
    val mainArtist: String,
    val moveUp: String,
    val moveDown: String,
    val explicit: String,
    val syncedLyrics: String
)

internal object LevyraMonoPlayerStrings {
    fun forCode(code: String): MonoPlayerCopy =
        LevyraL10n.app(code).memo("mono_player") { p ->
            MonoPlayerCopy(
                upNext = p["mono_player_up_next"],
                lyricsTab = p["mono_player_lyrics_tab"],
                similar = p["mono_player_similar"],
                lyricsPreview = p["mono_player_lyrics_preview"],
                showLyrics = p["mono_player_show_lyrics"],
                aboutArtist = p["mono_player_about_artist"],
                credits = p["mono_player_credits"],
                mainArtist = p["mono_player_main_artist"],
                moveUp = p["mono_player_move_up"],
                moveDown = p["mono_player_move_down"],
                explicit = p["mono_player_explicit"],
                syncedLyrics = p["mono_player_synced_lyrics"]
            )
        }
}

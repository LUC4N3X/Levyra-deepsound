package com.luc4n3x.levyra.ui.i18n

internal data class AppleLyricsCopy(
    val lyricsStyle: String,
    val skinDefault: String,
    val originalLyrics: String,
    val autoScroll: String
)

internal const val APPLE_MUSIC_LYRICS_STYLE_LABEL = "Apple Music"

internal fun appleLyricsCopy(code: String): AppleLyricsCopy =
    LevyraL10n.app(code).memo("apple_lyrics") { p ->
        AppleLyricsCopy(
            lyricsStyle = p["apple_lyrics_lyrics_style"],
            skinDefault = p["apple_lyrics_skin_default"],
            originalLyrics = p["apple_lyrics_original_lyrics"],
            autoScroll = p["apple_lyrics_auto_scroll"]
        )
    }

internal fun appleLyricsLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

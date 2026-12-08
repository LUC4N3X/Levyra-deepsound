package com.luc4n3x.levyra.ui.i18n

internal val lyricsShareKeys: Set<String> = linkedSetOf(
    "shareLyrics",
    "shareLyricsContinue",
    "shareLyricsPreviewTitle",
    "shareLyricsPreviewDescription",
    "shareLyricsStyleArtwork",
    "shareLyricsStyleGradient",
    "shareLyricsStyleMinimal",
    "shareLyricsTextOriginal",
    "shareLyricsTextTranslation",
    "shareLyricsShareImage",
    "shareLyricsPreparing",
    "shareLyricsFailed",
    "shareLyricsLineSelected",
    "shareLyricsLineNotSelected",
    "shareLyricsHint",
    "lyricsSyncedStatus",
    "lyricsUnsyncedStatus",
    "lyricsSource"
)

internal fun lyricsShareLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, lyricsShareKeys)

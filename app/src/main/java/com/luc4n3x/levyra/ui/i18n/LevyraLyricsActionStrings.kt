package com.luc4n3x.levyra.ui.i18n

private val lyricsActionOverlayKeys: Set<String> = linkedSetOf(
    "changeLyrics",
    "automaticLyrics",
    "selectVerses",
    "copyVerses",
    "shareVerses",
    "lyricsVersions",
    "lyricsOffsetEarlier",
    "lyricsOffsetLater",
    "lyricsOffsetReset",
    "lyricsTranslationWorking",
    "lyricsTranslationDownloadRequired",
    "lyricsTranslationDownloading",
    "lyricsTranslationUnavailable",
    "lyricsTranslationFailed"
)

internal fun lyricsActionLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, lyricsActionOverlayKeys)

internal fun lyricsActionLocalizationCodes(): Set<String> = supportedLocalizationCodes()

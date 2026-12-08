package com.luc4n3x.levyra.ui.i18n

internal val customLyricsKeys = setOf(
    "customLyrics",
    "addCustomLyrics",
    "customLyricsHint",
    "customLyricsPaste",
    "customLyricsUnsynced",
    "customLyricsInvalid",
    "customLyricsSkipped",
    "customLyricsTooLong",
    "customLyricsRestore",
    "customLyricsRestoreBody",
    "customLyricsFailed"
)

internal fun customLyricsLocalizationEntries(code: String): Map<String, String> = coreOverlayEntries(code, customLyricsKeys)

internal fun customLyricsLocalizationCodes(): Set<String> = supportedLocalizationCodes()

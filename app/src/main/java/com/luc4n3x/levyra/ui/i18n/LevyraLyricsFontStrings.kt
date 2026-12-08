package com.luc4n3x.levyra.ui.i18n

internal val lyricsFontKeys: Set<String> = linkedSetOf(
    "lyricsFontsTitle",
    "lyricsFontsHint",
    "lyricsFontsImport",
    "lyricsFontsImporting",
    "lyricsFontsImported",
    "lyricsFontsReplaced",
    "lyricsFontsInvalid",
    "lyricsFontsTooLarge",
    "lyricsFontsLibraryFull",
    "lyricsFontsFailed",
    "lyricsFontsUnavailable",
    "lyricsFontsVariable",
    "lyricsFontsRename",
    "lyricsFontsReplace",
    "lyricsFontsDeleteTitle",
    "lyricsFontsDeleteBody",
    "lyricsFontsName",
    "lyricsFontsOptions",
    "lyricsStudioSizeHuge"
)

internal fun lyricsFontLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, lyricsFontKeys)

internal fun lyricsFontLocalizationCodes(): Set<String> = supportedLocalizationCodes()

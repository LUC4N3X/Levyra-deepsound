package com.luc4n3x.levyra.ui.i18n

internal val lyricsProviderPriorityKeys: Set<String> = linkedSetOf(
    "lyricsProviderPriority",
    "lyricsProviderPrioritySubtitle",
    "lyricsProviderOrderHint",
    "lyricsProviderEnabled",
    "lyricsProviderDisabled",
    "lyricsProviderMoveUp",
    "lyricsProviderMoveDown",
    "lyricsProviderYoutubeMusic",
    "lyricsProviderLrclibExact",
    "lyricsProviderLrclibSearch",
    "lyricsProviderLyricsPlus",
    "lyricsProviderBinimum",
    "lyricsProviderYoutubeTranscript",
    "lyricsProviderLyricsOvh"
)

internal fun lyricsProviderPriorityLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, lyricsProviderPriorityKeys)

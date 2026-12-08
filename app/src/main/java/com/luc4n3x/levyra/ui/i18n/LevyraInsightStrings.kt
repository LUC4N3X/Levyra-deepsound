package com.luc4n3x.levyra.ui.i18n

private val overlayKeys = setOf(
    "artworkPreview",
    "saveArtwork",
    "artworkSaved",
    "artworkSaveFailed",
    "pulseRhythm",
    "lyricsCalibrate"
)

internal fun insightLocalizationEntries(code: String): Map<String, String> = coreOverlayEntries(code, overlayKeys)

internal fun insightLocalizationCodes(): Set<String> = supportedLocalizationCodes()

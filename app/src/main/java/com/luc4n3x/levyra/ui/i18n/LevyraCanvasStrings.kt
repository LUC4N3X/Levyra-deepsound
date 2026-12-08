package com.luc4n3x.levyra.ui.i18n

private val overlayKeys = setOf(
    "canvasQuality",
    "canvasQualitySubtitle",
    "canvasSource",
    "canvasSourceSubtitle",
    "canvasSourceCommunity",
    "motionArtworkWifiOnly",
    "motionArtworkWifiOnlySubtitle",
    "sharePlaylist",
    "enhanceVideoMetadata",
    "enhanceVideoMetadataSubtitle",
    "recognizeMusic"
)

internal fun canvasLocalizationEntries(code: String): Map<String, String> = coreOverlayEntries(code, overlayKeys)

internal fun canvasLocalizationCodes(): Set<String> = supportedLocalizationCodes()

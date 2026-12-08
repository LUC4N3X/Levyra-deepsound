package com.luc4n3x.levyra.ui.i18n

private val playbackTileOverlayKeys: Set<String> = linkedSetOf(
    "playbackTileLabel",
    "playbackPaused",
    "playbackTileIdle"
)

internal fun playbackTileLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, playbackTileOverlayKeys)

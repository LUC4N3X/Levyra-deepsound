package com.luc4n3x.levyra.ui.i18n

private val overlayKeys = setOf(
    "audioSectionQuality",
    "audioSectionEqualizer",
    "audioSectionSpatial",
    "audioSectionDynamics",
    "audioSectionPlayback",
    "audioResetEqualizer",
    "audioPresetCustom",
    "audioBands"
)

internal fun audioLocalizationEntries(code: String): Map<String, String> = coreOverlayEntries(code, overlayKeys)

internal fun audioLocalizationCodes(): Set<String> = supportedLocalizationCodes()

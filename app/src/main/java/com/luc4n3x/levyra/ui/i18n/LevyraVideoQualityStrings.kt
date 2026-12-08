package com.luc4n3x.levyra.ui.i18n

internal val videoQualityKeys: Set<String> = linkedSetOf(
    "videoQuality",
    "videoQualitySubtitle",
    "videoQualityAuto",
    "videoQualityAutoSubtitle",
    "videoSource",
    "videoSourceSubtitle",
    "videoSourceOfficial",
    "videoSourceEmpty",
    "videoOptions"
)

internal fun videoQualityLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, videoQualityKeys)

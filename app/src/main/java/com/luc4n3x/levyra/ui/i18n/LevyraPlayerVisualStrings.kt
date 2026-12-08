package com.luc4n3x.levyra.ui.i18n

internal val playerVisualKeys = setOf(
    "playerVisualMode",
    "playerVisualModeSubtitle",
    "playerVisualModeArtwork",
    "playerVisualModeCinema",
    "playerVisualModeCanvasImmersive",
    "playerBackground",
    "playerBackgroundSubtitle",
    "playerBackgroundDynamic",
    "playerBackgroundBlur",
    "playerBackgroundDark",
    "playerBackgroundPureBlack",
    "playerBackgroundAurora",
    "playerBackgroundGradient",
    "playerBackgroundReactiveAura",
    "reactiveAuraPresetCalm",
    "reactiveAuraPresetFlow",
    "reactiveAuraPresetPulse",
    "reactiveAuraIntensity",
    "reactiveAuraRecommended",
    "playerVolumeBar",
    "playerVolumeBarSubtitle",
    "enterImmersive",
    "exitImmersive"
) + liveChatKeys + diagnosticsKeys + playerColorKeys

internal fun playerVisualLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, playerVisualKeys)

internal fun playerVisualLocalizationCodes(): Set<String> = supportedLocalizationCodes()

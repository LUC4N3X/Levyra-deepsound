package com.luc4n3x.levyra.ui.i18n

private val overlayKeys = setOf(
    "integrations",
    "apiKeyLabel",
    "sharedSecretLabel",
    "credentialTokenLabel",
    "lastFmApprovalHint",
    "subtitlesOff",
    "subtitlesLabel",
    "lastFmConnected"
)

internal fun integrationLocalizationEntries(code: String): Map<String, String> = coreOverlayEntries(code, overlayKeys)

internal fun integrationLocalizationCodes(): Set<String> = supportedLocalizationCodes()

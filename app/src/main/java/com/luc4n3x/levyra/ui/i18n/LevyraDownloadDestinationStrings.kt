package com.luc4n3x.levyra.ui.i18n

internal val downloadDestinationKeys = setOf(
    "downloadDestination",
    "downloadDestinationSubtitle",
    "downloadDestinationPrivate",
    "downloadDestinationPublic",
    "downloadSavedIn"
)

internal fun downloadDestinationLocalizationEntries(code: String): Map<String, String> = coreOverlayEntries(code, downloadDestinationKeys)

internal fun downloadDestinationLocalizationCodes(): Set<String> = supportedLocalizationCodes()

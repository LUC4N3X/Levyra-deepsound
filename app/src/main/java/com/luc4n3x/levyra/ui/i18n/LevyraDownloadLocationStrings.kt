package com.luc4n3x.levyra.ui.i18n

internal val downloadLocationKeys = setOf(
    "downloadLocation",
    "downloadLocationSubtitle",
    "downloadLocationDefault",
    "downloadLocationReset",
    "downloadLocationResetSubtitle",
    "downloadLocationUnavailable",
    "downloadLocationPermissionFailed"
)

internal fun downloadLocationLocalizationEntries(code: String): Map<String, String> = coreOverlayEntries(code, downloadLocationKeys)

internal fun downloadLocationLocalizationCodes(): Set<String> = supportedLocalizationCodes()

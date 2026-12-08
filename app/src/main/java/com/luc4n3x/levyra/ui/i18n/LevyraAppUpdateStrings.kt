package com.luc4n3x.levyra.ui.i18n

internal val appUpdateKeys = setOf(
    "appUpToDate",
    "appUpdateAvailable",
    "appUpdateCheckFailed"
)

internal fun appUpdateLocalizationEntries(code: String): Map<String, String> = coreOverlayEntries(code, appUpdateKeys)

internal fun appUpdateLocalizationCodes(): Set<String> = supportedLocalizationCodes()

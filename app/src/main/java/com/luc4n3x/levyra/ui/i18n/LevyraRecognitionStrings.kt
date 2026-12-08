package com.luc4n3x.levyra.ui.i18n

private val recognitionOverlayKeys: Set<String> = linkedSetOf(
    "recognitionTitle",
    "recognitionSubtitle",
    "recognitionListenMicrophone",
    "recognitionListenDevice",
    "recognitionCancelAction",
    "recognitionNoMatch",
    "recognitionFailed",
    "recognitionPermissionRequired",
    "recognitionUnavailable",
    "recognitionHistoryEmpty",
    "recognitionClearHistory",
    "recognitionCatalogMatch",
    "recognitionCatalogMissing"
)

internal fun recognitionLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, recognitionOverlayKeys)

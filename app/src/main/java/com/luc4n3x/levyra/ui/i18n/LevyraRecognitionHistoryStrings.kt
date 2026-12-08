package com.luc4n3x.levyra.ui.i18n

internal val recognitionHistoryKeys: Set<String> = linkedSetOf(
    "recognitionHistoryTitle"
)

internal fun recognitionHistoryLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, recognitionHistoryKeys)

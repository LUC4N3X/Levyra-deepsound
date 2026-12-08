package com.luc4n3x.levyra.ui.i18n

private val autoEqOverlayKeys: Set<String> = linkedSetOf(
    "autoEqImport",
    "autoEqImportHint",
    "autoEqPickFile",
    "autoEqApply",
    "autoEqSavePreset",
    "autoEqPresetName",
    "autoEqInvalidProfile",
    "autoEqInputTooLarge",
    "autoEqAdjustedNotice",
    "autoEqCatalog",
    "autoEqCatalogHint",
    "autoEqCatalogSearch",
    "autoEqCatalogLoading",
    "autoEqCatalogEmpty",
    "autoEqCatalogUnavailable",
    "autoEqCatalogRetry",
    "autoEqCatalogAttribution",
    "autoEqCatalogProfileFailed"
)

internal fun autoEqLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, autoEqOverlayKeys)

internal fun autoEqLocalizationCodes(): Set<String> = supportedLocalizationCodes()

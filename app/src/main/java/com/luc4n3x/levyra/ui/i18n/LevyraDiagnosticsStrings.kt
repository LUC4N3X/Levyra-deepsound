package com.luc4n3x.levyra.ui.i18n

internal val diagnosticsKeys: Set<String> = linkedSetOf(
    "moreLikeThis",
    "lessLikeThis",
    "playbackDiagnostics",
    "playbackDiagnosticsSubtitle",
    "diagnosticsCopyReport",
    "diagnosticsCopied",
    "diagnosticsPrivacyNote",
    "diagnosticsStatusHealthy",
    "diagnosticsStatusFallback",
    "diagnosticsStatusError",
    "diagnosticsStatusIdle",
    "diagnosticsSectionPlayback",
    "diagnosticsSectionFormats",
    "diagnosticsSectionNetwork",
    "diagnosticsSectionResolver",
    "diagnosticsNoPlayback"
)

internal fun diagnosticsLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, diagnosticsKeys)

internal fun diagnosticsLocalizationCodes(): Set<String> = supportedLocalizationCodes()

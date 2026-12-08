package com.luc4n3x.levyra.ui.i18n

internal val jamQrKeys = setOf(
    "jamScanQr",
    "jamScanToJoin",
    "jamCopyInvite",
    "jamInviteCopied",
    "jamScannerUnavailable",
    "jamQrUnavailable"
)

internal val LevyraStrings.jamScanQr: String get() = value("jamScanQr")
internal val LevyraStrings.jamScanToJoin: String get() = value("jamScanToJoin")
internal val LevyraStrings.jamCopyInvite: String get() = value("jamCopyInvite")
internal val LevyraStrings.jamInviteCopied: String get() = value("jamInviteCopied")
internal val LevyraStrings.jamScannerUnavailable: String get() = value("jamScannerUnavailable")
internal val LevyraStrings.jamQrUnavailable: String get() = value("jamQrUnavailable")

internal fun jamQrLocalizationEntries(code: String): Map<String, String> = coreOverlayEntries(code, jamQrKeys)

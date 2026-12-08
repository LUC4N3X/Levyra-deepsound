package com.luc4n3x.levyra.ui.i18n

internal val vaultKeys: Set<String> = linkedSetOf(
    "vaultAutomaticBackup",
    "vaultAutomaticBackupSubtitle",
    "vaultBackupFrequency",
    "vaultBackupRetention",
    "vaultBackupChargingOnly",
    "vaultBackupChargingOnlySubtitle",
    "vaultBackupDaily",
    "vaultBackupWeekly",
    "vaultBackupMonthly",
    "vaultBackupCopies",
    "vaultSubtitle",
    "vaultBackupNow",
    "vaultBackupNowSubtitle",
    "vaultLastBackup",
    "vaultLastBackupNever",
    "vaultBackupLocation",
    "vaultBackupLocationSubtitle",
    "vaultBackupLocationSafSelected",
    "vaultBackupLocationInternal",
    "vaultBackupLocationInternalSubtitle",
    "vaultBackupBeforeUpdates",
    "vaultBackupBeforeUpdatesSubtitle",
    "vaultManageBackups",
    "vaultManageBackupsSubtitle",
    "vaultBusy",
    "vaultRestorePreviewTitle",
    "vaultRestorePreviewCompatible",
    "vaultRestorePreviewIncompatible",
    "vaultRestorePreviewCreated",
    "vaultRestorePreviewVersion",
    "vaultRestorePreviewSize",
    "vaultRestorePreviewContents",
    "vaultRestoreConfirm",
    "vaultRestoreConfirmBody",
    "vaultPreUpdateBackupFailedTitle",
    "vaultPreUpdateBackupFailedBody",
    "vaultPreUpdateBackupRetry",
    "vaultPreUpdateBackupContinue",
    "vaultScreenTitle"
)

internal fun vaultLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, vaultKeys)

internal fun vaultLocalizationCodes(): Set<String> = supportedLocalizationCodes()

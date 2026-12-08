package com.luc4n3x.levyra.ui.i18n

internal val jamModerationKeys = setOf(
    "jamHostControls",
    "jamApprovalRequired",
    "jamApprovalRequiredSubtitle",
    "jamPendingRequests",
    "jamApprove",
    "jamReject",
    "jamKick",
    "jamBan",
    "jamBannedGuests",
    "jamClearBans",
    "jamLockSession",
    "jamLockSessionSubtitle",
    "jamLocked",
    "jamAwaitingApproval",
    "jamRejected",
    "jamBannedMessage",
    "jamSessionLockedMessage",
    "jamSessionFull",
    "jamRemovedMessage",
    "jamNoParticipants",
    "jamYou",
    "jamShareInvite"
)

internal fun jamModerationLocalizationEntries(code: String): Map<String, String> = coreOverlayEntries(code, jamModerationKeys)

internal fun jamModerationLocalizationCodes(): Set<String> = supportedLocalizationCodes()

package com.luc4n3x.levyra.ui.i18n

private val overlayKeys = setOf(
    "en",
    "jamTitle",
    "jamSubtitle",
    "jamCreate",
    "jamJoin",
    "jamLeave",
    "jamEnd",
    "jamSessionCode",
    "jamCodeHint",
    "jamParticipants",
    "jamPermissions",
    "jamPermissionHostOnly",
    "jamPermissionAddSongs",
    "jamPermissionCollaborative",
    "jamDisplayName",
    "jamRoleHost",
    "jamRoleGuest",
    "jamConnecting",
    "jamDisconnected",
    "jamInvalidCode",
    "jamConnectionFailed",
    "jamNotAuthorized",
    "jamHostEnded",
    "jamLocalNetworkOnly"
)

internal fun jamLocalizationEntries(code: String): Map<String, String> = coreOverlayEntries(code, overlayKeys)

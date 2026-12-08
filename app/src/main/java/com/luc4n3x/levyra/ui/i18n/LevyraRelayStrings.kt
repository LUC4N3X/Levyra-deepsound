package com.luc4n3x.levyra.ui.i18n

internal val relayKeyOrder = listOf(
    "relayTitle",
    "relaySubtitle",
    "relayThisDevice",
    "relayPlayingHere",
    "relayPlayingOn",
    "relayNearby",
    "relaySearching",
    "relayNoDevices",
    "relayOffline",
    "relayConnecting",
    "relayReconnecting",
    "relayConnected",
    "relayControl",
    "relayTransfer",
    "relayTakeHere",
    "relayDisconnect",
    "relayPairingTitle",
    "relayPairingBody",
    "relayPairingCode",
    "relayAllow",
    "relayDeny",
    "relayPairingWaiting",
    "relayPairingWaitingBody",
    "relayVisible",
    "relayVisibleBody",
    "relayDeviceName",
    "relayTrusted",
    "relayRevoke",
    "relayNoTrusted",
    "relayControllers",
    "relayLibrary",
    "relayLibrarySearch",
    "relayLibraryEmpty",
    "relayQueue",
    "relayVolume",
    "relayNothingPlaying",
    "relayNoticeTransferFailed",
    "relayNoticeSkipped",
    "relayNoticeNothing",
    "relayNoticeDenied",
    "relayNoticeBusy",
    "relayNoticeIdentity",
    "relayNoticeRevoked",
    "relayNoticeLost",
    "relayLoadMore",
    "relayPermissionBody",
    "relayPermissionAction"
)

internal val relayKeys: Set<String> = relayKeyOrder.toSet()

internal fun relayLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, relayKeyOrder)

internal fun relayText(template: String, device: String = "", count: Int = 0): String =
    template.replace("{device}", device).replace("{count}", count.toString())

internal val LevyraStrings.relayTitle: String get() = value("relayTitle")
internal val LevyraStrings.relaySubtitle: String get() = value("relaySubtitle")
internal val LevyraStrings.relayThisDevice: String get() = value("relayThisDevice")
internal val LevyraStrings.relayPlayingHere: String get() = value("relayPlayingHere")
internal val LevyraStrings.relayPlayingOn: String get() = value("relayPlayingOn")
internal val LevyraStrings.relayNearby: String get() = value("relayNearby")
internal val LevyraStrings.relaySearching: String get() = value("relaySearching")
internal val LevyraStrings.relayNoDevices: String get() = value("relayNoDevices")
internal val LevyraStrings.relayOffline: String get() = value("relayOffline")
internal val LevyraStrings.relayConnecting: String get() = value("relayConnecting")
internal val LevyraStrings.relayReconnecting: String get() = value("relayReconnecting")
internal val LevyraStrings.relayConnected: String get() = value("relayConnected")
internal val LevyraStrings.relayControl: String get() = value("relayControl")
internal val LevyraStrings.relayTransfer: String get() = value("relayTransfer")
internal val LevyraStrings.relayTakeHere: String get() = value("relayTakeHere")
internal val LevyraStrings.relayDisconnect: String get() = value("relayDisconnect")
internal val LevyraStrings.relayPairingTitle: String get() = value("relayPairingTitle")
internal val LevyraStrings.relayPairingBody: String get() = value("relayPairingBody")
internal val LevyraStrings.relayPairingCode: String get() = value("relayPairingCode")
internal val LevyraStrings.relayAllow: String get() = value("relayAllow")
internal val LevyraStrings.relayDeny: String get() = value("relayDeny")
internal val LevyraStrings.relayPairingWaiting: String get() = value("relayPairingWaiting")
internal val LevyraStrings.relayPairingWaitingBody: String get() = value("relayPairingWaitingBody")
internal val LevyraStrings.relayVisible: String get() = value("relayVisible")
internal val LevyraStrings.relayVisibleBody: String get() = value("relayVisibleBody")
internal val LevyraStrings.relayDeviceName: String get() = value("relayDeviceName")
internal val LevyraStrings.relayTrusted: String get() = value("relayTrusted")
internal val LevyraStrings.relayRevoke: String get() = value("relayRevoke")
internal val LevyraStrings.relayNoTrusted: String get() = value("relayNoTrusted")
internal val LevyraStrings.relayControllers: String get() = value("relayControllers")
internal val LevyraStrings.relayLibrary: String get() = value("relayLibrary")
internal val LevyraStrings.relayLibrarySearch: String get() = value("relayLibrarySearch")
internal val LevyraStrings.relayLibraryEmpty: String get() = value("relayLibraryEmpty")
internal val LevyraStrings.relayQueue: String get() = value("relayQueue")
internal val LevyraStrings.relayVolume: String get() = value("relayVolume")
internal val LevyraStrings.relayNothingPlaying: String get() = value("relayNothingPlaying")
internal val LevyraStrings.relayNoticeTransferFailed: String get() = value("relayNoticeTransferFailed")
internal val LevyraStrings.relayNoticeSkipped: String get() = value("relayNoticeSkipped")
internal val LevyraStrings.relayNoticeNothing: String get() = value("relayNoticeNothing")
internal val LevyraStrings.relayNoticeDenied: String get() = value("relayNoticeDenied")
internal val LevyraStrings.relayNoticeBusy: String get() = value("relayNoticeBusy")
internal val LevyraStrings.relayNoticeIdentity: String get() = value("relayNoticeIdentity")
internal val LevyraStrings.relayNoticeRevoked: String get() = value("relayNoticeRevoked")
internal val LevyraStrings.relayNoticeLost: String get() = value("relayNoticeLost")
internal val LevyraStrings.relayLoadMore: String get() = value("relayLoadMore")
internal val LevyraStrings.relayPermissionBody: String get() = value("relayPermissionBody")
internal val LevyraStrings.relayPermissionAction: String get() = value("relayPermissionAction")

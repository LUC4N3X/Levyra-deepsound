package com.luc4n3x.levyra.ui.i18n

internal data class DeviceIntegrationCopy(
    val title: String,
    val subtitle: String,
    val active: String,
    val automatic: String,
    val unavailable: String,
    val notificationsOff: String,
    val openNotifications: String,
    val backgroundTitle: String,
    val backgroundDetail: String,
    val standardDetail: String,
    val superIslandDetail: String,
    val atomicIslandDetail: String,
    val oplusLyricsDetail: String,
    val nowBarDetail: String
)

internal fun deviceIntegrationCopy(code: String): DeviceIntegrationCopy =
    LevyraL10n.app(code).memo("device_integration") { p ->
        DeviceIntegrationCopy(
            title = p["device_integration_title"],
            subtitle = p["device_integration_subtitle"],
            active = p["device_integration_active"],
            automatic = p["device_integration_automatic"],
            unavailable = p["device_integration_unavailable"],
            notificationsOff = p["device_integration_notifications_off"],
            openNotifications = p["device_integration_open_notifications"],
            backgroundTitle = p["device_integration_background_title"],
            backgroundDetail = p["device_integration_background_detail"],
            standardDetail = p["device_integration_standard_detail"],
            superIslandDetail = p["device_integration_super_island_detail"],
            atomicIslandDetail = p["device_integration_atomic_island_detail"],
            oplusLyricsDetail = p["device_integration_oplus_lyrics_detail"],
            nowBarDetail = p["device_integration_now_bar_detail"]
        )
    }

internal fun deviceIntegrationLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

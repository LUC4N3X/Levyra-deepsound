package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.FreshDiscoveryWindow

internal data class FreshDiscoveryCopy(
    val title: String,
    val description: String,
    val windowTitle: String,
    val windowDescription: String,
    val days7: String,
    val days30: String,
    val days90: String,
    val allTime: String,
    val allowFavoritesTitle: String,
    val allowFavoritesDescription: String
) {
    fun window(window: FreshDiscoveryWindow): String = when (window) {
        FreshDiscoveryWindow.DAYS_7 -> days7
        FreshDiscoveryWindow.DAYS_30 -> days30
        FreshDiscoveryWindow.DAYS_90 -> days90
        FreshDiscoveryWindow.ALL_TIME -> allTime
    }
}

internal fun freshDiscoveryCopy(code: String): FreshDiscoveryCopy =
    LevyraL10n.app(code).memo("fresh_discovery") { p ->
        FreshDiscoveryCopy(
            title = p["fresh_discovery_title"],
            description = p["fresh_discovery_description"],
            windowTitle = p["fresh_discovery_window_title"],
            windowDescription = p["fresh_discovery_window_description"],
            days7 = p["fresh_discovery_days7"],
            days30 = p["fresh_discovery_days30"],
            days90 = p["fresh_discovery_days90"],
            allTime = p["fresh_discovery_all_time"],
            allowFavoritesTitle = p["fresh_discovery_allow_favorites_title"],
            allowFavoritesDescription = p["fresh_discovery_allow_favorites_description"]
        )
    }

internal fun freshDiscoveryLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

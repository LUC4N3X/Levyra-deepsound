package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.feature.radio.RadioCategory

internal data class LevyraLiveRadioStrings(
    val title: String,
    val subtitle: String,
    val exploreSubtitle: String,
    val popularIn: String,
    val worldwide: String,
    val categories: String,
    val countries: String,
    val languages: String,
    val searchHint: String,
    val noStations: String,
    val cachedNotice: String,
    val internetRequired: String,
    val loadMore: String,
    val live: String,
    val categoryLabels: List<String>
) {
    fun popularIn(country: String): String = popularIn.replace("%s", country)
    fun category(category: RadioCategory): String = categoryLabels[category.ordinal]
}

internal object LevyraLiveRadioCatalog {
    fun forCode(code: String): LevyraLiveRadioStrings = LevyraL10n.app(code).memo("live_radio") { p ->
        LevyraLiveRadioStrings(
            title = p["live_radio_title"],
            subtitle = p["live_radio_subtitle"],
            exploreSubtitle = p["live_radio_explore_subtitle"],
            popularIn = p["live_radio_popular_in"],
            worldwide = p["live_radio_worldwide"],
            categories = p["live_radio_categories"],
            countries = p["live_radio_countries"],
            languages = p["live_radio_languages"],
            searchHint = p["live_radio_search_hint"],
            noStations = p["live_radio_no_stations"],
            cachedNotice = p["live_radio_cached_notice"],
            internetRequired = p["live_radio_internet_required"],
            loadMore = p["live_radio_load_more"],
            live = p["live_radio_live"],
            categoryLabels = p.list("live_radio_category_labels").also { require(it.size == RadioCategory.entries.size) }
        )
    }

    fun streamUnavailable(code: String): String = LevyraL10n.app(code)["live_radio_stream_unavailable"]

    fun reconnecting(code: String): String = LevyraL10n.app(code)["live_radio_reconnecting"]

    fun advertisement(code: String): String = LevyraL10n.app(code)["live_radio_advertisement"]
}

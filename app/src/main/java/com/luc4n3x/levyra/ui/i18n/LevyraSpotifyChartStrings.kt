package com.luc4n3x.levyra.ui.i18n

internal data class SpotifyChartCopy(
    val findInPlaylist: String,
    val sort: String,
    val newEntryOne: String,
    val newEntryOther: String,
    val chartDescription: String,
    val podcasts: String,
    val done: String,
    val search: String
) {
    fun newEntries(count: Int): String = (if (count == 1) newEntryOne else newEntryOther).replace("%1\$,d", count.toString())
}

internal object LevyraSpotifyChartStrings {
    fun radioWithMany(code: String, artists: String): String =
        LevyraL10n.app(code).withText("spotify_chart_radio_with_many", artists)

    fun radioMadeForYou(code: String): String = LevyraL10n.app(code)["spotify_chart_radio_made_for_you"]

    fun radioTitle(code: String, artist: String): String =
        LevyraL10n.app(code).withText("spotify_chart_radio_title", artist)

    fun pickerTitle(code: String): String = LevyraL10n.app(code)["spotify_chart_picker_title"]

    fun pickerMore(code: String): String = LevyraL10n.app(code)["spotify_chart_picker_more"]

    fun globalName(code: String): String = LevyraL10n.app(code)["spotify_chart_global_name"]

    fun forCode(code: String): SpotifyChartCopy = LevyraL10n.app(code).memo("spotify_chart") { p ->
        SpotifyChartCopy(
            findInPlaylist = p["spotify_chart_find_in_playlist"],
            sort = p["spotify_chart_sort"],
            newEntryOne = p["spotify_chart_new_entry_one"],
            newEntryOther = p["spotify_chart_new_entry_other"],
            chartDescription = p["spotify_chart_chart_description"],
            podcasts = p["spotify_chart_podcasts"],
            done = p["spotify_chart_done"],
            search = p["spotify_chart_search"]
        )
    }
}

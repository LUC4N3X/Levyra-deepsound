package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.feature.radio.RadioFavoriteSort

internal data class RadioFavoriteSortCopy(
    val sortBy: String,
    val newest: String,
    val oldest: String,
    val nameAscending: String,
    val nameDescending: String,
    val country: String,
    val genre: String,
    val custom: String,
    val otherGenre: String,
    val unknownCountry: String
) {
    fun label(sort: RadioFavoriteSort): String = when (sort) {
        RadioFavoriteSort.Newest -> newest
        RadioFavoriteSort.Oldest -> oldest
        RadioFavoriteSort.NameAscending -> nameAscending
        RadioFavoriteSort.NameDescending -> nameDescending
        RadioFavoriteSort.Country -> country
        RadioFavoriteSort.Genre -> genre
        RadioFavoriteSort.Custom -> custom
    }
}

internal fun radioFavoriteSortCopy(code: String): RadioFavoriteSortCopy =
    LevyraL10n.app(code).memo("radio_favorite_sort") { p ->
        RadioFavoriteSortCopy(
            sortBy = p["radio_favorite_sort_sort_by"],
            newest = p["radio_favorite_sort_newest"],
            oldest = p["radio_favorite_sort_oldest"],
            nameAscending = p["radio_favorite_sort_name_ascending"],
            nameDescending = p["radio_favorite_sort_name_descending"],
            country = p["radio_favorite_sort_country"],
            genre = p["radio_favorite_sort_genre"],
            custom = p["radio_favorite_sort_custom"],
            otherGenre = p["radio_favorite_sort_other_genre"],
            unknownCountry = p["radio_favorite_sort_unknown_country"]
        )
    }

internal fun radioFavoriteSortLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

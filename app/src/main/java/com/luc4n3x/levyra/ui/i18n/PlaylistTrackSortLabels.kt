package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.PlaylistTrackSort

fun PlaylistTrackSort.label(strings: LevyraStrings): String = when (this) {
    PlaylistTrackSort.Custom -> strings.librarySortCustomOrder
    PlaylistTrackSort.TitleAscending -> strings.librarySortAscending
    PlaylistTrackSort.TitleDescending -> strings.librarySortDescending
    PlaylistTrackSort.NewestFirst -> strings.librarySortNewestFirst
    PlaylistTrackSort.OldestFirst -> strings.librarySortOldestFirst
    PlaylistTrackSort.ShortestFirst -> strings.librarySortShortestFirst
    PlaylistTrackSort.LongestFirst -> strings.librarySortLongestFirst
}

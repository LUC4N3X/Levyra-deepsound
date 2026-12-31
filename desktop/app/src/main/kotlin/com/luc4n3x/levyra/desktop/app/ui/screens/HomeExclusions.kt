package com.luc4n3x.levyra.desktop.app.ui.screens

import com.luc4n3x.levyra.desktop.app.state.DiscoverUiState
import com.luc4n3x.levyra.desktop.core.catalog.artistCreditMatches
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.desktopContentTrackKeys

internal data class HomeExclusions(val artists: Set<String>, val blockedTracks: Set<String>) {
    fun excludes(track: Track): Boolean = blocks(track) || artists.any { artistCreditMatches(track.artist, it) }

    fun blocks(track: Track): Boolean =
        blockedTracks.isNotEmpty() && desktopContentTrackKeys(track).any(blockedTracks::contains)

    fun visible(discover: DiscoverUiState): DiscoverUiState = discover.copy(
        tracks = discover.tracks.filterNot(::blocks),
        freshCurrents = discover.freshCurrents.filterNot(::excludes),
        genres = discover.genres.map { it.copy(tracks = it.tracks.filterNot(::blocks)) }.filter { it.tracks.isNotEmpty() }
    )
}

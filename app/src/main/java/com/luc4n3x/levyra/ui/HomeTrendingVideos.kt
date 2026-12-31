package com.luc4n3x.levyra.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.luc4n3x.levyra.domain.ArtistExclusions
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.domain.YoutubeMusicHomeItem
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.homeTrendingVideoShelfTitle
import com.luc4n3x.levyra.ui.i18n.homeVideoShelfTitle
import com.luc4n3x.levyra.viewmodel.TrendingMusicVideosViewModel

private const val TrendingVideosKey = "home-trending-music-videos"

@Composable
internal fun rememberHomeVideoTracks(
    code: String,
    regionId: String,
    fallback: List<YoutubeMusicHomeItem>,
    exclusions: ArtistExclusions
): List<Track> {
    val trending = viewModel<TrendingMusicVideosViewModel>(key = TrendingVideosKey)
    LaunchedEffect(code, regionId) { trending.load(regionId, code) }
    val videos by trending.videos.collectAsStateWithLifecycle()
    return remember(videos, fallback, exclusions) {
        exclusions.filterTracks(videos.ifEmpty { fallback.mapNotNull { it.track } })
    }
}

@Composable
internal fun rememberHomeVideoShelfTitle(strings: LevyraStrings, tracks: List<Track>): String {
    val trending by viewModel<TrendingMusicVideosViewModel>(key = TrendingVideosKey).videos.collectAsStateWithLifecycle()
    val showsTrending = trending.any { it.id == tracks.firstOrNull()?.id }
    return if (showsTrending) strings.homeTrendingVideoShelfTitle else strings.homeVideoShelfTitle
}

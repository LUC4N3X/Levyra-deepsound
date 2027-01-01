package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.data.collections.isPersonalCollectionTrack
import com.luc4n3x.levyra.data.isYoutubeShortTrack
import com.luc4n3x.levyra.data.storypost.isStoryPost
import com.luc4n3x.levyra.domain.Track

internal class PlaybackSourceSelection(
    private val knowsVideo: (Track) -> Boolean,
    private val findVideo: suspend (Track) -> Track?,
    private val findAudio: suspend (Track) -> Track?,
    private val stopCurrentPlayback: () -> Unit
) {
    suspend fun forPlayback(track: Track, videoMode: Boolean): Track {
        if (playsMusicVideo(track, videoMode) && !knowsVideo(track)) stopCurrentPlayback()
        return forPrefetch(track, videoMode) ?: track
    }

    suspend fun forPrefetch(track: Track, videoMode: Boolean): Track? =
        if (playsMusicVideo(track, videoMode)) findVideo(track) else findAudio(track)

    private fun playsMusicVideo(track: Track, videoMode: Boolean): Boolean =
        videoMode && !isYoutubeShortTrack(track) && !track.isStoryPost() && !track.isPersonalCollectionTrack()
}

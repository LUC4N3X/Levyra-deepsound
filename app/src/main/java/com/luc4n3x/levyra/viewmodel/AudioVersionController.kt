package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.data.AudioVersionChoices
import com.luc4n3x.levyra.data.PlaybackSourceIdentity
import com.luc4n3x.levyra.data.VideoUploadEvidence
import com.luc4n3x.levyra.data.locallibrary.LocalModePolicy
import com.luc4n3x.levyra.data.locallibrary.eligibleForPreferredLocalAudio
import com.luc4n3x.levyra.data.locallibrary.isPreferredLocalSubstitute
import com.luc4n3x.levyra.data.locallibrary.withoutPreferredLocalStream
import com.luc4n3x.levyra.domain.AudioVersionFinder
import com.luc4n3x.levyra.domain.AudioVersionRequest
import com.luc4n3x.levyra.domain.AudioVersionUiState
import com.luc4n3x.levyra.domain.AudioVersionUpload
import com.luc4n3x.levyra.domain.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

internal fun offersAudioVersions(track: Track): Boolean =
    !LocalModePolicy.isEnabled() &&
        track.artist.isNotBlank() &&
        !PlaybackSourceIdentity.playsSelectedVideo(track) &&
        PlaybackSourceIdentity.catalogVideoId(track).isNotBlank() &&
        eligibleForPreferredLocalAudio(track.withoutPreferredLocalStream())

internal class AudioVersionController(
    scope: CoroutineScope,
    searchUploads: suspend (query: String) -> List<VideoUploadEvidence>
) {
    private val finder = AudioVersionFinder(scope) { query ->
        searchUploads(query).map { AudioVersionUpload(it.videoId, it.title, it.channelName, it.durationMs, it.publishedText) }
    }
    val state: StateFlow<AudioVersionUiState> = finder.state

    fun load(track: Track) = finder.find(
        AudioVersionRequest(
            trackId = track.id,
            title = track.title,
            artist = track.artist,
            durationMs = track.durationMs,
            officialVideoId = PlaybackSourceIdentity.catalogVideoId(track),
            selectedVideoId = PlaybackSourceIdentity.sourceVideoId(track)
        )
    )

    fun choose(track: Track, videoId: String): Boolean {
        if (state.value.trackId != track.id) return false
        val alreadyChosen = PlaybackSourceIdentity.sourceVideoId(track) == videoId
        if (!alreadyChosen || AudioVersionChoices.savedVideoId(track) != videoId) AudioVersionChoices.choose(track, videoId)
        val playsAnotherCopy = track.isPreferredLocalSubstitute() || !AudioVersionChoices.allowsStream(track)
        return !alreadyChosen || AudioVersionChoices.hasChanged(track) && playsAnotherCopy
    }
}

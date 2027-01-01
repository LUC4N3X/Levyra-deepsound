package com.luc4n3x.levyra.domain

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AudioVersionRequest(
    val trackId: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val officialVideoId: String,
    val selectedVideoId: String
)

class AudioVersionFinder(
    private val scope: CoroutineScope,
    private val searchUploads: suspend (query: String) -> List<AudioVersionUpload>
) {
    private val _state = MutableStateFlow(AudioVersionUiState())
    val state: StateFlow<AudioVersionUiState> = _state.asStateFlow()
    private var searchJob: Job? = null

    fun find(request: AudioVersionRequest) {
        searchJob?.cancel()
        _state.update { previous ->
            AudioVersionUiState(
                trackId = request.trackId,
                official = AudioVersion(request.officialVideoId, request.title, request.artist),
                versions = previous.versions.takeIf { previous.trackId == request.trackId }.orEmpty(),
                selectedVideoId = request.selectedVideoId,
                loading = true
            )
        }
        searchJob = scope.launch {
            val uploads = searchUploads(audioVersionQuery(request.title, request.artist))
            val found = audioVersionsOf(request.title, request.artist, request.durationMs, uploads)
                .filter { it.videoId != request.officialVideoId }
            val listed = found.any { it.videoId == request.selectedVideoId } || request.selectedVideoId == request.officialVideoId
            val selected = AudioVersion(request.selectedVideoId, request.title, "").takeUnless { listed }
            _state.update { current ->
                if (current.trackId != request.trackId) current
                else current.copy(versions = listOfNotNull(selected) + found, loading = false)
            }
        }
    }
}

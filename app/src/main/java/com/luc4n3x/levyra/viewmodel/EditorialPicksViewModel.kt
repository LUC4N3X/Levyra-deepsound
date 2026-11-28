package com.luc4n3x.levyra.viewmodel

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.luc4n3x.levyra.data.editorial.EditorialPick
import com.luc4n3x.levyra.data.editorial.EditorialPickCatalog
import com.luc4n3x.levyra.data.editorial.EditorialPickCovers
import com.luc4n3x.levyra.data.editorial.EditorialPickPlaylist
import com.luc4n3x.levyra.data.editorial.EditorialPickSource
import com.luc4n3x.levyra.data.editorial.EditorialPicksRepository
import com.luc4n3x.levyra.domain.PlaylistHit
import com.luc4n3x.levyra.domain.YoutubeMusicHomeItem
import com.luc4n3x.levyra.domain.YoutubeMusicHomeItemKind
import com.luc4n3x.levyra.ui.i18n.editorialPickLabel
import com.luc4n3x.levyra.ui.i18n.editorialPickTitle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

@Immutable
data class EditorialPicksState(val code: String = "", val cards: List<YoutubeMusicHomeItem> = emptyList())

class EditorialPicksViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = EditorialPicksRepository.get(application)
    private val _state = MutableStateFlow(EditorialPicksState())
    val state: StateFlow<EditorialPicksState> = _state.asStateFlow()
    private var job: Job? = null
    private var loadedAtMs = 0L

    fun load(code: String) {
        val current = _state.value
        val fresh = System.currentTimeMillis() - loadedAtMs < REFRESH_MS
        if (current.code == code && (job?.isActive == true || (current.cards.size == EditorialPick.entries.size && fresh))) return
        job?.cancel()
        if (current.code != code) _state.value = EditorialPicksState(code)
        job = viewModelScope.launch {
            val sources = EditorialPickCatalog.sources(code)
            publish(code, cards(sources, code, cleanCovers = false) { repository.cached(it) })
            val fetched = cards(sources, code, cleanCovers = false) { repository.playlist(it) }
            if (fetched.isNotEmpty()) loadedAtMs = System.currentTimeMillis()
            publish(code, fetched)
            if (fetched.isEmpty()) return@launch
            delay(COVER_CLEANUP_DELAY_MS)
            publish(code, cards(sources, code, cleanCovers = true) { repository.cached(it) })
        }
    }

    private suspend fun cards(
        sources: List<EditorialPickSource>,
        code: String,
        cleanCovers: Boolean,
        load: suspend (EditorialPickSource) -> EditorialPickPlaylist?
    ): List<YoutubeMusicHomeItem> = coroutineScope {
        sources.map { source ->
            async {
                try {
                    load(source)?.let { card(source, it, code, cleanCovers) }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Timber.w(error, "Editorial pick card failed")
                    null
                }
            }
        }.awaitAll().filterNotNull()
    }

    private suspend fun card(source: EditorialPickSource, playlist: EditorialPickPlaylist, code: String, cleanCovers: Boolean): YoutubeMusicHomeItem? {
        val lead = playlist.tracks.firstOrNull() ?: return null
        val title = editorialPickTitle(source.pick, code)
        val cover = if (cleanCovers) {
            EditorialPickCovers.cover(getApplication(), source.playlistId, playlist.coverUrl, lead.artworkUrl)
        } else {
            EditorialPickCovers.existing(getApplication(), source.playlistId, playlist.coverUrl) ?: lead.artworkUrl
        }
        return YoutubeMusicHomeItem(
            key = source.playlistId,
            kind = YoutubeMusicHomeItemKind.Playlist,
            title = title,
            subtitle = editorialPickLabel(source.pick, code),
            thumbnailUrl = cover,
            playlist = PlaylistHit(title = title, author = playlist.leadArtists, thumbnailUrl = cover, playlistId = source.playlistId)
        )
    }

    private fun publish(code: String, cards: List<YoutubeMusicHomeItem>) {
        if (cards.isEmpty()) return
        _state.update { if (it.code == code) it.copy(cards = cards) else it }
    }

    private companion object {
        const val REFRESH_MS = 12L * 60L * 60L * 1000L
        const val COVER_CLEANUP_DELAY_MS = 6_000L
    }
}

package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.core.catalog.CatalogRepository
import com.luc4n3x.levyra.desktop.core.extractor.ExtractorRateLimitException
import com.luc4n3x.levyra.desktop.core.model.ArtistDetail
import com.luc4n3x.levyra.desktop.core.model.CatalogPage
import com.luc4n3x.levyra.desktop.core.model.CollectionDetail
import com.luc4n3x.levyra.desktop.core.model.CollectionKind
import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.desktop.core.model.SearchFilter
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.storage.LibraryStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.exceptions.AntiBotException

data class SearchUiState(
    val query: String = "",
    val submittedQuery: String = "",
    val filter: SearchFilter = SearchFilter.SONGS,
    val page: CatalogPage = CatalogPage(),
    val suggestions: List<String> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String = "",
    val refused: Boolean = false
) {
    val hasResults: Boolean get() = !page.isEmpty
    val canLoadMore: Boolean get() = page.cursor != null && !loadingMore && !loading
}

data class CollectionUiState(
    val ref: CollectionRef? = null,
    val page: CatalogPage = CatalogPage(),
    val artist: ArtistDetail? = null,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String = "",
    val description: String = "",
    val metadata: String = "",
    val sourceUrl: String = ""
) {
    val canLoadMore: Boolean get() = page.cursor != null && !loadingMore && !loading
}

class CatalogController(
    private val scope: CoroutineScope,
    private val catalog: CatalogRepository,
    private val libraryStore: LibraryStore,
    private val editorialPicks: EditorialPicksService? = null,
    private val artistBiography: (suspend (name: String, browseId: String, releases: List<String>) -> com.luc4n3x.levyra.domain.ArtistBiography?)? = null
) {
    private val searchState = MutableStateFlow(SearchUiState())
    private val collectionState = MutableStateFlow(CollectionUiState())
    private val collectionHistory = ArrayDeque<CollectionUiState>()
    private var parkedCollection: CollectionUiState? = null

    private var suggestionJob: Job? = null
    private var searchJob: Job? = null
    private var searchMoreJob: Job? = null
    private var collectionJob: Job? = null
    private var collectionMoreJob: Job? = null

    val search: StateFlow<SearchUiState> = searchState.asStateFlow()
    val collection: StateFlow<CollectionUiState> = collectionState.asStateFlow()

    private val listenersState = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val requestedListeners = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    val artistListeners: StateFlow<Map<String, Long>> = listenersState.asStateFlow()

    fun requestArtistListeners(names: List<String>) {
        names.forEach { name ->
            val key = name.lowercase()
            if (!requestedListeners.add(key)) return@forEach
            scope.launch {
                val listeners = runCatchingCancellable { catalog.artistMonthlyListeners(name) }.getOrNull()
                if (listeners == null) {
                    requestedListeners.remove(key)
                } else {
                    listenersState.update { it + (key to listeners) }
                }
            }
        }
    }

    fun onQueryChange(value: String) {
        searchState.value = searchState.value.copy(query = value)
        suggestionJob?.cancel()
        if (value.isBlank()) {
            searchState.value = searchState.value.copy(suggestions = emptyList())
            return
        }
        suggestionJob = scope.launch {
            delay(SUGGESTION_DEBOUNCE_MS)
            val suggestions = runCatchingCancellable { catalog.suggestions(value) }.getOrDefault(emptyList())
            if (searchState.value.query == value) {
                searchState.value = searchState.value.copy(suggestions = suggestions)
            }
        }
    }

    fun submit(query: String = searchState.value.query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        suggestionJob?.cancel()
        cancelSearchJobs()
        libraryStore.recordSearch(trimmed)
        val filter = searchState.value.filter
        searchState.value = searchState.value.copy(
            query = trimmed,
            submittedQuery = trimmed,
            suggestions = emptyList(),
            loading = true,
            error = "",
            page = CatalogPage()
        )
        searchJob = scope.launch {
            try {
                val page = catalog.search(trimmed, filter).originalsFirst(trimmed)
                searchState.value = searchState.value.copy(page = page, loading = false, error = "")
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                searchState.value = searchState.value.copy(
                    loading = false,
                    error = error.message ?: SEARCH_ERROR,
                    refused = error.isRefusal()
                )
            }
        }
    }

    fun setFilter(filter: SearchFilter) {
        if (filter == searchState.value.filter) return
        searchState.value = searchState.value.copy(filter = filter)
        if (searchState.value.submittedQuery.isNotBlank()) {
            submit(searchState.value.submittedQuery)
        }
    }

    fun loadMoreSearch() {
        val current = searchState.value
        val cursor = current.page.cursor ?: return
        if (current.loadingMore || current.loading) return
        searchState.value = current.copy(loadingMore = true)
        searchMoreJob = scope.launch {
            try {
                val page = catalog.searchMore(current.submittedQuery, current.filter, cursor)
                searchState.value = searchState.value.copy(
                    page = searchState.value.page.mergedWith(page).originalsFirst(current.submittedQuery),
                    loadingMore = false
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                searchState.value = searchState.value.copy(
                    loadingMore = false,
                    error = error.message ?: LOAD_ERROR,
                    refused = error.isRefusal()
                )
            }
        }
    }

    fun clearSearch() {
        suggestionJob?.cancel()
        cancelSearchJobs()
        searchState.value = SearchUiState(filter = searchState.value.filter)
    }

    fun pushCollectionHistory() {
        collectionState.value.takeIf { it.restorable }?.let(collectionHistory::addLast)
    }

    fun clearCollectionHistory() {
        collectionHistory.clear()
        parkedCollection = null
    }

    fun parkCollection() {
        collectionHistory.clear()
        parkedCollection = collectionState.value.takeIf { it.restorable }
    }

    fun unparkCollection() {
        val parked = parkedCollection ?: return
        parkedCollection = null
        cancelCollectionJobs()
        restoreCollection(parked)
    }

    fun back(): Boolean {
        cancelCollectionJobs()
        val previous = collectionHistory.removeLastOrNull() ?: return false
        restoreCollection(previous)
        return true
    }

    private fun restoreCollection(previous: CollectionUiState) {
        val ref = previous.ref
        when {
            !previous.loading -> collectionState.value = previous.copy(loadingMore = false)
            ref == null -> openCollectionFromUrl(previous.sourceUrl) {}
            ref.kind == CollectionKind.ARTIST && ref.url.isBlank() -> openArtist(ref.title)
            else -> openCollection(ref)
        }
    }

    fun openCollection(ref: CollectionRef) {
        cancelCollectionJobs()
        collectionState.value = CollectionUiState(ref = ref, loading = true)
        collectionJob = scope.launch {
            loadCollection { showPreview ->
                val editorial = editorialPicks?.tracks(ref.id)
                if (editorial == null) catalog.collection(ref, showPreview)
                else CollectionDetail(ref, CatalogPage(tracks = editorial.ifEmpty { error(COLLECTION_ERROR) }))
            }
        }
    }

    fun showTracks(ref: CollectionRef, tracks: List<Track>) {
        cancelCollectionJobs()
        collectionState.value = CollectionUiState(ref = ref, page = CatalogPage(tracks = tracks))
    }

    suspend fun creditedArtists(credit: String): List<CollectionRef> = catalog.creditedArtists(credit)

    fun openArtist(name: String) {
        cancelCollectionJobs()
        collectionState.value = CollectionUiState(
            ref = CollectionRef(name, name, url = "", kind = CollectionKind.ARTIST),
            loading = true
        )
        collectionJob = scope.launch {
            loadCollection { showPreview -> catalog.collection(catalog.findArtist(name) ?: error(COLLECTION_ERROR), showPreview) }
        }
    }

    fun openCollectionFromUrl(url: String, onOpened: () -> Unit) {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return
        cancelCollectionJobs()
        collectionState.value = CollectionUiState(loading = true, sourceUrl = trimmed)
        onOpened()
        collectionJob = scope.launch {
            loadCollection { showPreview -> catalog.collectionFromUrl(trimmed, showPreview) }
        }
    }

    fun loadAllCollectionTracks(onLoaded: (List<Track>) -> Unit) {
        val snapshot = collectionState.value
        val ref = snapshot.ref ?: return
        scope.launch {
            var page = snapshot.page
            try {
                var fetched = 0
                while (fetched < MAX_COLLECTION_PAGES) {
                    val cursor = page.cursor ?: break
                    page = page.mergedWith(catalog.collectionMore(ref, cursor))
                    fetched++
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                if (collectionState.value.ref?.url == ref.url) {
                    collectionState.value = collectionState.value.copy(error = error.message ?: LOAD_ERROR)
                }
                return@launch
            }
            if (collectionState.value.ref?.url == ref.url) {
                collectionState.value = collectionState.value.copy(page = page)
            }
            onLoaded(page.tracks)
        }
    }

    suspend fun remainingArtistTracks(artist: ArtistDetail): List<Track> {
        val shownIds = artist.tracks.mapTo(hashSetOf()) { it.id }
        return catalog.artistSongs(artist).filterNot { it.id in shownIds }
    }

    fun loadMoreCollection() {
        val current = collectionState.value
        val ref = current.ref ?: return
        val cursor = current.page.cursor ?: return
        if (current.loadingMore || current.loading) return
        collectionState.value = current.copy(loadingMore = true)
        collectionMoreJob = scope.launch {
            try {
                val page = catalog.collectionMore(ref, cursor)
                if (collectionState.value.ref?.url == ref.url) {
                    collectionState.value = collectionState.value.copy(
                        page = collectionState.value.page.mergedWith(page),
                        loadingMore = false
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                if (collectionState.value.ref?.url == ref.url) {
                    collectionState.value = collectionState.value.copy(
                        loadingMore = false,
                        error = error.message ?: LOAD_ERROR
                    )
                }
            }
        }
    }

    private suspend fun loadCollection(load: suspend (showPreview: (CollectionDetail) -> Unit) -> CollectionDetail) {
        val requested = collectionState.value
        try {
            val detail = load { preview ->
                collectionState.update { current ->
                    if (current === requested) preview.toUiState().copy(loading = true, sourceUrl = requested.sourceUrl) else current
                }
            }
            currentCoroutineContext().ensureActive()
            collectionState.value = detail.toUiState()
            val artist = detail.artist ?: return
            coroutineScope {
                if (artist.monthlyListeners == null) launch {
                    val listeners = catalog.artistMonthlyListeners(artist.name) ?: return@launch
                    collectionState.update { current ->
                        val shown = current.artist
                        if (current.ref?.id != detail.ref.id || shown == null) current else current.copy(artist = shown.copy(monthlyListeners = listeners))
                    }
                }
                artistBiography?.let { resolve ->
                    launch {
                        val browseId = detail.ref.id.takeIf { it.startsWith("UC") }.orEmpty()
                        val releases = (artist.albums + artist.singles + artist.compilations).map { it.title }
                        val biography = runCatching { resolve(artist.name, browseId, releases) }
                            .onFailure { if (it is CancellationException) throw it }
                            .getOrNull()?.takeIf { it.text.isNotBlank() } ?: return@launch
                        collectionState.update { current ->
                            val shown = current.artist
                            if (current.ref?.id != detail.ref.id || shown == null) current else current.copy(
                                artist = shown.copy(biography = biography.text, biographySource = biography.sourceLabel, biographySourceUrl = biography.sourceUrl)
                            )
                        }
                    }
                }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            collectionState.value = collectionState.value.copy(
                loading = false,
                error = error.message ?: COLLECTION_ERROR
            )
        }
    }

    private fun CollectionDetail.toUiState() = CollectionUiState(
        ref = ref,
        page = page,
        artist = artist,
        description = description,
        metadata = metadata
    )

    private val CollectionUiState.restorable: Boolean get() = ref != null || sourceUrl.isNotEmpty()

    private fun cancelSearchJobs() {
        searchJob?.cancel()
        searchMoreJob?.cancel()
    }

    private fun cancelCollectionJobs() {
        collectionJob?.cancel()
        collectionMoreJob?.cancel()
    }

    private fun Exception.isRefusal(): Boolean = this is AntiBotException || this is ExtractorRateLimitException

    private inline fun <T> runCatchingCancellable(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        Result.failure(error)
    }

    private companion object {
        const val SUGGESTION_DEBOUNCE_MS = 260L
        const val SEARCH_ERROR = "Ricerca non riuscita"
        const val LOAD_ERROR = "Caricamento non riuscito"
        const val MAX_COLLECTION_PAGES = 100
        const val COLLECTION_ERROR = "Contenuto non disponibile"
    }
}

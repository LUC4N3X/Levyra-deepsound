package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.data.playlistimport.*
import com.luc4n3x.levyra.desktop.core.catalog.CatalogRepository
import com.luc4n3x.levyra.desktop.core.model.SearchFilter
import com.luc4n3x.levyra.desktop.core.storage.LibraryStore
import com.luc4n3x.levyra.nexus.playlistimport.CandidateOrigin
import com.luc4n3x.levyra.nexus.playlistimport.ImportedTrackIdentity
import java.io.IOException
import java.nio.file.Path
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay

internal fun spotifyLibraryBatch(scope: CoroutineScope, root: Path, repository: CatalogRepository, library: LibraryStore) =
    PlaylistImportBatch(scope, DesktopImportCatalog(repository), PlaylistImportSessionStore(root.resolve("spotify-import").toFile())) {
        id, name, favorites, tracks -> library.importTracks(id, name, favorites, tracks.map { it.toDesktopTrack() })
    }

private class DesktopImportCatalog(private val repository: CatalogRepository) : PlaylistCandidateProvider {
    private val cache = object : LinkedHashMap<String, List<CatalogCandidate>>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<CatalogCandidate>>) = size > 128
    }

    override suspend fun refreshLocal() = synchronized(cache) { cache.clear() }

    override suspend fun candidates(identity: ImportedTrackIdentity, broad: Boolean): List<CatalogCandidate> =
        search(identity.title + " " + identity.artistLine, CandidateOrigin.ONLINE)

    override suspend fun search(query: String, origin: CandidateOrigin): List<CatalogCandidate> {
        if (origin != CandidateOrigin.ONLINE) return emptyList()
        synchronized(cache) { cache[query] }?.let { return it }
        var attempt = 0
        while (true) {
            try {
                val found = repository.search(query, SearchFilter.SONGS).tracks.take(16).map {
                    it.toDiscoveryTrack().toMatchCandidate()
                }
                synchronized(cache) { cache[query] = found }
                return found
            } catch (error: IOException) {
                if (++attempt >= 3) throw error
                delay(500L * attempt * attempt)
            }
        }
    }
}

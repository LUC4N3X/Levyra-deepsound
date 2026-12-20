package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.data.hqaudio.AlternativeTrackQuery
import com.luc4n3x.levyra.data.hqaudio.MusicBrainzIsrcResolver
import com.luc4n3x.levyra.data.playlistimport.*
import com.luc4n3x.levyra.desktop.core.catalog.CatalogRepository
import com.luc4n3x.levyra.desktop.core.catalog.SearchFilterCatalog
import com.luc4n3x.levyra.desktop.core.model.SearchFilter
import com.luc4n3x.levyra.desktop.core.storage.LibraryStore
import com.luc4n3x.levyra.nexus.playlistimport.CandidateKind
import com.luc4n3x.levyra.nexus.playlistimport.CandidateOrigin
import com.luc4n3x.levyra.nexus.playlistimport.ImportedTrackIdentity
import com.luc4n3x.levyra.nexus.playlistimport.PlaylistMatchEngine
import com.luc4n3x.levyra.nexus.playlistimport.ResolutionPreference
import java.io.IOException
import java.nio.file.Path
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import org.schabi.newpipe.extractor.ServiceList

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

    override suspend fun resolve(
        identity: ImportedTrackIdentity,
        broad: Boolean,
        preference: ResolutionPreference
    ): CatalogResolution {
        val original = super.resolve(identity, broad, preference)
        if (original.outcome.confidence.autoAccepted || identity.isrc.isNotBlank()) return original
        if (SearchFilterCatalog.contentFilters(ServiceList.YouTube, SearchFilter.SONGS).isEmpty()) return original
        val isrc = MusicBrainzIsrcResolver.shared.isrcFor(
            AlternativeTrackQuery(identity.title, identity.primaryArtist, identity.album, identity.durationMs, identity.explicit)
        )
        if (isrc.isEmpty()) return original
        val reference = identity.copy(isrc = isrc)
        val isrcResults = try {
            search(isrc, CandidateOrigin.ONLINE)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            return original
        }
        val candidates = inferredIsrcCandidates(reference, isrc, (isrcResults + original.candidates).distinctBy { it.candidate.id })
        val outcome = PlaylistMatchEngine.select(reference, candidates.map { it.candidate }, preference)
        return if (outcome.confidence.autoAccepted) CatalogResolution(candidates, outcome) else original
    }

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

internal fun inferredIsrcCandidates(
    reference: ImportedTrackIdentity,
    isrc: String,
    isrcResults: List<CatalogCandidate>
): List<CatalogCandidate> {
    val corroborated = isrcResults.mapNotNull { found ->
        val song = found.candidate.copy(kind = CandidateKind.SONG)
        if (!PlaylistMatchEngine.isrcSearchCorroborates(reference, song, inferredIsrc = true)) return@mapNotNull null
        found.copy(candidate = song)
    }
    if (corroborated.size != 1) return corroborated
    val only = corroborated.single()
    if (PlaylistMatchEngine.normalizeIsrc(only.candidate.isrc).isNotEmpty()) return corroborated
    return listOf(only.copy(candidate = only.candidate.copy(isrc = isrc)))
}

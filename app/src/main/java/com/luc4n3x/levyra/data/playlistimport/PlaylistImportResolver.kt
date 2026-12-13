package com.luc4n3x.levyra.data.playlistimport

import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.nexus.identity.MusicIdentityText
import com.luc4n3x.levyra.nexus.playlistimport.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

data class CatalogCandidate(
    val candidate: MatchCandidate,
    val track: Track
)

data class CatalogResolution(val candidates: List<CatalogCandidate>, val outcome: MatchOutcome)

interface PlaylistCandidateProvider {
    suspend fun candidates(identity: ImportedTrackIdentity, broad: Boolean): List<CatalogCandidate>

    suspend fun search(query: String, origin: CandidateOrigin): List<CatalogCandidate>

    suspend fun refreshLocal() = Unit

    suspend fun resolve(identity: ImportedTrackIdentity, broad: Boolean, preference: ResolutionPreference): CatalogResolution {
        val found = candidates(identity, broad)
        return CatalogResolution(found, PlaylistMatchEngine.select(identity, found.map { it.candidate }, preference))
    }
}


internal const val LOCAL_TRACK_PREFIX = "local:"

private val youtubeVideoId = Regex("^[A-Za-z0-9_-]{11}$")
private val artistTitleSeparator = Regex("\\s+(?:--|-|–|—)\\s+")
private val channelSuffix = Regex("\\s*(?:-\\s*topic|vevo)$", RegexOption.IGNORE_CASE)
private val topicChannel = Regex("\\s-\\s*topic$", RegexOption.IGNORE_CASE)

internal fun Track.toMatchCandidate(): CatalogCandidate {
    val local = id.startsWith(LOCAL_TRACK_PREFIX) || streamUrl.startsWith("content://") || streamUrl.startsWith("file://")
    val type = videoType.uppercase()
    val kind = when {
        local -> CandidateKind.UNKNOWN
        "ATV" in type || topicChannel.containsMatchIn(artist) -> CandidateKind.SONG
        "OMV" in type -> CandidateKind.OFFICIAL_VIDEO
        "UGC" in type -> CandidateKind.USER_VIDEO
        else -> CandidateKind.UNKNOWN
    }
    val separator = artistTitleSeparator.find(title).takeIf { source == "LevyraExtractor Search" }
    val titleArtist = separator?.let { title.substring(0, it.range.first).trim() }.orEmpty()
    val channelArtist = MusicIdentityText.normalizeArtist(artist.replace(channelSuffix, ""))
    val artistPrefixMatchesChannel = channelArtist.isNotBlank() &&
        (MusicIdentityText.normalizeArtist(titleArtist) == channelArtist ||
            MusicIdentityText.artistNames(titleArtist).firstOrNull() == channelArtist)
    val recordingTitle = if (artistPrefixMatchesChannel) title.substring(requireNotNull(separator).range.last + 1).trim() else title
    val recordingArtist = if (artistPrefixMatchesChannel) titleArtist else artist
    return CatalogCandidate(
        MatchCandidate(
            id = id,
            title = recordingTitle,
            artists = listOf(recordingArtist).filter(String::isNotBlank),
            album = album,
            durationMs = durationMs,
            isrc = isrc,
            explicit = if (explicit) true else null,
            origin = if (local) CandidateOrigin.LOCAL else CandidateOrigin.ONLINE,
            kind = kind,
            artworkUrl = thumbnailUrl.ifBlank { largeThumbnailUrl }
        ),
        if (artistPrefixMatchesChannel) copy(title = recordingTitle, artist = recordingArtist) else this
    )
}

internal fun ImportedTrackIdentity.directTrack(known: Track?): Track? {
    if (!youtubeVideoId.matches(directCatalogId)) return null
    if (known != null) return known
    return Track(
        id = directCatalogId,
        title = title,
        artist = artistLine,
        album = album,
        durationMs = durationMs,
        streamUrl = "",
        videoUrl = "https://www.youtube.com/watch?v=$directCatalogId",
        thumbnailUrl = artworkUrl.ifBlank { "https://i.ytimg.com/vi/$directCatalogId/hqdefault.jpg" },
        largeThumbnailUrl = artworkUrl.ifBlank { "https://i.ytimg.com/vi/$directCatalogId/hqdefault.jpg" },
        source = "Imported playlist",
        moodTags = setOf("music", "imported"),
        energy = 50,
        vocal = 50,
        replayScore = 50,
        cacheScore = 50,
        accentStart = 0,
        accentEnd = 0
    )
}

internal class PlaylistImportResolver(
    private val catalog: PlaylistCandidateProvider,
    private val trackCache: MutableMap<String, Track>,
    private val ioDispatcher: CoroutineDispatcher,
    private val workerCount: Int,
    private val onLookupFailure: (Exception, Int) -> Unit
) {
    private val cacheOwners = HashMap<String, Pair<Int, Int>>()

    suspend fun resolve(
        entries: List<ImportEntry>,
        positions: List<Int>,
        broad: Boolean,
        preference: ResolutionPreference,
        accept: suspend (Int, ImportEntry) -> Unit
    ) = coroutineScope {
        entries.forEach { entry ->
            entry.selected?.let { cacheOwners[it.candidate.id] = it.score to entry.identity.position }
        }
        val queue = Channel<Pair<Int, ImportEntry>>(32)
        val results = Channel<Pair<Int, ImportEntry>>(32)
        launch {
            for (position in positions) queue.send(position to entries[position])
            queue.close()
        }
        val workers = List(workerCount.coerceAtLeast(1)) {
            launch(ioDispatcher) {
                for ((position, entry) in queue) {
                    results.send(position to resolveEntry(entry, broad, preference))
                }
            }
        }
        launch {
            workers.joinAll()
            results.close()
        }
        for ((position, entry) in results) accept(position, entry)
    }

    private suspend fun resolveEntry(entry: ImportEntry, broad: Boolean, preference: ResolutionPreference): ImportEntry {
        val identity = entry.identity
        val resolution = try {
            val direct = identity.directTrack(synchronized(trackCache) { trackCache[identity.directCatalogId] })
            if (direct == null || broad) {
                catalog.resolve(identity, broad, preference)
            } else {
                val candidates = listOf(direct.toMatchCandidate())
                com.luc4n3x.levyra.data.playlistimport.CatalogResolution(
                    candidates, PlaylistMatchEngine.select(identity, candidates.map { it.candidate }, preference)
                )
            }
        } catch (error: CancellationException) {
            currentCoroutineContext().ensureActive()
            onLookupFailure(error, identity.position)
            return entry.copy(resolved = true, lookupFailed = true)
        } catch (error: Exception) {
            onLookupFailure(error, identity.position)
            return entry.copy(resolved = true, lookupFailed = true)
        }
        val candidates = resolution.candidates
        val outcome = resolution.outcome
        val selectedId = outcome.selected?.candidate?.id
        if (selectedId != null) {
            candidates.firstOrNull { it.candidate.id == selectedId }?.let { found ->
                synchronized(trackCache) {
                    val owner = cacheOwners[selectedId]
                    val score = requireNotNull(outcome.selected).score
                    if (owner == null || score > owner.first || (score == owner.first && identity.position <= owner.second)) {
                        cacheOwners[selectedId] = score to identity.position
                        trackCache[selectedId] = found.track
                    }
                }
            }
        }
        return if (broad && outcome.selected == null && entry.alternatives.isNotEmpty()) {
            entry.copy(resolved = true, lookupFailed = false)
        } else {
            PlaylistImportReview.applyOutcome(entry, outcome)
        }
    }
}

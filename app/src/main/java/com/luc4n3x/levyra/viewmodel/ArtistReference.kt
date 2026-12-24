package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.domain.ArtistHit
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.domain.artistCredits
import com.luc4n3x.levyra.domain.artistDisplayCandidates
import com.luc4n3x.levyra.domain.artistIdentityKey
import com.luc4n3x.levyra.domain.artistIdentityMatches
import com.luc4n3x.levyra.domain.creditedArtistCandidates
import com.luc4n3x.levyra.domain.isNavigableArtistName
import com.luc4n3x.levyra.feature.radio.isLiveRadio
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

internal data class ArtistReference(val name: String, val browseId: String)

private fun artistReferenceOfCredit(track: Track, artistIndex: Int): ArtistReference? {
    if (track.isLiveRadio()) return null
    val credit = artistCredits(track.artist, track.artistBrowseIds).getOrNull(artistIndex) ?: return null
    val name = credit.name.trim()
    if (!isNavigableArtistName(name)) return null
    return ArtistReference(name = name, browseId = credit.browseId.trim())
}

internal fun artistReferenceOf(track: Track): ArtistReference? =
    artistReferenceOfCredit(track, 0)

internal fun artistReferenceOf(track: Track, artistIndex: Int): ArtistReference? =
    artistReferenceOfCredit(track, artistIndex)

internal fun hasPotentialMultipleArtists(track: Track): Boolean =
    artistCredits(track.artist, track.artistBrowseIds).count { isNavigableArtistName(it.name) } >= 2 ||
        creditedArtistCandidates(track.artist).count(::isNavigableArtistName) >= 2

internal fun listedArtistHits(track: Track): List<ArtistHit> =
    artistDisplayCandidates(track.artist)
        .filter(::isNavigableArtistName)
        .map { name -> unresolvedArtistHit(track, name) }

private fun unresolvedArtistHit(track: Track, name: String, browseId: String = "") = ArtistHit(
    name = name,
    subscribers = "",
    thumbnailUrl = "",
    accentStart = track.accentStart,
    accentEnd = track.accentEnd,
    browseId = browseId
)

internal suspend fun resolvePlayerArtistHits(
    track: Track,
    resolveArtwork: Boolean,
    findByBrowseId: suspend (browseId: String, name: String) -> ArtistHit?,
    findByName: suspend (name: String) -> ArtistHit?
): List<ArtistHit> {
    if (track.isLiveRadio()) return emptyList()

    val credits = artistCredits(track.artist, track.artistBrowseIds)
        .filter { isNavigableArtistName(it.name) }
    if (credits.size >= 2) {
        val fallbacks = credits.map { credit -> unresolvedArtistHit(track, credit.name, credit.browseId) }
        if (!resolveArtwork) return fallbacks

        return coroutineScope {
            fallbacks.map { fallback ->
                async {
                    val resolved = if (fallback.browseId.isNotBlank()) {
                        findByBrowseId(fallback.browseId, fallback.name)
                    } else {
                        findByName(fallback.name)
                    }
                    resolved?.copy(
                        name = fallback.name,
                        browseId = fallback.browseId.ifBlank { resolved.browseId }
                    ) ?: fallback
                }
            }.awaitAll()
        }
    }

    if (!resolveArtwork) return emptyList()

    val candidates = creditedArtistCandidates(track.artist).filter(::isNavigableArtistName)
    if (candidates.size < 2) return emptyList()

    val exactCombinedArtist = findByName(track.artist)
    if (exactCombinedArtist != null && artistIdentityMatches(exactCombinedArtist.name, track.artist)) {
        return listOf(exactCombinedArtist)
    }

    val resolved = coroutineScope {
        candidates.map { name ->
            async {
                findByName(name)
                    ?.takeIf { hit -> artistIdentityMatches(hit.name, name) }
                    ?.copy(name = name)
            }
        }.awaitAll()
    }

    val creditIsExplicitList = artistDisplayCandidates(track.artist).isNotEmpty()
    if (!creditIsExplicitList && resolved.any { it == null }) return emptyList()

    return candidates.mapIndexed { index, name ->
        resolved[index] ?: unresolvedArtistHit(track, name)
    }.distinctBy { hit -> hit.browseId.ifBlank { artistIdentityKey(hit.name) } }
        .takeIf { it.size >= 2 }
        .orEmpty()
}

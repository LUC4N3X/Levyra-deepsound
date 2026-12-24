package com.luc4n3x.levyra.desktop.core.catalog

import com.luc4n3x.levyra.desktop.core.model.CollectionKind
import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.domain.artistDisplayCandidates
import com.luc4n3x.levyra.domain.creditedArtistCandidates
import com.luc4n3x.levyra.domain.isNavigableArtistName
import com.luc4n3x.levyra.domain.primaryArtistSegment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

internal suspend fun resolveCreditedArtists(
    credit: String,
    findArtist: suspend (String) -> CollectionRef?
): List<CollectionRef> = coroutineScope {
    val names = creditedArtistCandidates(credit).filter(::isNavigableArtistName)
    if (names.size < 2) return@coroutineScope listOf(unresolvedArtist(credit.trim()))

    suspend fun find(name: String): CollectionRef? = try {
        findArtist(name)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    find(credit)?.let { return@coroutineScope listOf(it) }
    val found = names.map { name -> async { find(name) } }.awaitAll()
    if (artistDisplayCandidates(credit).isEmpty() && found.any { it == null }) {
        return@coroutineScope listOf(unresolvedArtist(primaryArtistSegment(credit)))
    }
    names.mapIndexed { index, name -> found[index] ?: unresolvedArtist(name) }
}

private fun unresolvedArtist(name: String) = CollectionRef(name, name, url = "", kind = CollectionKind.ARTIST)

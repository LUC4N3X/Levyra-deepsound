package com.luc4n3x.levyra.desktop.core.catalog

import com.luc4n3x.levyra.desktop.core.model.CollectionKind
import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.domain.primaryArtistSegment
import com.luc4n3x.levyra.domain.resolveArtistCredit
import kotlinx.coroutines.CancellationException

fun unresolvedArtist(name: String) = CollectionRef(name, name, url = "", kind = CollectionKind.ARTIST)

fun Track.artistRef(): CollectionRef =
    if (artistUrl.isBlank()) unresolvedArtist(artist)
    else CollectionRef(CatalogMapper.collectionIdOf(artistUrl), artist, url = artistUrl, kind = CollectionKind.ARTIST)

internal suspend fun resolveCreditedArtists(
    credit: String,
    findArtist: suspend (String) -> CollectionRef?
): List<CollectionRef> = resolveArtistCredit(credit, ::unresolvedArtist) { name ->
    try {
        findArtist(name)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}.distinctBy { artist -> artist.url.ifBlank { artist.title } }
    .ifEmpty { listOf(unresolvedArtist(primaryArtistSegment(credit))) }

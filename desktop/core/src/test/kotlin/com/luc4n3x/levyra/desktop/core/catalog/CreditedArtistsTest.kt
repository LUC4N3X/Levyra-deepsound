package com.luc4n3x.levyra.desktop.core.catalog

import com.luc4n3x.levyra.desktop.core.model.CollectionKind
import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class CreditedArtistsTest {
    @Test fun combinedArtistNameIsNotSplit() {
        assertEquals(listOf("Tyler, The Creator"), titles("Tyler, The Creator", "Tyler, The Creator", "Tyler"))
    }

    @Test fun listKeepsArtistsWithoutAMatch() {
        assertEquals(listOf("Fred De Palma", "Anitta", "Emis Killa"), titles("Fred De Palma, Anitta, Emis Killa", "Anitta"))
    }

    @Test fun groupInsideAListStaysWhole() {
        assertEquals(
            listOf("Simon & Garfunkel", "Guest"),
            titles("Simon & Garfunkel, Guest", "Simon & Garfunkel", "Simon", "Garfunkel", "Guest")
        )
        assertEquals(
            listOf("Fred De Palma", "Anitta", "Emis Killa"),
            titles("Fred De Palma, Anitta & Emis Killa", "Anitta", "Emis Killa")
        )
        assertEquals(
            listOf("Fred De Palma", "Anitta", "Emis Killa", "Elodie"),
            titles("Fred De Palma, Anitta & Emis Killa & Elodie", "Anitta", "Emis Killa", "Elodie")
        )
    }

    @Test fun pairSplitsOnlyWhenBothArtistsExist() {
        assertEquals(listOf("Lady Gaga", "Bruno Mars"), titles("Lady Gaga & Bruno Mars", "Lady Gaga", "Bruno Mars"))
        assertEquals(listOf("Lady Gaga"), titles("Lady Gaga & Bruno Mars", "Lady Gaga"))
    }

    @Test fun offlineLookupStillListsTheArtists() {
        val artists = runBlocking { resolveCreditedArtists("Fred De Palma, Anitta") { throw IOException("offline") } }
        assertEquals(listOf("Fred De Palma", "Anitta"), artists.map(CollectionRef::title))
    }

    private fun titles(credit: String, vararg known: String): List<String> = runBlocking {
        resolveCreditedArtists(credit) { name ->
            CollectionRef(name, name, url = "https://music.youtube.com/channel/$name", kind = CollectionKind.ARTIST)
                .takeIf { name in known }
        }.map(CollectionRef::title)
    }
}

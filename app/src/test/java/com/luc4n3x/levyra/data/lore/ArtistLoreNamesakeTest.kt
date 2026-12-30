package com.luc4n3x.levyra.data.lore

import com.luc4n3x.levyra.domain.ArtistBiography
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistLoreNamesakeTest {
    private val article = "Synthetic is a rock band formed in 1999. " +
        "The band released Loud Nights and Live in the City, two albums that brought the musicians a wide audience at home."

    @Test
    fun anArticleIsAcceptedOnlyForTheArtistWhoseReleasesItMentions() {
        assertTrue(ArtistLoreRepository.mentionsReleases("Synthetic", article, listOf("Loud Nights (Deluxe)", "Live in the City", "Other")))
        assertFalse(ArtistLoreRepository.mentionsReleases("Synthetic", article, listOf("Slow Rivers", "Loud Nights")))
        assertFalse(ArtistLoreRepository.mentionsReleases("Synthetic", article, listOf("Synthetic")))
        assertFalse(ArtistLoreRepository.mentionsReleases("Synthetic", article, emptyList()))
    }

    @Test
    fun aNamesakeNeverReceivesTheBiographyOfTheOtherArtist() {
        val namesakes = listOf("Q1", "Q2")

        assertEquals("Q1", biography(namesakes, listOf("Loud Nights", "Live in the City"))?.entityId)
        assertNull(biography(namesakes, listOf("Slow Rivers", "Northern Light")))
    }

    @Test
    fun aUniqueNameKeepsItsBiographyWithoutMatchingReleases() {
        assertEquals("Q1", biography(listOf("Q1"), listOf("Slow Rivers", "Northern Light"))?.entityId)
        assertEquals("Q1", biography(listOf("Q1"), emptyList())?.entityId)
    }

    private fun biography(entityIds: List<String>, releases: List<String>): ArtistBiography? = runBlocking {
        val client = OkHttpClient.Builder().addInterceptor(Interceptor { chain ->
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(respond(chain.request().url, entityIds).toResponseBody())
                .build()
        }).build()
        ArtistLoreRepository(null, client, "test").observe("Synthetic", "UCsynthetic", "en") { releases }.firstOrNull()
    }

    private fun respond(url: HttpUrl, entityIds: List<String>): String = when {
        url.host.endsWith("wikipedia.org") ->
            """{"query":{"pages":[{"pageid":1,"title":"Synthetic (band)","description":"rock band","extract":"$article",
                "pageprops":{"wikibase_item":"Q1"}}]}}"""
        url.queryParameter("action") == "wbsearchentities" ->
            entityIds.joinToString(",", """{"search":[""", "]}") { """{"id":"$it","label":"Synthetic","description":"rock band"}""" }
        else ->
            entityIds.joinToString(",", """{"entities":{""", "}}") { id ->
                val sitelinks = if (id == "Q1") """{"enwiki":{"title":"Synthetic (band)"}}""" else "{}"
                """"$id":{"labels":{"en":{"value":"Synthetic"}},"descriptions":{"en":{"value":"rock band"}},"sitelinks":$sitelinks,
                    "claims":{"P31":[{"mainsnak":{"datavalue":{"value":{"id":"Q215380"}}}}]}}"""
            }
    }
}

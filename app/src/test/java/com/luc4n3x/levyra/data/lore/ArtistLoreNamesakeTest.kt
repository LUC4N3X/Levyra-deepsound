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

private const val SPARSE = "Q3"
private const val QUIET_TITLE = "Synthetic (duo)"

class ArtistLoreNamesakeTest {
    private val article = "Synthetic is a rock band formed in 1999. " +
        "The band released Loud Nights and Live in the City, two albums that brought the musicians a wide audience at home."
    private val quiet = "Synthetic is a duo formed in 2004. " +
        "The duo released Slow Rivers and Northern Light, two records that critics praised for their calm and patient sound."

    @Test
    fun anArticleIsAcceptedOnlyForTheArtistWhoseReleasesItMentions() {
        assertTrue(ArtistLoreRepository.mentionsReleases("Synthetic", article, listOf("Loud Nights (Deluxe)", "Live in the City", "Other")))
        assertFalse(ArtistLoreRepository.mentionsReleases("Synthetic", article, listOf("Slow Rivers", "Loud Nights")))
        assertFalse(ArtistLoreRepository.mentionsReleases("Synthetic", article, listOf("Synthetic")))
        assertFalse(ArtistLoreRepository.mentionsReleases("Synthetic", article, emptyList()))
    }

    @Test
    fun ordinaryWordsAreNotMistakenForReleaseTitles() {
        val prose = "After years away from home the members found new love for the stage."

        assertFalse(ArtistLoreRepository.mentionsReleases("Synthetic", prose, listOf("Home", "Love")))
        assertFalse(ArtistLoreRepository.mentionsReleases("Synthetic", prose, listOf("From Home", "New Love")))
        assertTrue(ArtistLoreRepository.mentionsReleases("Synthetic", "$prose They released Home and Love.", listOf("Home", "Love")))
        assertTrue(ArtistLoreRepository.mentionsReleases("Synthetic", "They released slow rivers of glass and all the quiet hours.", listOf("Slow Rivers of Glass", "All the Quiet Hours")))
    }

    @Test
    fun aNamesakeNeverReceivesTheBiographyOfTheOtherArtist() {
        val namesakes = listOf("Q1", "Q2")

        assertEquals("Q1", biography(namesakes, listOf("Loud Nights", "Live in the City"))?.entityId)
        assertNull(biography(namesakes, listOf("Slow Rivers", "Northern Light")))
        assertNull(biography(namesakes, listOf("Loud Nights")))
        assertNull(biography(listOf("Q1", SPARSE), listOf("Slow Rivers", "Northern Light")))
    }

    @Test
    fun aUniqueNameKeepsItsBiographyWithoutMatchingReleases() {
        assertEquals("Q1", biography(listOf("Q1"), listOf("Slow Rivers", "Northern Light"))?.entityId)
        assertEquals("Q1", biography(listOf("Q1"), emptyList())?.entityId)
    }

    @Test
    fun theLessKnownNamesakeReceivesItsOwnBiography() {
        listOf(listOf("Q1", "Q2"), listOf("Q2", "Q1")).forEach { order ->
            assertEquals("Q2", biography(order, listOf("Slow Rivers", "Northern Light"), quietArticle = quiet)?.entityId)
        }
    }

    @Test
    fun anArticleOfAnotherEntityNeedsEvidence() {
        assertNull(biography(listOf("Q2"), listOf("Slow Rivers", "Northern Light")))
    }

    @Test
    fun aSearchWithoutTheDescribedArtistDoesNotProveAUniqueName() {
        assertNull(biography(emptyList(), listOf("Slow Rivers", "Northern Light")))
        assertNull(biography(listOf("Q1"), listOf("Slow Rivers", "Northern Light"), searchError = true))
    }

    @Test
    fun anotherTranslationIsReadWhenTheFirstOneNamesNoRelease() {
        val articles = mapOf(
            "it" to "Synthetic is a rock band formed in 1999 by two friends, known for long tours and for a very loyal audience.",
            "es" to article
        )

        assertEquals("es", biography(listOf("Q1", "Q2"), listOf("Loud Nights", "Live in the City"), articles)?.languageCode)
    }

    private fun biography(
        entityIds: List<String>,
        releases: List<String>,
        articles: Map<String, String> = mapOf("en" to article),
        quietArticle: String? = null,
        searchError: Boolean = false
    ): ArtistBiography? = runBlocking {
        val client = OkHttpClient.Builder().addInterceptor(Interceptor { chain ->
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body((if (searchError && "wikidata" in chain.request().url.host) """{"error":{"code":"ratelimited"}}"""
                    else respond(chain.request().url, entityIds, articles, quietArticle)).toResponseBody())
                .build()
        }).build()
        ArtistLoreRepository(null, client, "test").observe("Synthetic", "UCsynthetic", "en") { releases }.firstOrNull()
    }

    private fun respond(
        url: HttpUrl,
        entityIds: List<String>,
        articles: Map<String, String>,
        quietArticle: String?
    ): String = when {
        url.queryParameter("titles") == QUIET_TITLE ->
            """{"query":{"pages":[{"pageid":2,"title":"$QUIET_TITLE","description":"rock band","extract":"$quietArticle",
                "pageprops":{"wikibase_item":"Q2"}}]}}"""
        url.host.endsWith("wikipedia.org") -> articles[url.host.substringBefore('.')]?.let {
            """{"query":{"pages":[{"pageid":1,"title":"Synthetic (band)","description":"rock band","extract":"$it",
                "pageprops":{"wikibase_item":"Q1"}}]}}"""
        } ?: "{}"
        url.queryParameter("action") == "wbsearchentities" ->
            entityIds.joinToString(",", """{"search":[""", "]}") { """{"id":"$it","label":"Synthetic","description":"${if (it == SPARSE) "singer" else "rock band"}"}""" }
        else ->
            entityIds.joinToString(",", """{"entities":{""", "}}") { id ->
                val sitelinks = when {
                    id == "Q1" -> articles.keys.joinToString(",", "{", "}") { """"${it}wiki":{"title":"Synthetic (band)"}""" }
                    id == "Q2" && quietArticle != null -> """{"enwiki":{"title":"$QUIET_TITLE"}}"""
                    else -> "{}"
                }
                """"$id":{"labels":{"en":{"value":"Synthetic"}},"descriptions":{"en":{"value":"${if (id == SPARSE) "singer" else "rock band"}"}},"sitelinks":$sitelinks,
                    "claims":{"P31":[{"mainsnak":{"datavalue":{"value":{"id":"${if (id == SPARSE) "Q5" else "Q215380"}"}}}}]}}"""
            }
    }
}

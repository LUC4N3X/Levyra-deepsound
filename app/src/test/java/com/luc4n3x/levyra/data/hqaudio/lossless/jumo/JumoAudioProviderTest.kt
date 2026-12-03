package com.luc4n3x.levyra.data.hqaudio.lossless.jumo

import com.luc4n3x.levyra.data.hqaudio.AlternativeTrackCandidate
import com.luc4n3x.levyra.data.hqaudio.AudioQualityTier
import com.luc4n3x.levyra.data.hqaudio.ProviderFailure
import com.luc4n3x.levyra.data.hqaudio.ProviderSearchOutcome
import com.luc4n3x.levyra.data.hqaudio.ProviderStreamOutcome
import com.luc4n3x.levyra.data.hqaudio.StreamRejection
import kotlinx.coroutines.runBlocking
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JumoAudioProviderTest {

    private fun mockClient(responder: (Request) -> Response): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor { chain ->
                responder(chain.request())
            }
            .build()
    }

    private fun jsonResponse(req: Request, body: String, code: Int = 200): Response {
        return Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code == 200) "OK" else "Error")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
    }

    private val searchJson = """
    {
      "tracks": {
        "items": [
          {
            "id": "9140024",
            "title": "One More Time",
            "duration": 320.4,
            "isrc": "GBDUW0000053",
            "hires": true,
            "performer": { "name": "Daft Punk" },
            "album": { "id": "0886443927087", "title": "Discovery" }
          }
        ]
      }
    }
    """.trimIndent()

    private val albumJson = """
    {
      "tracks": {
        "items": [
          {
            "id": "9140024",
            "fetchUrls": {
              "6": "https://jumo-dl.pages.dev/ozkawvklxavyyqcr?p=synthetic_descriptor"
            }
          }
        ]
      }
    }
    """.trimIndent()

    private val descriptorJson = """
    {
      "qb": {
        "effective_format": "6",
        "n_segments": 2,
        "preview": false,
        "content_key": "00112233445566778899aabbccddeeff",
        "url_template": "https://streaming-qobuz-sec.akamaized.net/file?s=${'$'}SEGMENT${'$'}",
        "container": "flac"
      }
    }
    """.trimIndent()

    private val initBytes = JumoBase64Url.decode("AAAAFGZ0eXBtcDQybXA0MmlzbzYAAABxdXVpZMfHXfD92VHpj8IpceSs-NIAAAAAAIt3OAABPCIAAKxEEAIAAAAAAAAAAAAqZkxhQwAFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8gISIjJCUmJygpAAACAAAAQgAAEgAAAAAjAAAkAAAAABhtb292AAAAAAAAAAAAAAAAAAAAAA")

    @Test
    fun searchMapsTracksToAlternativeTrackCandidates() = runBlocking {
        val http = mockClient { req ->
            val url = req.url.toString()
            when {
                url.contains(JumoClient.REGIONS_PATH) -> jsonResponse(req, """{"default":"US"}""")
                url.contains(JumoClient.SEARCH_PATH) -> jsonResponse(req, searchJson)
                else -> jsonResponse(req, "{}", 404)
            }
        }

        val provider = JumoAudioProvider(http)
        val outcome = provider.search("Daft Punk", 1)

        assertTrue(outcome is ProviderSearchOutcome.Found)
        val candidates = (outcome as ProviderSearchOutcome.Found).candidates
        assertEquals(1, candidates.size)
        val c = candidates.first()
        assertEquals("jumo", c.providerId)
        assertEquals("0886443927087:9140024", c.providerTrackId)
        assertEquals("One More Time", c.title)
        assertEquals("Daft Punk", c.primaryArtists.first())
        assertEquals("Discovery", c.album)
        assertEquals(320, c.durationSeconds)
        assertEquals("GBDUW0000053", c.isrc)
    }

    @Test
    fun resolveStreamDownloadsInitAndRegistersStreamSpec() = runBlocking {
        val http = mockClient { req ->
            val url = req.url.toString()
            when {
                url.contains(JumoClient.REGIONS_PATH) -> jsonResponse(req, """{"default":"US"}""")
                url.contains(JumoClient.ALBUM_PATH) -> jsonResponse(req, albumJson)
                url.contains(JumoClient.FETCH_PATH) -> jsonResponse(req, descriptorJson)
                url.contains("streaming-qobuz-sec.akamaized.net") && url.contains("s=0") -> {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(initBytes.toResponseBody("application/octet-stream".toMediaType()))
                        .build()
                }
                else -> jsonResponse(req, "{}", 404)
            }
        }

        val provider = JumoAudioProvider(http)
        val candidate = AlternativeTrackCandidate(
            providerId = "jumo",
            providerTrackId = "0886443927087:9140024",
            title = "One More Time",
            primaryArtists = listOf("Daft Punk"),
            featuredArtists = emptyList(),
            album = "Discovery",
            durationSeconds = 320,
            explicit = false,
            isrc = "GBDUW0000053"
        )

        val outcome = provider.resolveStream(candidate)
        assertTrue(outcome is ProviderStreamOutcome.Resolved)

        val resolved = (outcome as ProviderStreamOutcome.Resolved).stream
        assertEquals("jumo", resolved.providerId)
        assertEquals("0886443927087:9140024", resolved.providerTrackId)
        assertTrue(JumoStreamSpec.isJumoUri(resolved.url))
        assertEquals(AudioQualityTier.LOSSLESS_HI_RES, resolved.tier)
        assertEquals("flac", resolved.container)
        assertEquals("audio/flac", resolved.mimeType)

        val spec = JumoStreamRegistry.getFromUri(resolved.url)
        assertTrue(spec != null)
        assertEquals("9140024", spec?.trackId)
        assertEquals(2, spec?.segmentCount)
    }

    @Test
    fun resolveStreamPagesThroughLargeAlbumUntilTrackIsFound() = runBlocking {
        val firstPageItems = (1..50).joinToString(",") { """{"id":"filler$it","fetchUrls":{}}""" }
        val firstPage = """{"tracks":{"total":51,"items":[$firstPageItems]}}"""
        val requestedOffsets = mutableListOf<String?>()
        val http = mockClient { req ->
            val url = req.url.toString()
            when {
                url.contains(JumoClient.REGIONS_PATH) -> jsonResponse(req, """{"default":"US"}""")
                url.contains(JumoClient.ALBUM_PATH) -> {
                    val offset = req.url.queryParameter("track_offset")
                    requestedOffsets += offset
                    if (offset == "0") jsonResponse(req, firstPage) else jsonResponse(req, albumJson)
                }
                url.contains(JumoClient.FETCH_PATH) -> jsonResponse(req, descriptorJson)
                url.contains("streaming-qobuz-sec.akamaized.net") && url.contains("s=0") -> {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(initBytes.toResponseBody("application/octet-stream".toMediaType()))
                        .build()
                }
                else -> jsonResponse(req, "{}", 404)
            }
        }

        val candidate = AlternativeTrackCandidate(
            providerId = "jumo",
            providerTrackId = "0886443927087:9140024",
            title = "One More Time",
            primaryArtists = listOf("Daft Punk"),
            featuredArtists = emptyList(),
            album = "Discovery",
            durationSeconds = 320,
            explicit = false,
            isrc = "GBDUW0000053"
        )

        val outcome = JumoAudioProvider(http).resolveStream(candidate)
        assertTrue(outcome is ProviderStreamOutcome.Resolved)
        assertEquals(listOf("0", "50"), requestedOffsets)
    }

    @Test
    fun searchKeepsTrackPerformerOverAlbumArtist() = runBlocking {
        val json = """
        {
          "tracks": {
            "items": [
              {
                "id": "1",
                "title": "Guest Song",
                "duration": 200,
                "performer": { "name": "Guest Singer" },
                "album": { "id": "a1", "title": "Tribute", "artist": { "name": "Album Owner" } }
              },
              {
                "id": "2",
                "title": "Owner Song",
                "duration": 210,
                "performer": { "name": "" },
                "album": { "id": "a1", "title": "Tribute", "artist": { "name": "Album Owner" } }
              }
            ]
          }
        }
        """.trimIndent()
        val http = mockClient { req ->
            val url = req.url.toString()
            when {
                url.contains(JumoClient.REGIONS_PATH) -> jsonResponse(req, """{"default":"US"}""")
                url.contains(JumoClient.SEARCH_PATH) -> jsonResponse(req, json)
                else -> jsonResponse(req, "{}", 404)
            }
        }

        val outcome = JumoAudioProvider(http).search("Tribute", 1)
        assertTrue(outcome is ProviderSearchOutcome.Found)
        val byId = (outcome as ProviderSearchOutcome.Found).candidates.associateBy { it.providerTrackId }
        assertEquals(listOf("Guest Singer"), byId.getValue("a1:1").primaryArtists)
        assertEquals(listOf("Album Owner"), byId.getValue("a1:2").primaryArtists)
    }

    @Test
    fun previewStreamIsRejected() = runBlocking {
        val previewDescriptor = """
        {
          "qb": {
            "effective_format": "6",
            "n_segments": 1,
            "preview": true,
            "content_key": "00112233445566778899aabbccddeeff",
            "url_template": "https://streaming-qobuz-sec.akamaized.net/file?s=${'$'}SEGMENT${'$'}",
            "container": "flac"
          }
        }
        """.trimIndent()

        val http = mockClient { req ->
            val url = req.url.toString()
            when {
                url.contains(JumoClient.REGIONS_PATH) -> jsonResponse(req, """{"default":"US"}""")
                url.contains(JumoClient.ALBUM_PATH) -> jsonResponse(req, albumJson)
                url.contains(JumoClient.FETCH_PATH) -> jsonResponse(req, previewDescriptor)
                else -> jsonResponse(req, "{}", 404)
            }
        }

        val provider = JumoAudioProvider(http)
        val candidate = AlternativeTrackCandidate(
            providerId = "jumo",
            providerTrackId = "0886443927087:9140024",
            title = "One More Time",
            primaryArtists = listOf("Daft Punk"),
            featuredArtists = emptyList(),
            album = "Discovery",
            durationSeconds = 320,
            explicit = false,
            isrc = "GBDUW0000053"
        )

        val outcome = provider.resolveStream(candidate)
        assertTrue(outcome is ProviderStreamOutcome.Unavailable)
        assertEquals(listOf(StreamRejection.NO_MEDIA), (outcome as ProviderStreamOutcome.Unavailable).rejections)
    }
}

package com.luc4n3x.levyra.desktop.core.stream

import com.luc4n3x.levyra.desktop.core.model.AudioQuality
import com.luc4n3x.levyra.desktop.core.model.PreferredCodec
import com.luc4n3x.levyra.desktop.core.model.Track
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class VisionOsStreamSourceTest {
    private val sentVisitors = mutableListOf<String>()
    private var issuedVisitors = 0
    private var refusal: String? = null
    private val source = VisionOsStreamSource(
        OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            val json = if (request.url.encodedPath.endsWith("visitor_id")) {
                """{"responseContext":{"visitorData":"visitor${++issuedVisitors}"}}"""
            } else {
                val visitor = request.header("X-Goog-Visitor-Id").orEmpty()
                sentVisitors += visitor
                refusal?.takeIf { visitor == "visitor1" } ?: playerResponse(visitor)
            }
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(json.toResponseBody("application/json".toMediaType())).build()
        }.build()
    )
    private val track = Track(id = "x", title = "T", videoUrl = "https://www.youtube.com/watch?v=abcdefghijk")

    @Test
    fun blockedVisitorIsReplacedAndTheFreshOneIsKept() {
        val probed = mutableListOf<String>()
        val verify = { url: String ->
            probed += url
            if ("visitor1" in url) StreamProbeVerdict.Forbidden else StreamProbeVerdict.Confirmed
        }

        val first = source.resolve(track, AudioQuality.entries.first(), PreferredCodec.entries.first(), verify)
        source.resolve(track, AudioQuality.entries.first(), PreferredCodec.entries.first(), verify)

        assertEquals(true, first?.url?.contains("visitor2"))
        assertEquals(listOf("visitor1", "visitor2", "visitor2"), sentVisitors)
        assertEquals(3, probed.size)
    }

    @Test
    fun thirdBlockedVisitorEndsTheAttemptAndIsNotReused() {
        assertThrows(java.io.IOException::class.java) {
            source.resolve(track, AudioQuality.entries.first(), PreferredCodec.entries.first()) { StreamProbeVerdict.Forbidden }
        }
        assertEquals(listOf("visitor1", "visitor2", "visitor3"), sentVisitors)

        source.resolve(track, AudioQuality.entries.first(), PreferredCodec.entries.first()) { StreamProbeVerdict.Confirmed }
        assertEquals("visitor4", sentVisitors.last())
    }

    @Test
    fun botCheckInAnyLanguageRetriesTheSameSongWithAFreshVisitor() {
        refusal = """{"playabilityStatus":{"status":"LOGIN_REQUIRED","reason":"Melde dich an, damit wir sehen, dass du kein Bot bist"}}"""

        val resolved = source.resolve(track, AudioQuality.entries.first(), PreferredCodec.entries.first()) { StreamProbeVerdict.Confirmed }

        assertEquals(true, resolved?.url?.contains("visitor2"))
        assertEquals(listOf("visitor1", "visitor2"), sentVisitors)
    }

    @Test
    fun privateAndAgeRestrictedVideosKeepTheVisitor() {
        listOf(
            """{"playabilityStatus":{"status":"LOGIN_REQUIRED","messages":["Dieses Video ist privat."]}}""",
            """{"playabilityStatus":{"status":"LOGIN_REQUIRED","desktopLegacyAgeGateReason":1}}"""
        ).forEach { response ->
            refusal = response
            assertNull(source.resolve(track, AudioQuality.entries.first(), PreferredCodec.entries.first()) { StreamProbeVerdict.Confirmed })
        }
        assertEquals(listOf("visitor1", "visitor1"), sentVisitors)
    }

    @Test
    fun lateRefusalOfTheOldVisitorKeepsTheNewOne() {
        val verify = { url: String ->
            if ("visitor1" in url) StreamProbeVerdict.Forbidden else StreamProbeVerdict.Confirmed
        }
        var overlapping = true

        source.resolve(track, AudioQuality.entries.first(), PreferredCodec.entries.first()) { url ->
            if (overlapping) {
                overlapping = false
                source.resolve(track, AudioQuality.entries.first(), PreferredCodec.entries.first(), verify)
            }
            verify(url)
        }

        assertEquals(listOf("visitor1", "visitor1", "visitor2", "visitor2"), sentVisitors)
        assertEquals(2, issuedVisitors)
    }

    @Test
    fun otherRejectionsTryTheNextFormatWithTheSameVisitor() {
        var probes = 0
        source.resolve(track, AudioQuality.entries.first(), PreferredCodec.entries.first()) {
            if (++probes == 1) StreamProbeVerdict.Rejected else StreamProbeVerdict.Confirmed
        }
        assertEquals(2, probes)
        assertEquals(listOf("visitor1"), sentVisitors)
    }

    private fun playerResponse(visitor: String): String {
        val formats = listOf(251 to "audio/webm; codecs=\\\"opus\\\"", 140 to "audio/mp4; codecs=\\\"mp4a.40.2\\\"")
            .joinToString(",") { (itag, mime) ->
                """{"itag":$itag,"mimeType":"$mime","bitrate":128000,"url":"https://r1.googlevideo.com/videoplayback?itag=$itag&v=$visitor"}"""
            }
        return """{"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[$formats]}}"""
    }
}

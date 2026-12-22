package com.luc4n3x.levyra.desktop.core.stream

import com.luc4n3x.levyra.data.hqaudio.ProviderHttpResponse
import com.luc4n3x.levyra.data.hqaudio.tidal.TidalDashManifest
import com.luc4n3x.levyra.desktop.core.localmusic.resolveLocalFile
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.Files
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DesktopDashRelayTest {
    @get:Rule val folder = TemporaryFolder()
    private val fetched = mutableListOf<HttpUrl>()
    private val relay = DesktopDashRelay { url ->
        fetched += url
        if (url.encodedPath.endsWith("/3")) ProviderHttpResponse(410, emptyMap(), ByteArray(0))
        else ProviderHttpResponse(200, emptyMap(), "part ${url.encodedPath}".toByteArray())
    }

    @After fun close() = relay.close()

    private fun manifest(base: String) = TidalDashManifest("PT12.000S", 44_100, "${base}0".toHttpUrl(),
        base + TidalDashManifest.NUMBER_TOKEN, 1, listOf(176_128L to 1, 176_000L to 0), 44_100, 900_000, 2, 16)

    private fun write(manifest: TidalDashManifest) =
        folder.root.toPath().resolve("source.mpd").also { Files.write(it, manifest.toMpd()) }.toUri().toString()

    private fun get(url: String): Pair<Int, String> = (URI(url).toURL().openConnection() as HttpURLConnection).run {
        responseCode to if (responseCode == 200) inputStream.use { it.readBytes().decodeToString() } else ""
    }

    @Test
    fun localPlayerReadsSegmentsThroughTheRelay() {
        val playback = relay.playbackUrl(write(manifest("https://loudl.top/api/download/tidal:42/segment/")))
        val text = Files.readString(resolveLocalFile(playback)!!)
        val template = Regex("media=\"([^\"]+)\"").find(text)!!.groupValues[1]
        assertTrue(template.startsWith("http://127.0.0.1:"))
        assertEquals(200 to "part /api/download/tidal:42/segment/2", get(template.replace("\$Number\$", "2")))
        assertEquals(410, get(template.replace("\$Number\$", "3")).first)
        assertEquals(404, get(template.replace("\$Number\$", "other")).first)
        assertEquals(404, get(template.substringBefore("/dash/") + "/dash/guess/tidal:42/1").first)
        assertEquals(2, fetched.size)
    }

    @Test
    fun directManifestsStayUntouched() {
        val source = write(manifest("https://media.tidal.com/track/"))
        assertEquals(source, relay.playbackUrl(source))
    }
}

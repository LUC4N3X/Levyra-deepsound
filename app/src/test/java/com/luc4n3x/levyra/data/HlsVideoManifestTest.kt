package com.luc4n3x.levyra.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HlsVideoManifestTest {
    private val variants = """
        #EXT-X-STREAM-INF:BANDWIDTH=129053,CODECS="avc1.4D400C,mp4a.40.5",RESOLUTION=256x144,FRAME-RATE=24,AUDIO="233",CLOSED-CAPTIONS=NONE
        https://manifest/hls_playlist/144/index.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=3602952,CODECS="avc1.640028,mp4a.40.2",RESOLUTION=1920x1080,FRAME-RATE=29.97,AUDIO="234",CLOSED-CAPTIONS=NONE
        https://manifest/hls_playlist/1080/index.m3u8
    """.trimIndent()

    private fun audio(group: String, name: String, language: String, content: String, default: String = "NO") =
        "#EXT-X-MEDIA:URI=\"https://manifest/hls_playlist/$name-$group/index.m3u8\",TYPE=AUDIO,GROUP-ID=\"$group\"," +
            "LANGUAGE=\"$language\",NAME=\"$name, $content\",YT-EXT-XTAGS=\"acont=$content:lang=$language\",DEFAULT=$default"

    private fun master(vararg media: String) = (listOf("#EXTM3U") + media + variants).joinToString("\n")

    @Test
    fun everyResolutionBecomesASeparateVideoCandidate() {
        val manifest = parseHlsVideoManifest(
            master(
                "#EXT-X-MEDIA:URI=\"https://manifest/low.m3u8\",TYPE=AUDIO,GROUP-ID=\"233\",NAME=\"Default\",DEFAULT=YES",
                "#EXT-X-MEDIA:URI=\"https://manifest/high.m3u8\",TYPE=AUDIO,GROUP-ID=\"234\",NAME=\"Default\",DEFAULT=YES",
                "#EXT-X-MEDIA:URI=\"https://manifest/subs.m3u8\",TYPE=SUBTITLES,GROUP-ID=\"234\",NAME=\"English\""
            ),
            preferredLanguage = ""
        )!!

        assertEquals("https://manifest/high.m3u8", manifest.audioUrl)
        assertEquals(listOf(144, 1080), manifest.videoCandidates.map { it.height })
        val best = manifest.videoCandidates.last()
        assertEquals("https://manifest/hls_playlist/1080/index.m3u8", best.url)
        assertEquals("avc1.640028", best.codec)
        assertEquals(1920, best.width)
        assertEquals(29, best.fps)
        assertEquals(3602952, best.bitrate)
        assertEquals(false, best.muxed)
    }

    @Test
    fun dubbedVideosKeepTheOriginalAudioUnlessALanguageIsPreferred() {
        val dubbed = master(
            audio("234", "Italiano", "it", "dubbed"),
            audio("234", "English", "en-US", "original"),
            audio("233", "English", "en-US", "original")
        )

        assertEquals("https://manifest/hls_playlist/English-234/index.m3u8", parseHlsVideoManifest(dubbed, "")?.audioUrl)
        assertEquals("https://manifest/hls_playlist/Italiano-234/index.m3u8", parseHlsVideoManifest(dubbed, "it")?.audioUrl)
    }

    @Test
    fun audioCarriedByTheVideoStreamIsNotReplacedByADub() {
        val inBandOriginal = master(
            "#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"234\",LANGUAGE=\"en-US\",NAME=\"English, original\"," +
                "YT-EXT-XTAGS=\"acont=original:lang=en-US\",DEFAULT=NO",
            audio("234", "Italiano", "it", "dubbed")
        )

        assertNull(parseHlsVideoManifest(inBandOriginal, ""))
        assertEquals("https://manifest/hls_playlist/Italiano-234/index.m3u8", parseHlsVideoManifest(inBandOriginal, "it")?.audioUrl)
    }

    @Test
    fun oneRungMasterIsNotReusableOnceItsVideoOrAudioIsBlocked() {
        val video = "https://manifest/hls_playlist/360/index.m3u8"
        val manifest = parseHlsVideoManifest(
            listOf(
                "#EXTM3U",
                audio("234", "English", "en-US", "original"),
                "#EXT-X-STREAM-INF:BANDWIDTH=700000,CODECS=\"avc1.4D401E,mp4a.40.2\",RESOLUTION=640x360,AUDIO=\"234\"",
                video
            ).joinToString("\n"),
            ""
        )!!

        assertEquals(listOf(video), manifest.videoCandidates.map { it.url })
        assertFalse(manifest.hasBlockedStream { false })
        assertTrue(manifest.hasBlockedStream { it == video })
        assertTrue(manifest.hasBlockedStream { it == manifest.audioUrl })
    }

    @Test
    fun videoCodecIsFoundWhateverTheAudioCodecAndOrder() {
        listOf("ac-3,avc1.640028", "mp4a.40.2,avc1.640028", "avc1.640028,mp4a.40.2").forEach { codecs ->
            val manifest = parseHlsVideoManifest(
                master(audio("234", "English", "en-US", "original")).replace("avc1.640028,mp4a.40.2", codecs),
                ""
            )!!
            assertEquals(codecs, "avc1.640028", manifest.videoCandidates.last().codec)
        }
    }

    @Test
    fun manifestsWithoutASeparateAudioTrackAreNotSplit() {
        assertNull(parseHlsVideoManifest(master(), ""))
        assertNull(
            parseHlsVideoManifest(master("#EXT-X-MEDIA:URI=\"audio.m3u8\",TYPE=AUDIO,GROUP-ID=\"234\",NAME=\"Default\""), "")
        )
        assertNull(parseHlsVideoManifest("#EXTM3U\n#EXTINF:5,\nhttps://manifest/segment.ts", ""))
    }
}

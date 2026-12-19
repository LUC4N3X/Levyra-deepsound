package com.luc4n3x.levyra.player.offline

import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineExportPipelineTest {
    @Test
    fun continuousProgressIsMonotonicAndBounded() {
        val length = 10_000L
        val samples = listOf(0L, 500L, 2_500L, 5_000L, 9_500L, 10_000L)
            .map { offlineContinuousDownloadProgress(it, length) }

        assertEquals(12, samples.first())
        assertEquals(80, samples.last())
        assertTrue(samples.zipWithNext().all { (first, second) -> second >= first })
        assertTrue(samples.all { it in 12..80 })
    }

    @Test
    fun continuousProgressNeverExceedsCompletedBytes() {
        assertEquals(80, offlineContinuousDownloadProgress(15_000L, 10_000L))
        assertEquals(12, offlineContinuousDownloadProgress(-1L, 10_000L))
        assertEquals(12, offlineContinuousDownloadProgress(5_000L, -1L))
    }

    @Test
    fun sequentialPrefetchIsSkippedForSourcesThatCannotStreamToTheEnd() {
        val adaptiveMp4Audio = "https://rr3---sn-example.googlevideo.com/videoplayback?itag=140&" +
            "mime=audio%2Fmp4&gir=yes&clen=3168361&c=ANDROID_VR"

        assertFalse(supportsContinuousPrefetch(adaptiveMp4Audio))
        assertTrue(supportsContinuousPrefetch("$adaptiveMp4Audio&ratebypass=yes"))
        assertFalse(supportsContinuousPrefetch("$adaptiveMp4Audio&pot=token-value"))
        assertFalse(
            supportsContinuousPrefetch(
                "https://rr3---sn-example.googlevideo.com/videoplayback?itag=251&" +
                    "mime=audio%2Fwebm&ratebypass=yes&clen=3168361"
            )
        )
    }

    @Test
    fun offlinePipelineAcceptsCompleteReelOrAttestedAudioSources() {
        val muxedReel = "https://rr3---sn-example.googlevideo.com/videoplayback?itag=18&" +
            "mime=video%2Fmp4&ratebypass=yes&clen=15857332"
        val attestedAudio = "https://rr3---sn-example.googlevideo.com/videoplayback?itag=140&" +
            "mime=audio%2Fmp4&gir=yes&clen=3168361&pot=token-value"
        val attestedWebAudio = "https://rr3---sn-example.googlevideo.com/videoplayback?itag=140&" +
            "mime=audio%2Fmp4&gir=yes&clen=3168361&c=WEB_REMIX&pot=token-value"
        val attestedMuxed = "https://rr3---sn-example.googlevideo.com/videoplayback?itag=18&" +
            "mime=video%2Fmp4&clen=15857332&c=WEB_REMIX&pot=token-value"
        val untrustedAttestedAudio = "https://media.example.com/videoplayback?itag=140&" +
            "mime=audio%2Fmp4&clen=3168361&pot=token-value"
        val legacyMp4 = "https://rr3---sn-example.googlevideo.com/videoplayback?itag=140&" +
            "mime=audio%2Fmp4&gir=yes&clen=3168361&ratebypass=yes&c=ANDROID_VR"
        val incompleteReel = "https://rr3---sn-example.googlevideo.com/videoplayback?itag=140&" +
            "mime=audio%2Fmp4&gir=yes&clen=3168361"

        assertTrue(isAllowedOfflineYoutubeSource("YouTube Android Reel", "", muxedReel))
        assertTrue(isAllowedOfflineYoutubeSource("", "YouTube Android Reel Audio", attestedAudio))
        assertTrue(isAllowedOfflineYoutubeSource("YouTube Music Web", "YouTube Music Web", attestedWebAudio))
        assertFalse(isAllowedOfflineYoutubeSource("YouTube Music Web", "YouTube Music Web", attestedMuxed))
        assertFalse(isAllowedOfflineYoutubeSource("YouTube Music Web", "", untrustedAttestedAudio))
        assertFalse(isAllowedOfflineYoutubeSource("YouTube Android VR", "LevyraExtractor", legacyMp4))
        assertFalse(isAllowedOfflineYoutubeSource("YouTube Android Reel Audio", "", incompleteReel))
    }

    @Test
    fun resolverRacesCloseOnlyOnSourcesThePipelineAccepts() {
        val attested = "https://rr3---sn-example.googlevideo.com/videoplayback?itag=140&" +
            "mime=audio%2Fmp4&gir=yes&clen=3168361&c=WEB_REMIX&pot=token-value"
        val withoutToken = "https://rr3---sn-example.googlevideo.com/videoplayback?itag=140&" +
            "mime=audio%2Fmp4&gir=yes&clen=3168361&ratebypass=yes&c=TVHTML5"
        val muxedAttested = "https://rr3---sn-example.googlevideo.com/videoplayback?itag=18&" +
            "mime=video%2Fmp4&clen=15857332&pot=token-value"

        assertTrue(isAttestedOfflineAudio(attested))
        assertFalse(isAttestedOfflineAudio(withoutToken))
        assertFalse(isAttestedOfflineAudio(muxedAttested))

        val resolver = Files.readString(sourceFile("data/PlaybackResolver.kt"))
        assertTrue(resolver.contains("val exportable = isAttestedOfflineAudio(stream.url)"))
        assertTrue(resolver.contains("if (isAttestedOfflineAudio(it.streamUrl)) winner.complete(it)"))
        assertTrue(resolver.contains("isAllowedOfflineExportSource(track) && ("))
    }

    @Test
    fun pipelineUsesMedia3CacheWriterAndYoutubeAwareDataSource() {
        val source = Files.readString(sourceFile("player/offline/OfflineExportPipeline.kt"))

        assertTrue(source.contains("CacheWriter"))
        assertTrue(source.contains("CacheDataSource.Factory()"))
        assertTrue(source.contains("LevyraYoutubeDataSource.Factory"))
        assertTrue(source.contains("PlaybackNetworkStack.playbackFactory"))
        assertTrue(source.contains("LevyraPlaybackCacheKey.offlineStream(track)"))
        assertFalse(source.contains("downloadAudioRanges("))
    }

    @Test
    fun workerPreservesProgressAcrossWorkManagerRetries() {
        val source = Files.readString(sourceFile("player/offline/work/OfflineExportWorker.kt"))

        assertTrue(source.contains("previousProgress = taskDao.byKey(taskKey)?.progress?.coerceIn(1, 99) ?: 1"))
        assertTrue(source.contains("\"RUNNING\", previousProgress"))
        assertTrue(source.contains("var persistedProgress = previousProgress"))
        assertTrue(source.contains("OfflineExportPipeline("))
        assertFalse(source.contains("\"RUNNING\", 1, \"\""))
    }

    private fun sourceFile(relativePath: String): Path {
        return sequenceOf(
            Path.of("app/src/main/java/com/luc4n3x/levyra/$relativePath"),
            Path.of("src/main/java/com/luc4n3x/levyra/$relativePath")
        ).firstOrNull(Files::exists) ?: error("Source file not found: $relativePath")
    }
}

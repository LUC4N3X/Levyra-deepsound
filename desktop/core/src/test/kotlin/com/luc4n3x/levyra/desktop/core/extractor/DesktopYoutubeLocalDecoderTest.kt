package com.luc4n3x.levyra.desktop.core.extractor

import com.luc4n3x.levyra.extraction.youtube.YoutubeChallengeException
import com.luc4n3x.levyra.extraction.youtube.YoutubeChallengeFailure
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.schabi.newpipe.extractor.exceptions.ParsingException
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

class DesktopYoutubeLocalDecoderTest {
    private val source get() = File("levyra-extraction/src/test/resources/youtube-challenges/declaration.js").readText()

    @Test fun resolvesMetadataAndDecodesLocally() {
        val decoder = DesktopYoutubeLocalDecoder(fetch = { url, _ -> if (url.endsWith("iframe_api")) "/s/player/1234abcd/" else source })
        assertEquals("1234abcd", decoder.getPlayerData("video").playerId)
        assertEquals(20770, decoder.getPlayerData("video").signatureTimestamp)
        assertEquals("fedcba", decoder.decodeBatch("1234abcd", mutableListOf("abcdef"), null).signatures["abcdef"])
    }

    @Test fun largeMixedBatchPreservesAllDistinctResults() {
        val decoder = DesktopYoutubeLocalDecoder(fetch = { url, _ -> if (url.endsWith("iframe_api")) "/s/player/1234abcd/" else source })
        val signatures = (1..70).map { "signature-$it" }
        val nParameters = (1..70).map { "throttle-$it" }
        val result = decoder.decodeBatch(
            "1234abcd",
            (signatures + signatures.first()).toMutableList(),
            (nParameters + nParameters.first()).toMutableList()
        )

        assertEquals(signatures.associateWith { it.reversed() }, result.signatures)
        assertEquals(nParameters.associateWith { it.reversed() }, result.nParameters)
        assertEquals("fedcba", decoder.decodeBatch("1234abcd", mutableListOf("abcdef"), null).signatures["abcdef"])
    }

    @Test fun concurrentCallersShareSourceAndRuntime() = runBlocking {
        val fetches = AtomicInteger()
        val decoder = DesktopYoutubeLocalDecoder(fetch = { url, _ ->
            fetches.incrementAndGet()
            if (url.endsWith("iframe_api")) "/s/player/1234abcd/" else source
        })
        val results = (1..8).map { async(Dispatchers.IO) {
            decoder.decodeBatch("1234abcd", mutableListOf("abcdef"), null).signatures["abcdef"]
        } }.awaitAll()
        assertEquals(listOf("fedcba"), results.distinct())
        assertEquals(2, fetches.get())
    }

    @Test fun playerVersionChangeRejectsOldMetadata() {
        var time = 1L
        var hash = "1234abcd"
        val decoder = DesktopYoutubeLocalDecoder(fetch = { url, _ -> if (url.endsWith("iframe_api")) "/s/player/$hash/" else source }, nowMillis = { time })
        decoder.getPlayerData("video")
        hash = "abcdef12"
        time += 6L * 60 * 60 * 1000 + 1
        try {
            decoder.decodeBatch("1234abcd", mutableListOf("abcdef"), null)
            fail("Expected stale player rejection")
        } catch (error: ParsingException) {
            assertEquals(YoutubeChallengeFailure.STALE_CONFIGURATION, (error.cause as YoutubeChallengeException).failure)
        }
        assertEquals("abcdef12", decoder.getPlayerData("video").playerId)
        assertEquals("fedcba", decoder.decodeBatch("abcdef12", mutableListOf("abcdef"), null).signatures["abcdef"])
    }

    @Test fun accessRestrictionKeepsItsDiagnosticCategory() {
        val decoder = DesktopYoutubeLocalDecoder(fetch = { _, _ -> throw YoutubeChallengeException(YoutubeChallengeFailure.ACCESS_RESTRICTION) })
        try {
            decoder.getPlayerData("video")
            fail("Expected access restriction")
        } catch (error: ParsingException) {
            assertEquals(YoutubeChallengeFailure.ACCESS_RESTRICTION, (error.cause as YoutubeChallengeException).failure)
        }
    }
}

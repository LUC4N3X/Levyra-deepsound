package com.luc4n3x.levyra.data

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PoTokenChallengeTest {
    private var nowMs = 0L
    private val order = PoTokenChallengeOrder { nowMs }
    private val tried = mutableListOf<PoTokenChallengeSource>()

    @Test
    fun pageChallengeIsReadFromTheEscapedScript() {
        val challenge = parseYoutubePageChallenge(page("//www.google.com/js/th/abc.js"))

        assertEquals("https://www.google.com/js/th/abc.js", challenge.interpreterUrl.toString())
        assertEquals("a'b\"c/dé", challenge.program)
        assertEquals("trayride", challenge.globalName)
        assertEquals("event-1", challenge.eventId)
    }

    @Test
    fun interpreterFromAnotherAddressIsRefused() {
        listOf(
            "//evil.example/js/th/abc.js",
            "http://www.google.com/js/th/abc.js",
            "https://www.google.com:8443/js/th/abc.js",
            "https://www.google.com/url/abc.js"
        ).forEach { url ->
            assertThrows(url, IllegalStateException::class.java) { parseYoutubePageChallenge(page(url)) }
        }
    }

    @Test
    fun pageWithoutAChallengeIsRefused() {
        assertThrows(IllegalStateException::class.java) {
            parseYoutubePageChallenge("""<script>window.ytAtN();ytcfg.set({"EVENT_ID":"event-1"})</script>""")
        }
    }

    @Test
    fun integrityAnswerWithoutATokenIsRefused() {
        assertThrows(IllegalStateException::class.java) {
            YoutubePoTokenRuntime.parseIntegrityTokenData("""[null,43200,null,"fallback"]""")
        }
    }

    @Test
    fun failedChallengeFallsBackToTheOtherSource() {
        val failures = listOf<suspend () -> String>(
            { error("refused") },
            { throw IOException("unreachable") },
            { withTimeout(1L) { awaitCancellation() } }
        )
        failures.forEach { fail ->
            tried.clear()
            assertEquals("token", build { if (it == PoTokenChallengeSource.PAGE) fail() else "token" })
            assertEquals(listOf(PoTokenChallengeSource.PAGE, PoTokenChallengeSource.SERVICE), tried)
        }
    }

    @Test
    fun cancelledBuildDoesNotTryTheOtherSource() {
        assertThrows(CancellationException::class.java) { build { throw CancellationException("closed") } }
        assertEquals(listOf(PoTokenChallengeSource.PAGE), tried)
    }

    @Test
    fun refusedMediaSwitchesTheFirstSourceAtMostOnceEveryTenMinutes() {
        assertTrue(order.switchAwayFrom(PoTokenChallengeSource.PAGE))
        assertFalse(order.switchAwayFrom(PoTokenChallengeSource.SERVICE))
        build { "token" }
        nowMs += 10L * 60L * 1000L
        assertTrue(order.switchAwayFrom(PoTokenChallengeSource.SERVICE))
        build { "token" }

        assertEquals(listOf(PoTokenChallengeSource.SERVICE, PoTokenChallengeSource.PAGE), tried)
    }

    @Test
    fun refusedFallbackIsNotTheNextFirstSource() {
        build { if (it == PoTokenChallengeSource.PAGE) error("no challenge") else "token" }
        tried.clear()

        assertTrue(order.switchAwayFrom(PoTokenChallengeSource.SERVICE))
        build { "token" }

        assertEquals(listOf(PoTokenChallengeSource.PAGE), tried)
    }

    private fun build(result: suspend (PoTokenChallengeSource) -> String): String = runBlocking {
        order.firstWorking { source ->
            tried += source
            result(source)
        }
    }

    private fun page(interpreterUrl: String): String {
        val url = interpreterUrl.replace("/", "\\/")
        return """
            <script>ytcfg.set({"EVENT_ID":"event-1"});</script>
            <script>window.ytAtP = new Promise(res => window.ytAtN = res);window.ytAtN();</script>
            <script>if (window.ytAtN) {window.ytAtN({'R': '\x7b\x22bgChallenge\x22:\x7b\x22interpreterUrl\x22:
            \x7b\x22privateDoNotAccessOrElseTrustedResourceUrlWrappedValue\x22:\x22$url\x22\x7d,
            \x22program\x22:\x22a\'b\\\x22c\/d\u00e9\x22,\x22globalName\x22:\x22trayride\x22\x7d\x7d'})}</script>
        """.trimIndent()
    }
}

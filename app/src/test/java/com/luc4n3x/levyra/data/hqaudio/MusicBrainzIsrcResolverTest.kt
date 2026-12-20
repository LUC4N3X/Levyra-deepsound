package com.luc4n3x.levyra.data.hqaudio

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicBrainzIsrcResolverTest {

    private class ScriptedExchange(private val responses: MutableList<Pair<Int, String>>) : ProviderHttpExchange {
        var calls = 0
            private set

        var lastUrl = ""
            private set

        override suspend fun execute(request: ProviderHttpRequest): ProviderHttpResponse {
            calls++
            lastUrl = request.url
            val (code, body) = if (responses.isEmpty()) 500 to "" else responses.removeAt(0)
            return ProviderHttpResponse(code, emptyMap(), body.toByteArray())
        }
    }

    private val tick = AtomicLong(0L)
    private fun fastClock(): Long = tick.addAndGet(1_000_000L)

    private fun searchBody(length: Long, score: Int = 100, id: String = "744787e9-927d-4c8f-a243-46a9db594cb9") =
        """{"recordings":[{"id":"$id","score":$score,"title":"Get Lucky","length":$length,"artist-credit":[{"name":"Daft Punk"}]}]}"""

    private fun isrcsBody(vararg codes: String) =
        """{"id":"744787e9-927d-4c8f-a243-46a9db594cb9","title":"Get Lucky","length":248000,"isrcs":[${codes.joinToString(",") { "\"$it\"" }}]}"""

    private fun query() = AlternativeTrackQuery(
        title = "Get Lucky",
        artist = "Daft Punk",
        album = "",
        durationMs = 248_000L,
        explicit = null
    )

    @Test
    fun resolvesExactMatch() = runBlocking {
        val exchange = ScriptedExchange(mutableListOf(200 to searchBody(248_000L), 200 to isrcsBody("USQX91300809")))
        val resolver = MusicBrainzIsrcResolver(exchange, ::fastClock)
        assertEquals("USQX91300809", resolver.isrcFor(query()))
    }

    @Test
    fun rejectsWhenDurationFarOff() = runBlocking {
        val exchange = ScriptedExchange(mutableListOf(200 to searchBody(300_000L)))
        val resolver = MusicBrainzIsrcResolver(exchange, ::fastClock)
        assertEquals("", resolver.isrcFor(query()))
        assertEquals(1, exchange.calls)
    }

    @Test
    fun retriesTransientThenResolves() = runBlocking {
        val exchange = ScriptedExchange(mutableListOf(503 to "", 200 to searchBody(248_000L), 200 to isrcsBody("USQX91300809")))
        val resolver = MusicBrainzIsrcResolver(exchange, ::fastClock)
        assertEquals("USQX91300809", resolver.isrcFor(query()))
    }

    @Test
    fun cachesResultWithoutRefetching() = runBlocking {
        val exchange = ScriptedExchange(mutableListOf(200 to searchBody(248_000L), 200 to isrcsBody("USQX91300809")))
        val resolver = MusicBrainzIsrcResolver(exchange, ::fastClock)
        assertEquals("USQX91300809", resolver.isrcFor(query()))
        val afterFirst = exchange.calls
        assertEquals("USQX91300809", resolver.isrcFor(query()))
        assertEquals(afterFirst, exchange.calls)
    }

    @Test
    fun rejectsHigherScoringRadioEditBeforeLookingUpExactRecording() = runBlocking {
        val exact = searchBody(248_000L, score = 90).substringAfter('[').substringBeforeLast(']')
        val edit = exact.replace("Get Lucky", "Get Lucky (Radio Edit)").replace("744787e9", "ca47c45e")
        val exchange = ScriptedExchange(mutableListOf(
            200 to """{"recordings":[$edit,$exact]}""",
            200 to isrcsBody("USQX91300809")
        ))
        val resolver = MusicBrainzIsrcResolver(exchange, ::fastClock)
        assertEquals("USQX91300809", resolver.isrcFor(query()))
        assertEquals(true, exchange.lastUrl.contains("/recording/744787e9-"))
    }

    @Test
    fun retriesOnNextLookupAfterTransientFailure() = runBlocking {
        val exchange = ScriptedExchange(mutableListOf(
            503 to "", 503 to "",
            200 to searchBody(248_000L), 200 to isrcsBody("USQX91300809")
        ))
        val resolver = MusicBrainzIsrcResolver(exchange, ::fastClock)
        assertEquals("", resolver.isrcFor(query()))
        assertEquals("USQX91300809", resolver.isrcFor(query()))
    }

    @Test
    fun queuedLookupsGiveUpWithinTheirOwnBudget() = runBlocking {
        val active = AtomicInteger(0)
        val maxActive = AtomicInteger(0)
        val ids = listOf(
            "11111111-1111-1111-1111-111111111111" to "USAAA1100001",
            "22222222-2222-2222-2222-222222222222" to "USAAA1100002",
            "33333333-3333-3333-3333-333333333333" to "USAAA1100003",
            "44444444-4444-4444-4444-444444444444" to "USAAA1100004"
        )
        val exchange = ProviderHttpExchange { request ->
            val current = active.incrementAndGet()
            maxActive.accumulateAndGet(current, Math::max)
            try {
                delay(1_150L)
                val body = if (request.url.contains("inc=isrcs")) {
                    val (id, isrc) = ids.first { request.url.contains(it.first) }
                    """{"id":"$id","title":"Track","length":248000,"isrcs":["$isrc"]}"""
                } else {
                    val index = ids.indices.first { request.url.contains("Track+${it + 1}") }
                    val id = ids[index].first
                    """{"recordings":[{"id":"$id","score":100,"title":"Track ${index + 1}","length":248000,"artist-credit":[{"name":"Daft Punk"}]}]}"""
                }
                ProviderHttpResponse(200, emptyMap(), body.toByteArray())
            } finally {
                active.decrementAndGet()
            }
        }
        val resolver = MusicBrainzIsrcResolver(exchange)
        val started = System.nanoTime()
        val resolved = withTimeout(20_000L) {
            ids.indices.map { index ->
                async(Dispatchers.Default) {
                    resolver.isrcFor(query().copy(title = "Track ${index + 1}"))
                }
            }.awaitAll()
        }
        val elapsedMs = (System.nanoTime() - started) / 1_000_000L
        assertEquals(1, maxActive.get())
        assertEquals("one lookup fits the budget: $resolved", 1, resolved.count { it.isNotEmpty() })
        assertTrue("elapsed ${elapsedMs}ms", elapsedMs < 5_500L)
    }

    @Test
    fun declinesWhenHighScoringResultsContinuePastThePage() = runBlocking {
        val exact = """{"id":"744787e9-927d-4c8f-a243-46a9db594cb9","score":100,"title":"Get Lucky","length":248000,"artist-credit":[{"name":"Daft Punk"}]}"""
        val others = (1..4).joinToString(",") {
            """{"id":"744787e9-927d-4c8f-a243-46a9db594cb$it","score":95,"title":"Other","length":248000,"artist-credit":[{"name":"Daft Punk"}]}"""
        }
        val exchange = ScriptedExchange(
            mutableListOf(200 to """{"count":40,"recordings":[$exact,$others]}""", 200 to isrcsBody("USQX91300809"))
        )
        val resolver = MusicBrainzIsrcResolver(exchange, ::fastClock)
        assertEquals("", resolver.isrcFor(query()))
        assertEquals(1, exchange.calls)
    }
}

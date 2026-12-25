package com.luc4n3x.levyra.desktop.core.extractor

import com.luc4n3x.levyra.js.QuickJsEngine
import java.io.IOException
import java.nio.file.Files
import java.nio.file.attribute.FileTime
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.services.youtube.YoutubeApiDecoder.BatchDecodeResult
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptDecoder

class LocalStreamDecoderTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cache = Files.createTempDirectory("levyra-decoder")
    private val decoders = mutableListOf<LocalStreamDecoder>()
    private val requests = CopyOnWriteArrayList<String>()
    private var currentHash = FIRST_PLAYER
    private var playerScript = player()
    private var remote: (List<String>, List<String>) -> BatchDecodeResult = { _, _ -> throw ParsingException("offline") }
    private var published: YoutubeJavaScriptDecoder? = null

    @Before
    fun requireNativeLibrary() {
        assumeTrue(QuickJsEngine.isAvailable || System.getenv("LEVYRA_NATIVE_SMOKE") == "1")
    }

    @After
    fun cleanUp() {
        runBlocking { decoders.forEach { it.release() } }
        scope.cancel()
        cache.toFile().deleteRecursively()
    }

    @Test
    fun decodesWhileTheRemoteDecoderIsDown() = runBlocking {
        val decoder = decoder()
        decoder.refresh()

        val player = decoder.getPlayerData("")
        val decoded = decoder.decodeBatch(player.playerId, listOf("abcdef"), listOf("KdrqFlzJXl9"))

        assertSame(decoder, published)
        assertEquals(20711, player.signatureTimestamp)
        assertEquals(mapOf("abcdef" to "fedcba"), decoded.signatures)
        assertEquals(mapOf("KdrqFlzJXl9" to "drqFlzJXl9K"), decoded.nParameters)
    }

    @Test
    fun restartReusesTheVerifiedPlayerFromDisk() = runBlocking {
        decoder().refresh()
        requests.clear()

        val restarted = decoder()
        restarted.refresh()

        assertEquals("fedcba", restarted.signature("abcdef"))
        assertEquals(listOf("https://www.youtube.com/iframe_api"), requests)
    }

    @Test
    fun damagedCacheIsReplacedByAFreshPlayer() = runBlocking {
        decoder().refresh()
        val cached = cache.resolve("$FIRST_PLAYER.js")
        val intact = cached.readText()
        cached.writeText(intact.take(intact.length / 2))

        val restarted = decoder()
        restarted.refresh()

        assertEquals("fedcba", restarted.signature("abcdef"))
        assertEquals(intact, cached.readText())
    }

    @Test
    fun oldPlayerKeepsDecodingWhileTheNewOneIsPrepared() = runBlocking {
        val decoder = decoder()
        decoder.refresh()
        val downloadStarted = CountDownLatch(1)
        val finishDownload = CountDownLatch(1)
        currentHash = SECOND_PLAYER
        onPlayerDownload = {
            downloadStarted.countDown()
            finishDownload.await(10, TimeUnit.SECONDS)
        }

        val refresh = scope.launch { decoder.refresh() }
        assertTrue(downloadStarted.await(10, TimeUnit.SECONDS))
        assertEquals(FIRST_PLAYER, decoder.getPlayerData("").playerId)
        assertEquals("fedcba", decoder.signature("abcdef"))
        finishDownload.countDown()
        refresh.join()

        assertEquals(SECOND_PLAYER, decoder.getPlayerData("").playerId)
        assertEquals("fedcba", decoder.signature("abcdef", SECOND_PLAYER))
        assertThrows(ParsingException::class.java) { decoder.signature("abcdef", FIRST_PLAYER) }
        Unit
    }

    @Test
    fun unsupportedNewPlayerLeavesTheWorkingOneInPlace() = runBlocking {
        val decoder = decoder()
        decoder.refresh()
        currentHash = SECOND_PLAYER
        playerScript = player(signature = "a.fail()")

        assertThrows(ParsingException::class.java) { runBlocking { decoder.refresh() } }

        assertEquals("fedcba", decoder.signature("abcdef"))
    }

    @Test
    fun plausibleButWrongResultsNeverReplaceTheRemoteDecoder() = runBlocking {
        remote = { signatures, parameters -> BatchDecodeResult(signatures.associateWith { it.drop(1) }, rotated(parameters)) }
        val decoder = decoder()
        decoder.refresh()

        assertNull(published)
        assertThrows(ParsingException::class.java) { decoder.signature("abcdef") }
        Unit
    }

    @Test
    fun wrongResultsAreDroppedWhenTheRemoteDecoderComesBack() = runBlocking {
        val decoder = decoder()
        decoder.refresh()
        assertSame(decoder, published)

        remote = { signatures, _ -> BatchDecodeResult(signatures.associateWith(String::reversed), mapOf("x" to "y")) }
        decoder.refresh()

        assertNull(published)
        assertThrows(ParsingException::class.java) { decoder.signature("abcdef") }
        Unit
    }

    @Test
    fun rejectedPlayerStaysOutAfterARestartWithTheRemoteDecoderDown() = runBlocking {
        remote = { signatures, parameters -> BatchDecodeResult(signatures.associateWith { it.drop(1) }, rotated(parameters)) }
        decoder().refresh()
        remote = { _, _ -> throw ParsingException("offline") }

        val restarted = decoder()
        restarted.refresh()
        assertNull(published)

        remote = { signatures, parameters -> BatchDecodeResult(signatures.associateWith(String::reversed), rotated(parameters)) }
        restarted.refresh()
        assertSame(restarted, published)
    }

    @Test
    fun rejectionSurvivesCachingAnotherPlayer() = runBlocking {
        remote = { signatures, parameters -> BatchDecodeResult(signatures.associateWith { it.drop(1) }, rotated(parameters)) }
        decoder().refresh()
        remote = { _, _ -> throw ParsingException("offline") }
        currentHash = SECOND_PLAYER
        decoder().refresh()
        published = null

        currentHash = FIRST_PLAYER
        decoder().refresh()

        assertNull(published)
    }

    @Test
    fun onlyTheLatestRejectionsAreKept() = runBlocking {
        repeat(40) { age ->
            val old = Files.createFile(cache.resolve("%08x.rejected".format(age)))
            Files.setLastModifiedTime(old, FileTime.fromMillis(1_000L * age))
        }
        remote = { signatures, parameters -> BatchDecodeResult(signatures.associateWith { it.drop(1) }, rotated(parameters)) }

        decoder().refresh()

        val latest = (9 until 40).map { "%08x.rejected".format(it) } + "$FIRST_PLAYER.rejected"
        assertEquals(latest.toSet(), cache.listDirectoryEntries("*.rejected").map { it.name }.toSet())
    }

    @Test
    fun unconfirmedPlayerIsCheckedAgainWhenItsReplacementIsUnusable() = runBlocking {
        val decoder = decoder()
        decoder.refresh()
        assertSame(decoder, published)
        currentHash = SECOND_PLAYER
        playerScript = player(signature = "a.fail()")
        remote = { signatures, _ -> BatchDecodeResult(signatures.associateWith(String::reversed), mapOf("x" to "y")) }

        assertThrows(ParsingException::class.java) { runBlocking { decoder.refresh() } }

        assertNull(published)
    }

    @Test
    fun wrongPlayerIsDroppedEvenWhenTheRejectionCannotBeSaved() = runBlocking {
        val decoder = decoder()
        decoder.refresh()
        cache.toFile().deleteRecursively()
        remote = { signatures, _ ->
            remote = { _, _ -> throw ParsingException("offline") }
            BatchDecodeResult(signatures.associateWith(String::reversed), mapOf("x" to "y"))
        }

        decoder.refresh()

        assertNull(published)
    }

    @Test
    fun scriptRedirectedAwayFromYoutubeIsNeverUsed() = runBlocking {
        servedFrom = "https://example.com/base.js"

        assertThrows(IOException::class.java) { runBlocking { decoder().refresh() } }

        assertNull(published)
    }

    @Test
    fun confirmedPlayerIsNotCheckedAgain() = runBlocking {
        var checks = 0
        remote = { signatures, parameters ->
            checks++
            BatchDecodeResult(signatures.associateWith(String::reversed), rotated(parameters))
        }
        val decoder = decoder()
        repeat(3) { decoder.refresh() }

        assertSame(decoder, published)
        assertEquals(1, checks)
    }

    @Test
    fun hungScriptIsReplacedWithoutWaitingForTheNextRefresh() = runBlocking {
        val decoder = decoder()
        scope.launch { decoder.keepReady() }
        awaitReady(decoder)

        assertThrows(Exception::class.java) { decoder.signature("hang") }
        awaitReady(decoder)

        assertEquals("fedcba", decoder.signature("abcdef"))
    }

    @Test
    fun unusablePlayerScriptIsNotDownloadedAgainBeforeTheNextRefresh() = runTest {
        playerScript = "not a player"
        backgroundScope.launch { decoder().keepReady() }

        advanceTimeBy(59.minutes)

        assertEquals(1, requests.count { it.endsWith("/base.js") })
    }

    @Test
    fun stoppingTheOwnerReleasesTheActiveEngine() = runBlocking {
        val enginesBefore = engineThreads()
        val decoder = decoder()
        val owner = scope.launch { decoder.keepReady() }
        awaitReady(decoder)

        owner.cancelAndJoin()

        assertNull(published)
        assertThrows(ParsingException::class.java) { decoder.getPlayerData("") }
        awaitReleased(enginesBefore)
    }

    @Test
    fun stoppingDuringTheRemoteCheckReleasesTheNewEngine() = runBlocking {
        val enginesBefore = engineThreads()
        val checkStarted = CountDownLatch(1)
        val finishCheck = CountDownLatch(1)
        remote = { _, _ ->
            checkStarted.countDown()
            finishCheck.await(10, TimeUnit.SECONDS)
            throw ParsingException("offline")
        }
        val refresh = scope.launch { decoder().refresh() }
        assertTrue(checkStarted.await(10, TimeUnit.SECONDS))

        refresh.cancelAndJoin()
        finishCheck.countDown()

        assertNull(published)
        awaitReleased(enginesBefore)
    }

    private fun engineThreads() = Thread.getAllStackTraces().keys.filter { it.name == "levyra-cipher-js" }.toSet()

    private suspend fun awaitReleased(enginesBefore: Set<Thread>) = withTimeout(5_000) {
        while ((engineThreads() - enginesBefore).isNotEmpty()) delay(20)
    }

    private suspend fun awaitReady(decoder: LocalStreamDecoder) = withTimeout(10_000) {
        while (runCatching { decoder.getPlayerData("") }.isFailure) delay(20)
    }

    private fun LocalStreamDecoder.signature(value: String, playerId: String = FIRST_PLAYER): String? =
        decodeBatch(playerId, listOf(value), null).signatures[value]

    private fun rotated(values: List<String>) = values.associateWith { it.drop(1) + it.first() }

    private fun decoder() = LocalStreamDecoder(
        scope, cache, client, { _, signatures, parameters -> remote(signatures, parameters) }, { published = it }
    ).also { decoders += it }

    private var onPlayerDownload: () -> Unit = {}
    private var servedFrom: String? = null

    private val client = OkHttpClient.Builder().addInterceptor { chain ->
        val url = chain.request().url.toString()
        requests += url
        val body = if (url.endsWith("/iframe_api")) {
            """var u='https:\/\/www.youtube.com\/s\/player\/$currentHash\/www-widgetapi.js';"""
        } else {
            onPlayerDownload()
            playerScript
        }
        Response.Builder().request(servedFrom?.let { chain.request().newBuilder().url(it).build() } ?: chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
            .body(body.toResponseBody("text/javascript".toMediaType())).build()
    }.build()

    private fun player(signature: String = "a.split('').reverse().join('')") = """
        var _yt_player={};(function(g){
          var cfg={signatureTimestamp:20711};
          var Sig=function(k,a){while(a==='hang'){}return $signature};
          var Thr=[0,1,2,function(a){return a.slice(1)+a[0]}];
          var run=function(cipher,query,signatureKey){
            var decoded=decodeURIComponent(cipher.s);
            var alias=decoded;
            var signed=Sig(7,alias);
            query.set(signatureKey,encodeURIComponent(signed));
            var throttle=query.get("n");
            var rewritten=Thr[3](throttle);
            query.set("n",rewritten);
          };
          /*${"x ".repeat(50_000)}*/
        })(_yt_player);
    """.trimIndent()

    private companion object {
        const val FIRST_PLAYER = "abcdef12"
        const val SECOND_PLAYER = "12abcdef"
    }
}

package com.luc4n3x.levyra.desktop.core.extractor

import com.luc4n3x.levyra.data.YoutubeAnalyzedConfigFailureException
import com.luc4n3x.levyra.data.YoutubeCipherEngine
import com.luc4n3x.levyra.data.YoutubeCipherProbe
import com.luc4n3x.levyra.data.YoutubePlayerConfigVerifier
import com.luc4n3x.levyra.data.YoutubePlayerJsAnalyzer
import com.luc4n3x.levyra.data.YoutubePlayerJsSupport
import com.luc4n3x.levyra.js.QuickJsEngine
import com.luc4n3x.levyra.js.QuickJsException
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlin.io.path.getLastModifiedTime
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.services.youtube.YoutubeApiDecoder
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptDecoder

class LocalStreamDecoder(
    private val scope: CoroutineScope,
    private val cacheDirectory: Path,
    private val client: OkHttpClient = ExtractorHttp.client,
    private val decodeRemotely: (String, List<String>, List<String>) -> YoutubeApiDecoder.BatchDecodeResult =
        YoutubeApiDecoder::decodeBatchRemote,
    private val publish: (YoutubeJavaScriptDecoder?) -> Unit = YoutubeApiDecoder::setLocalDecoder
) : YoutubeJavaScriptDecoder {

    private class ActivePlayer(
        val hash: String,
        val signatureTimestamp: Int,
        val engine: QuickJsEngine,
        val probes: YoutubeApiDecoder.BatchDecodeResult
    ) {
        var confirmedByRemote = false
    }

    private val mutex = Mutex()
    private val repairRequests = Channel<Unit>(Channel.CONFLATED)

    @Volatile
    private var active: ActivePlayer? = null

    override fun getPlayerData(videoId: String): YoutubeJavaScriptDecoder.PlayerData {
        val player = active ?: throw ParsingException("Local YouTube decoder is not ready")
        return YoutubeJavaScriptDecoder.PlayerData(player.hash, player.signatureTimestamp)
    }

    override fun decodeBatch(
        playerId: String,
        signatures: List<String>?,
        throttlingParameters: List<String>?
    ): YoutubeApiDecoder.BatchDecodeResult = try {
        runBlocking {
            mutex.withLock {
                val player = active?.takeIf { it.hash == playerId }
                    ?: throw ParsingException("Local YouTube decoder is not ready for player $playerId")
                decodeWith(player, signatures.orEmpty(), throttlingParameters.orEmpty())
            }
        }
    } catch (error: InterruptedException) {
        Thread.currentThread().interrupt()
        throw CancellationException("Local YouTube decoder interrupted").apply { initCause(error) }
    }

    private suspend fun decodeWith(
        player: ActivePlayer,
        signatures: List<String>,
        throttlingParameters: List<String>
    ): YoutubeApiDecoder.BatchDecodeResult = try {
        player.engine.decodeAll(signatures, throttlingParameters)
    } catch (error: QuickJsException) {
        if (error.corruptsRuntime) {
            player.engine.close()
            active = null
            repairRequests.trySend(Unit)
        }
        throw error
    }

    suspend fun keepReady() {
        try {
            refreshForever()
        } finally {
            release()
        }
    }

    internal suspend fun release() = withContext(NonCancellable) { replaceActive(null) }

    private suspend fun refreshForever() {
        while (true) {
            val pause = try {
                refresh()
                REFRESH_INTERVAL_MS
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: IOException) {
                LOG.log(System.Logger.Level.INFO, "Local decoder refresh failed: ${error.message}")
                RETRY_INTERVAL_MS
            } catch (error: Exception) {
                LOG.log(System.Logger.Level.WARNING, "Current YouTube player is not supported locally", error)
                REFRESH_INTERVAL_MS
            }
            withTimeoutOrNull(pause) { repairRequests.receive() }
        }
    }

    internal suspend fun refresh() {
        val current = active
        if (current != null && !agreesWithRemote(current)) replaceActive(null)
        val hash = fetchPlayerHash()
        if (current?.hash == hash) return
        val next = openCached(hash) ?: openAnalyzed(hash)
        try {
            if (agreesWithRemote(next)) replaceActive(next)
        } finally {
            if (active !== next) next.engine.close()
        }
    }

    private suspend fun replaceActive(next: ActivePlayer?) {
        mutex.withLock {
            active?.engine?.close()
            active = next
        }
        publish(if (next == null) null else this)
    }

    private suspend fun agreesWithRemote(player: ActivePlayer): Boolean {
        if (player.confirmedByRemote) return true
        val answer = scope.async(Dispatchers.IO) {
            try {
                decodeRemotely(
                    player.hash,
                    YoutubePlayerConfigVerifier.SIGNATURE_PROBES,
                    YoutubePlayerConfigVerifier.THROTTLING_PROBES
                )
            } catch (error: ParsingException) {
                LOG.log(System.Logger.Level.INFO, "Remote decoder did not answer the check: ${error.message}")
                null
            }
        }
        val rejection = cacheDirectory.resolve("${player.hash}.rejected")
        val remote = withTimeoutOrNull(REMOTE_CHECK_TIMEOUT_MS) { answer.await() } ?: return !Files.exists(rejection)
        player.confirmedByRemote = remote.signatures == player.probes.signatures &&
            remote.nParameters == player.probes.nParameters
        if (!player.confirmedByRemote) {
            LOG.log(System.Logger.Level.WARNING, "Local and remote decoders disagree on player ${player.hash}, using the remote one")
        }
        try {
            if (player.confirmedByRemote) Files.deleteIfExists(rejection) else Files.write(rejection, ByteArray(0))
            cacheDirectory.listDirectoryEntries("*.rejected").sortedByDescending { it.getLastModifiedTime() }
                .drop(MAX_REJECTIONS).forEach(Files::deleteIfExists)
        } catch (error: IOException) {
            LOG.log(System.Logger.Level.WARNING, "Remote verdict on player ${player.hash} could not be saved", error)
        }
        return player.confirmedByRemote
    }

    private suspend fun openCached(hash: String): ActivePlayer? {
        val script = try {
            cachedScript(hash).takeIf(Files::isRegularFile)?.readText() ?: return null
        } catch (error: IOException) {
            LOG.log(System.Logger.Level.WARNING, "Cached YouTube player is unreadable", error)
            return null
        }
        return try {
            openVerified(hash, script)
        } catch (error: QuickJsException) {
            LOG.log(System.Logger.Level.WARNING, "Cached YouTube player rejected", error)
            null
        } catch (error: YoutubeAnalyzedConfigFailureException) {
            LOG.log(System.Logger.Level.WARNING, "Cached YouTube player rejected", error)
            null
        }
    }

    private suspend fun openAnalyzed(hash: String): ActivePlayer {
        val javascript = fetchPlayerScript(hash)
        val unsupported = YoutubeAnalyzedConfigFailureException("No usable transform in YouTube player $hash")
        for (config in YoutubePlayerJsAnalyzer.analyzeCandidates(hash, javascript)) {
            val script = YoutubePlayerJsSupport.injectExports(javascript, config)
            try {
                return openVerified(hash, script).also { cache(hash, script) }
            } catch (error: QuickJsException) {
                unsupported.addSuppressed(error)
            } catch (error: YoutubeAnalyzedConfigFailureException) {
                unsupported.addSuppressed(error)
            }
        }
        throw unsupported
    }

    private suspend fun openVerified(hash: String, script: String): ActivePlayer {
        val signatureTimestamp = YoutubePlayerJsAnalyzer.extractSignatureTimestamp(script)
            ?: throw YoutubeAnalyzedConfigFailureException("Signature timestamp missing in YouTube player $hash")
        val engine = YoutubeCipherEngine.open(script, requireValidSignature = true)
        try {
            val probes = engine.decodeAll(
                YoutubePlayerConfigVerifier.SIGNATURE_PROBES,
                YoutubePlayerConfigVerifier.THROTTLING_PROBES
            )
            val verification = YoutubePlayerConfigVerifier.verify(
                probes.signatures.map { YoutubeCipherProbe(it.key, it.value) },
                probes.nParameters.map { YoutubeCipherProbe(it.key, it.value) }
            )
            if (!verification.accepted) throw YoutubeAnalyzedConfigFailureException(verification.reason)
            return ActivePlayer(hash, signatureTimestamp, engine, probes)
        } catch (error: Throwable) {
            engine.close()
            throw error
        }
    }

    private suspend fun QuickJsEngine.decodeAll(signatures: List<String>, throttlingParameters: List<String>) =
        YoutubeApiDecoder.BatchDecodeResult(
            signatures.associateWith { YoutubeCipherEngine.decode(this, "sig", it) },
            throttlingParameters.associateWith { YoutubeCipherEngine.decode(this, "n", it) }
        )

    private fun fetchPlayerHash(): String =
        YoutubePlayerJsSupport.extractPlayerHash(fetchText("https://www.youtube.com/iframe_api", MAX_IFRAME_BYTES))
            ?: throw ParsingException("Unable to extract the YouTube player hash")

    private fun fetchPlayerScript(hash: String): String =
        fetchText("https://www.youtube.com/s/player/$hash/player_ias.vflset/en_US/base.js", MAX_PLAYER_BYTES)
            .also { if (!YoutubePlayerJsSupport.isValidPlayerJs(it)) throw ParsingException("Invalid YouTube player script for $hash") }

    private fun fetchText(url: String, maxBytes: Long): String {
        val request = Request.Builder().url(url).header("User-Agent", ExtractorHttp.DESKTOP_USER_AGENT).build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code} for $url")
            val source = response.request.url
            if (!source.isHttps || source.host != "www.youtube.com") throw IOException("$url was redirected to ${source.host}")
            val body = response.body.source()
            if (body.request(maxBytes + 1)) throw IOException("Response exceeded $maxBytes bytes for $url")
            body.readUtf8()
        }
    }

    private fun cachedScript(hash: String): Path = cacheDirectory.resolve("$hash.js")

    private fun cache(hash: String, script: String) {
        try {
            Files.createDirectories(cacheDirectory)
            val target = cachedScript(hash)
            val temporary = cacheDirectory.resolve("$hash.js.tmp")
            temporary.writeText(script)
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            cacheDirectory.listDirectoryEntries("*.js").filter { it.name != target.name }.forEach(Files::deleteIfExists)
        } catch (error: IOException) {
            LOG.log(System.Logger.Level.WARNING, "YouTube player cache write failed", error)
        }
    }

    companion object {
        private val LOG = System.getLogger("Levyra.YouTube")
        private const val REFRESH_INTERVAL_MS = 60 * 60_000L
        private const val RETRY_INTERVAL_MS = 5 * 60_000L
        private const val REMOTE_CHECK_TIMEOUT_MS = 3_000L
        private const val MAX_REJECTIONS = 32
        private const val MAX_IFRAME_BYTES = 1_000_000L
        private const val MAX_PLAYER_BYTES = 6_000_000L

        suspend fun run(scope: CoroutineScope, cacheDirectory: Path, bundledLibrary: Path?) {
            if (bundledLibrary != null && Files.isRegularFile(bundledLibrary)) {
                System.setProperty(QuickJsEngine.LIBRARY_PATH_PROPERTY, bundledLibrary.toAbsolutePath().toString())
            }
            if (QuickJsEngine.isAvailable) {
                LocalStreamDecoder(scope, cacheDirectory).keepReady()
            } else {
                LOG.log(System.Logger.Level.WARNING, "Local decoder library unavailable, using the remote one", QuickJsEngine.loadFailure)
            }
        }
    }
}

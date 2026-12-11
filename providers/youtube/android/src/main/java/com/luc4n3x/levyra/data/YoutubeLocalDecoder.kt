package com.luc4n3x.levyra.data

import android.content.Context
import android.os.Looper
import android.os.SystemClock
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory
import com.luc4n3x.levyra.js.QuickJsEngine
import com.luc4n3x.levyra.js.QuickJsException
import com.luc4n3x.levyra.extraction.youtube.YoutubePlayerAnalysis
import com.luc4n3x.levyra.extraction.youtube.YoutubePlayerAnalyzer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.exceptions.ParsingException
import org.schabi.newpipe.extractor.services.youtube.YoutubeApiDecoder
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptDecoder
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.LinkedHashMap
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

class YoutubeLocalDecoder private constructor(
    context: Context,
    httpClient: OkHttpClient
) : YoutubeJavaScriptDecoder {
    private val engine = YoutubeLocalDecoderEngine(context.applicationContext, httpClient)

    override fun getPlayerData(videoId: String): YoutubeJavaScriptDecoder.PlayerData {
        clearCallerProvenance()
        return blocking("player metadata") { engine.playerData() }
    }

    override fun decodeBatch(
        playerId: String,
        signatures: MutableList<String>?,
        throttlingParameters: MutableList<String>?
    ): YoutubeApiDecoder.BatchDecodeResult {
        val decoded = blocking("batch decode") {
            engine.decodeBatch(
                playerId = playerId,
                signatures = signatures.orEmpty(),
                throttlingParameters = throttlingParameters.orEmpty()
            )
        }
        publishCallerProvenance(decoded.provenance)
        return decoded.result
    }

    private fun publishCallerProvenance(provenance: YoutubeDecoderProvenance?) {
        if (provenance == null || callerProvenanceConflicted.get() == true) return
        val current = callerProvenance.get()
        val merged = YoutubeDecoderProvenancePolicy.merge(current, provenance)
        if (current != null && merged == null) {
            callerProvenance.remove()
            callerProvenanceConflicted.set(true)
        } else if (merged != null) {
            callerProvenance.set(merged)
        }
    }

    private fun <T> blocking(label: String, block: suspend () -> T): T {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            throw ParsingException("Local YouTube decoder invoked on the main thread: $label")
        }
        return try {
            runBlocking(Dispatchers.IO) {
                withTimeout(BLOCKING_TIMEOUT_MS) { block() }
            }
        } catch (error: ParsingException) {
            throw error
        } catch (error: TimeoutCancellationException) {
            throw ParsingException("Local YouTube decoder timed out during $label", error)
        } catch (error: CancellationException) {
            throw error
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            throw CancellationException("Local YouTube decoder interrupted during $label").apply { initCause(error) }
        } catch (error: Throwable) {
            throw ParsingException("Local YouTube decoder failed during $label", error)
        }
    }

    private suspend fun prewarmInternal() {
        engine.prewarm()
    }

    private suspend fun rejectionInternal(source: String, expectedConfigIdentity: String?) {
        engine.onStreamRejected(source, expectedConfigIdentity)
    }

    private suspend fun trimInternal() {
        engine.trimMemory()
    }

    companion object {
        private const val BLOCKING_TIMEOUT_MS = 7_000L
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        private val callerProvenance = ThreadLocal<YoutubeDecoderProvenance?>()
        private val callerProvenanceConflicted = ThreadLocal<Boolean>()

        @Volatile
        private var instance: YoutubeLocalDecoder? = null

        fun install(context: Context): YoutubeLocalDecoder {
            return instance ?: synchronized(this) {
                instance ?: YoutubeLocalDecoder(
                    context = context.applicationContext,
                    httpClient = LevyraHttpClientFactory.youtubePlayer()
                ).also { decoder ->
                    instance = decoder
                    YoutubeApiDecoder.setLocalDecoder(decoder)
                }
            }
        }

        suspend fun prewarm() {
            instance?.prewarmInternal()
        }

        fun notifyStreamRejected(source: String, expectedConfigIdentity: String? = null) {
            val decoder = instance ?: return
            scope.launch {
                try {
                    decoder.rejectionInternal(source, expectedConfigIdentity)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    Timber.w(error, "Local decoder rejection refresh failed")
                }
            }
        }

        internal fun clearCallerProvenance() {
            callerProvenance.remove()
            callerProvenanceConflicted.remove()
        }

        internal fun provenanceSnapshot(): YoutubeDecoderProvenance? =
            if (callerProvenanceConflicted.get() == true) null else callerProvenance.get()

        fun trimMemory() {
            val decoder = instance ?: return
            scope.launch {
                runCatching { decoder.trimInternal() }
                    .onFailure { Timber.w(it, "Local decoder trim failed") }
            }
        }
    }
}

private const val MAX_TRACKED_CONFIG_IDENTITIES = 64

internal data class YoutubeDecoderProvenance(
    val playerHash: String,
    val configIdentity: String,
    val configEpoch: Long,
    val configOrigin: YoutubePlayerConfigOrigin,
    val decodedAtMs: Long
)

internal object YoutubeDecoderProvenancePolicy {
    fun merge(
        first: YoutubeDecoderProvenance?,
        second: YoutubeDecoderProvenance?
    ): YoutubeDecoderProvenance? {
        if (first == null) return second
        if (second == null) return first
        val sameProducer = first.playerHash == second.playerHash &&
            first.configIdentity == second.configIdentity &&
            first.configEpoch == second.configEpoch &&
            first.configOrigin == second.configOrigin
        if (!sameProducer) return null
        return if (second.decodedAtMs >= first.decodedAtMs) second else first
    }

    fun coherent(values: Collection<YoutubeDecoderProvenance>): YoutubeDecoderProvenance? {
        var merged: YoutubeDecoderProvenance? = null
        values.forEach { value ->
            val next = merge(merged, value)
            if (merged != null && next == null) return null
            merged = next
        }
        return merged
    }
}

private data class YoutubeDecoderCallResult(
    val result: YoutubeApiDecoder.BatchDecodeResult,
    val provenance: YoutubeDecoderProvenance?
)

private data class YoutubeCachedDecode(
    val value: String,
    val provenance: YoutubeDecoderProvenance
)

private class YoutubeLocalDecoderEngine(
    private val context: Context,
    httpClient: OkHttpClient
) {
    private val configStore = YoutubePlayerConfigStore(context, httpClient)
    private val playerSource = YoutubePlayerJsSource(context, httpClient, configStore)
    private val runtimeMutex = Mutex()
    private val decodeCache = BoundedDecodeCache(768)
    @Volatile
    private var decodeCacheEpoch = -1L
    private var runtime: YoutubeCipherRuntime? = null
    private var runtimeHash = ""
    private var runtimeConfigKey = ""
    private var runtimeConfigEpoch = -1L
    private var runtimeConfigOrigin = YoutubePlayerConfigOrigin.VALIDATED
    private val lastSuccessfulDecodeAtMs = AtomicLong(0L)
    private val rendererRecovery = YoutubeRendererRecoveryPolicy()
    private val verifiedConfigIdentities = ConcurrentHashMap.newKeySet<String>()
    private val rejectedConfigIdentities = ConcurrentHashMap.newKeySet<String>()
    private val upgradeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val quickJsUpgradeInFlight = AtomicBoolean(false)

    @Volatile
    private var lastSuccessfulDecodePlayerHash = ""

    @Volatile
    private var lastSuccessfulDecodeOrigin = YoutubePlayerConfigOrigin.VALIDATED

    @Volatile
    private var lastSuccessfulDecodeConfigIdentity = ""

    @Volatile
    private var lastSuccessfulDecodeConfigEpoch = -1L

    fun provenanceSnapshot(): YoutubeDecoderProvenance? {
        val decodedAtMs = lastSuccessfulDecodeAtMs.get()
        val playerHash = lastSuccessfulDecodePlayerHash
        val configIdentity = lastSuccessfulDecodeConfigIdentity
        if (decodedAtMs <= 0L || playerHash.isBlank() || configIdentity.isBlank()) return null
        return YoutubeDecoderProvenance(
            playerHash = playerHash,
            configIdentity = configIdentity,
            configEpoch = lastSuccessfulDecodeConfigEpoch,
            configOrigin = lastSuccessfulDecodeOrigin,
            decodedAtMs = decodedAtMs
        )
    }

    suspend fun playerData(): YoutubeJavaScriptDecoder.PlayerData {
        var player = playerSource.get(forceRefresh = false)
        var config = configStore.configFor(player.configKey, refreshUnknown = true)
        if (config == null) {
            player = playerSource.get(forceRefresh = false)
            config = configStore.configFor(player.configKey, refreshUnknown = false)
        }
        val resolvedConfig = config ?: player.analyzedConfig
        val sts = player.signatureTimestamp ?: resolvedConfig?.signatureTimestamp
            ?: throw ParsingException("Signature timestamp unavailable for player ${player.hash}")
        return YoutubeJavaScriptDecoder.PlayerData(player.hash, sts)
    }

    suspend fun decodeBatch(
        playerId: String,
        signatures: List<String>,
        throttlingParameters: List<String>
    ): YoutubeDecoderCallResult {
        if (!YoutubePlayerConfigParser.isValidHash(playerId)) {
            throw ParsingException("Invalid YouTube player ID: $playerId")
        }
        val signatureInputs = signatures.filter { it.isNotBlank() }.distinct()
        val nInputs = throttlingParameters.filter { it.isNotBlank() }.distinct()
        if (signatureInputs.isEmpty() && nInputs.isEmpty()) {
            return YoutubeDecoderCallResult(
                YoutubeApiDecoder.BatchDecodeResult(emptyMap(), emptyMap()),
                null
            )
        }

        val signatureResults = LinkedHashMap<String, String>()
        val nResults = LinkedHashMap<String, String>()
        val missingSignatures = ArrayList<String>()
        val missingNs = ArrayList<String>()
        val provenanceCandidates = ArrayList<YoutubeDecoderProvenance>()

        val lookupEpoch = configStore.epoch
        if (decodeCacheEpoch != lookupEpoch) {
            decodeCache.clear()
            decodeCacheEpoch = lookupEpoch
        }
        signatureInputs.forEach { value ->
            val cached = decodeCache.get(cacheKey(lookupEpoch, playerId, "sig", value))
            if (cached == null) {
                missingSignatures += value
            } else {
                signatureResults[value] = cached.value
                provenanceCandidates += cached.provenance
            }
        }
        nInputs.forEach { value ->
            val cached = decodeCache.get(cacheKey(lookupEpoch, playerId, "n", value))
            if (cached == null) {
                missingNs += value
            } else {
                nResults[value] = cached.value
                provenanceCandidates += cached.provenance
            }
        }

        if (missingSignatures.isNotEmpty() || missingNs.isNotEmpty()) {
            val decoded = try {
                decodeAttempt(playerId, missingSignatures, missingNs, forceRefresh = false)
            } catch (firstError: Throwable) {
                if (firstError is CancellationException) throw firstError
                if (firstError is YoutubeRendererBackoffException) throw firstError
                Timber.w(firstError, "Local decoder first attempt failed for player %s", playerId)
                configStore.refresh(force = true, reason = "decode-failure")
                try {
                    decodeAttempt(playerId, missingSignatures, missingNs, forceRefresh = true)
                } catch (secondError: Throwable) {
                    if (secondError is CancellationException) throw secondError
                    if (secondError is YoutubeRendererBackoffException) throw secondError
                    secondError.addSuppressed(firstError)
                    throw ParsingException("Local decode failed for player $playerId", secondError)
                }
            }
            provenanceCandidates += decoded.provenance
            decoded.signatures.forEach { (input, output) ->
                signatureResults[input] = output
                if (decoded.configEpoch == configStore.epoch) {
                    decodeCache.put(
                        cacheKey(decoded.configEpoch, playerId, "sig", input),
                        YoutubeCachedDecode(output, decoded.provenance)
                    )
                    decodeCacheEpoch = decoded.configEpoch
                }
            }
            decoded.nValues.forEach { (input, output) ->
                nResults[input] = output
                if (decoded.configEpoch == configStore.epoch) {
                    decodeCache.put(
                        cacheKey(decoded.configEpoch, playerId, "n", input),
                        YoutubeCachedDecode(output, decoded.provenance)
                    )
                    decodeCacheEpoch = decoded.configEpoch
                }
            }
        }

        return YoutubeDecoderCallResult(
            result = YoutubeApiDecoder.BatchDecodeResult(signatureResults, nResults),
            provenance = YoutubeDecoderProvenancePolicy.coherent(provenanceCandidates)
        )
    }

    suspend fun prewarm() {
        try {
            configStore.refresh(force = false, reason = "prewarm")
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "Local decoder config prewarm failed")
        }
        var player = playerSource.get(forceRefresh = false)
        var config = configStore.configFor(player.configKey, refreshUnknown = true)
        if (config == null) {
            player = playerSource.get(forceRefresh = false)
            config = configStore.configFor(player.configKey, refreshUnknown = false)
        }
        val candidateConfigs = config?.let(::listOf) ?: player.analyzedConfigs
        if (candidateConfigs.isEmpty()) return
        runtimeMutex.withLock {
            ensureRuntime(player, candidateConfigs, forceReplace = false)
        }
    }

    suspend fun onStreamRejected(source: String, expectedConfigIdentity: String?) {
        val expectedIdentity = expectedConfigIdentity?.takeIf { it.isNotBlank() } ?: return
        val activeSnapshot = provenanceSnapshot()?.takeIf { it.configIdentity == expectedIdentity }
        val cachedSnapshot = decodeCache.findProvenanceByConfigIdentity(expectedIdentity)
        val rejected = activeSnapshot ?: cachedSnapshot ?: return
        val now = System.currentTimeMillis()
        if (!YoutubeLocalDecoderFeedbackPolicy.shouldRefresh(source, now, rejected.decodedAtMs)) return
        decodeCache.removeByConfigIdentity(expectedIdentity)
        val refreshResult = configStore.refreshAfterStreamRejection(rejected.playerHash)
        if (refreshResult == YoutubeStreamRefreshResult.CHANGED) {
            decodeCache.clear()
            decodeCacheEpoch = configStore.epoch
        }
        val activeStillMatches = activeSnapshot != null &&
            lastSuccessfulDecodeConfigIdentity == expectedIdentity &&
            lastSuccessfulDecodeAtMs.get() == activeSnapshot.decodedAtMs
        val action = YoutubeStreamRejectionActionPolicy.decide(
            refreshResult,
            generationMatches = activeStillMatches
        )
        if (action.invalidateRuntime) {
            runtimeMutex.withLock {
                if (
                    lastSuccessfulDecodeConfigIdentity == expectedIdentity &&
                    lastSuccessfulDecodeAtMs.get() == activeSnapshot?.decodedAtMs
                ) {
                    invalidateRuntimeLocked()
                }
            }
        }
        if (action.invalidatePlayerSource && activeStillMatches) {
            playerSource.invalidate()
        }
    }

    suspend fun trimMemory() {
        runtimeMutex.withLock { invalidateRuntimeLocked() }
        playerSource.trimMemory()
        decodeCache.clear()
    }

    private suspend fun decodeAttempt(
        playerId: String,
        signatures: List<String>,
        nValues: List<String>,
        forceRefresh: Boolean
    ): YoutubeDecodedBatch {
        var player = playerSource.get(forceRefresh)
        if (player.hash != playerId) {
            player = playerSource.get(forceRefresh = true)
        }
        if (player.hash != playerId) {
            throw ParsingException("Player changed from $playerId to ${player.hash}")
        }
        var config = configStore.configFor(player.configKey, refreshUnknown = true)
        if (config == null) {
            player = playerSource.get(forceRefresh = false)
            config = configStore.configFor(player.configKey, refreshUnknown = false)
        }
        val candidateConfigs = config?.let(::listOf) ?: player.analyzedConfigs
        if (candidateConfigs.isEmpty()) throw ParsingException(
            "No validated or analyzed local config for player $playerId using key ${player.configKey}"
        )

        var selectedConfig: YoutubePlayerCipherConfig? = null
        return try {
            runtimeMutex.withLock {
                val recoveryIdentity = "${player.hash}:${configStore.epoch}"
                try {
                    val selected = ensureRuntime(player, candidateConfigs, forceReplace = forceRefresh)
                    val active = selected.runtime
                    selectedConfig = selected.config
                    val signatureResults = LinkedHashMap<String, String>()
                    val nResults = LinkedHashMap<String, String>()
                    signatures.forEach { input ->
                        val output = active.decodeSignature(input)
                        if (!YoutubePlayerJsSupport.isValidSignatureTransform(input, output)) {
                            throw YoutubeAnalyzedConfigFailureException("Invalid local signature result")
                        }
                        signatureResults[input] = output
                    }
                    nValues.forEach { input ->
                        val output = active.transformN(input)
                        if (!YoutubePlayerJsSupport.isValidNTransform(input, output)) {
                            throw YoutubeAnalyzedConfigFailureException("Invalid local n-transform result")
                        }
                        nResults[input] = output
                    }
                    val decodedAtMs = System.currentTimeMillis()
                    val provenance = YoutubeDecoderProvenance(
                        playerHash = player.hash,
                        configIdentity = selected.config.identity,
                        configEpoch = runtimeConfigEpoch,
                        configOrigin = selected.config.origin,
                        decodedAtMs = decodedAtMs
                    )
                    lastSuccessfulDecodePlayerHash = provenance.playerHash
                    lastSuccessfulDecodeOrigin = provenance.configOrigin
                    lastSuccessfulDecodeConfigIdentity = provenance.configIdentity
                    lastSuccessfulDecodeConfigEpoch = provenance.configEpoch
                    lastSuccessfulDecodeAtMs.set(decodedAtMs)
                    rendererRecovery.onSuccess()
                    YoutubeDecodedBatch(
                        signatureResults,
                        nResults,
                        runtimeConfigEpoch,
                        provenance
                    )
                } catch (error: Throwable) {
                    if (YoutubeRendererFailureClassifier.countsAsRendererFailure(error)) {
                        rendererRecovery.onFailure(recoveryIdentity, SystemClock.elapsedRealtime())
                    }
                    throw error
                }
            }
        } catch (error: Throwable) {
            val rejected = selectedConfig
            if (
                rejected != null &&
                YoutubeRendererFailureClassifier.provesAnalyzedConfigWrong(error) &&
                rejected.origin == YoutubePlayerConfigOrigin.ANALYZED
            ) {
                playerSource.rejectAnalyzedConfig(player.hash, rejected.identity)
            }
            throw error
        }
    }

    private fun cacheKey(epoch: Long, playerId: String, kind: String, value: String): String {
        return "$epoch:$playerId:$kind:$value"
    }

    private data class YoutubeDecodedBatch(
        val signatures: Map<String, String>,
        val nValues: Map<String, String>,
        val configEpoch: Long,
        val provenance: YoutubeDecoderProvenance
    )

    private data class SelectedYoutubeRuntime(
        val runtime: YoutubeCipherRuntime,
        val config: YoutubePlayerCipherConfig
    )

    private suspend fun ensureRuntime(
        player: YoutubePlayerScript,
        configs: List<YoutubePlayerCipherConfig>,
        forceReplace: Boolean
    ): SelectedYoutubeRuntime {
        var lastFailure: Throwable? = null
        configs.forEach { config ->
            try {
                return SelectedYoutubeRuntime(
                    runtime = ensureRuntime(player, config, forceReplace),
                    config = config
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                lastFailure = error
                if (config.origin != YoutubePlayerConfigOrigin.ANALYZED) throw error
                if (!YoutubeRendererFailureClassifier.provesAnalyzedConfigWrong(error)) throw error
                rememberRejectedConfig(config.identity)
                playerSource.rejectAnalyzedConfig(player.hash, config.identity)
            }
        }
        throw lastFailure ?: ParsingException("No player.js candidate available for ${player.hash}")
    }

    private suspend fun ensureRuntime(
        player: YoutubePlayerScript,
        config: YoutubePlayerCipherConfig,
        forceReplace: Boolean
    ): YoutubeCipherRuntime {
        val current = runtime
        if (
            !forceReplace && current != null &&
            YoutubeRuntimeReusePolicy.canReuse(
                isDead = current.isDead,
                runtimeHash = runtimeHash,
                requestedHash = player.hash,
                runtimeConfigKey = runtimeConfigKey,
                requestedConfigKey = player.configKey,
                runtimeEpoch = runtimeConfigEpoch,
                currentEpoch = configStore.epoch
            )
        ) {
            scheduleQuickJsUpgrade(current, player, config)
            return current
        }
        if (current?.isDead == true) {
            invalidateRuntimeLocked()
        }
        val recoveryIdentity = "${player.hash}:${configStore.epoch}"
        if (!rendererRecovery.shouldAttempt(recoveryIdentity, SystemClock.elapsedRealtime())) {
            throw YoutubeRendererBackoffException()
        }
        if (config.identity in rejectedConfigIdentities) {
            throw YoutubeAnalyzedConfigFailureException(
                "Player config previously rejected by verification for ${player.hash}"
            )
        }
        val created = createCipherRuntime(player, config)
        val verification = try {
            verifyConfig(created, config)
        } catch (error: Throwable) {
            created.close()
            throw error
        }
        if (created is YoutubeCipherQuickJsRuntime && created.isDead) {
            created.close()
            throw YoutubeRendererFailureException(
                "QuickJS verification failed for ${player.hash}; WebView decides the config"
            )
        }
        if (
            verification.provesConfigWrong ||
            config.origin == YoutubePlayerConfigOrigin.ANALYZED && verification.verdict != YoutubeConfigVerdict.ACCEPTED
        ) {
            created.close()
            rememberRejectedConfig(config.identity)
            if (config.origin == YoutubePlayerConfigOrigin.ANALYZED) {
                playerSource.rejectAnalyzedConfig(player.hash, config.identity)
            }
            throw YoutubeAnalyzedConfigFailureException(
                "Player config verification rejected for ${player.hash}: ${verification.reason}"
            )
        }
        if (created.isDead) {
            created.close()
            throw YoutubeRendererFailureException(
                "Player config verification left the runtime dead for ${player.hash}"
            )
        }
        val previous = runtime
        runtime = created
        runtimeHash = player.hash
        runtimeConfigKey = player.configKey
        runtimeConfigEpoch = configStore.epoch
        runtimeConfigOrigin = config.origin
        if (previous != null && previous !== created) previous.close()
        return created
    }

    private fun quickJsEligible(config: YoutubePlayerCipherConfig): Boolean =
        QuickJsEngine.isAvailable && quickJsCircuit.allows() && config.identity !in quickJsRejectedConfigs

    private suspend fun createQuickJsRuntime(
        player: YoutubePlayerScript,
        config: YoutubePlayerCipherConfig
    ): YoutubeCipherQuickJsRuntime? {
        val started = SystemClock.elapsedRealtime()
        return try {
            YoutubeCipherQuickJsRuntime.create(player, config).also {
                Timber.i("Local decoder runtime=quickjs readyMs=%d hash=%s", SystemClock.elapsedRealtime() - started, player.hash)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            quickJsCircuit.onFailure()
            Timber.w(error, "Local decoder QuickJS runtime failed for %s", player.hash)
            null
        }
    }

    private suspend fun createCipherRuntime(
        player: YoutubePlayerScript,
        config: YoutubePlayerCipherConfig
    ): YoutubeCipherRuntime {
        if (quickJsEligible(config)) createQuickJsRuntime(player, config)?.let { return it }
        val started = SystemClock.elapsedRealtime()
        return YoutubeCipherWebRuntime.create(context, player, config).also {
            Timber.i("Local decoder runtime=webview readyMs=%d hash=%s", SystemClock.elapsedRealtime() - started, player.hash)
        }
    }

    private fun scheduleQuickJsUpgrade(
        webRuntime: YoutubeCipherRuntime,
        player: YoutubePlayerScript,
        config: YoutubePlayerCipherConfig
    ) {
        if (webRuntime !is YoutubeCipherWebRuntime || !quickJsEligible(config)) return
        if (!quickJsUpgradeInFlight.compareAndSet(false, true)) return
        upgradeScope.launch {
            try {
                upgradeToQuickJs(webRuntime, player, config)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                Timber.w(error, "Local decoder QuickJS upgrade failed for %s", player.hash)
            } finally {
                quickJsUpgradeInFlight.set(false)
            }
        }
    }

    private suspend fun upgradeToQuickJs(
        webRuntime: YoutubeCipherRuntime,
        player: YoutubePlayerScript,
        config: YoutubePlayerCipherConfig
    ) {
        val candidate = createQuickJsRuntime(player, config) ?: return
        var adopted = false
        try {
            val candidateOutputs = cipherProbeOutputs(candidate)
            if (candidateOutputs == null) {
                quickJsCircuit.onFailure()
                return
            }
            val referenceOutputs = cipherProbeOutputs(webRuntime) ?: return
            if (referenceOutputs != candidateOutputs) {
                rememberQuickJsRejectedConfig(config.identity)
                Timber.w("Local decoder QuickJS disagrees with WebView for %s", player.hash)
                return
            }
            runtimeMutex.withLock {
                if (runtime !== webRuntime) return@withLock
                runtime = candidate
                adopted = true
                webRuntime.close()
                Timber.i("Local decoder runtime upgraded webview->quickjs hash=%s", player.hash)
            }
        } finally {
            if (!adopted) candidate.close()
        }
    }

    private suspend fun cipherProbeOutputs(runtime: YoutubeCipherRuntime): List<String>? = try {
        YoutubePlayerConfigVerifier.SIGNATURE_PROBES.map { runtime.decodeSignature(it) } +
            YoutubePlayerConfigVerifier.THROTTLING_PROBES.map { runtime.transformN(it) }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Throwable) {
        null
    }

    private fun rememberRejectedConfig(identity: String) {
        if (rejectedConfigIdentities.size >= MAX_TRACKED_CONFIG_IDENTITIES) rejectedConfigIdentities.clear()
        rejectedConfigIdentities += identity
    }

    private suspend fun verifyConfig(
        runtime: YoutubeCipherRuntime,
        config: YoutubePlayerCipherConfig
    ): YoutubeConfigVerification {
        if (verifiedConfigIdentities.size >= MAX_TRACKED_CONFIG_IDENTITIES) verifiedConfigIdentities.clear()
        if (!verifiedConfigIdentities.add(config.identity)) {
            return YoutubeConfigVerification(YoutubeConfigVerdict.ACCEPTED, "already verified")
        }
        val verification = try {
            val signatureProbes = YoutubePlayerConfigVerifier.SIGNATURE_PROBES.map { input ->
                YoutubeCipherProbe(input, runtime.decodeSignature(input))
            }
            val throttlingProbes = YoutubePlayerConfigVerifier.THROTTLING_PROBES.map { input ->
                YoutubeCipherProbe(input, runtime.transformN(input))
            }
            YoutubePlayerConfigVerifier.verify(signatureProbes, throttlingProbes)
        } catch (error: CancellationException) {
            verifiedConfigIdentities.remove(config.identity)
            throw error
        } catch (error: Throwable) {
            verifiedConfigIdentities.remove(config.identity)
            Timber.w(error, "Player config verification inconclusive for %s", config.primaryHash)
            return YoutubeConfigVerification(YoutubeConfigVerdict.INCONCLUSIVE, "probe execution failed")
        }
        if (verification.verdict != YoutubeConfigVerdict.ACCEPTED) {
            verifiedConfigIdentities.remove(config.identity)
        }
        Timber.d(
            "Player config verification %s origin=%s hash=%s reason=%s",
            verification.verdict,
            config.origin,
            config.primaryHash,
            verification.reason
        )
        return verification
    }

    private suspend fun invalidateRuntimeLocked() {
        upgradeScope.coroutineContext.cancelChildren()
        val old = runtime
        runtime = null
        runtimeHash = ""
        runtimeConfigKey = ""
        runtimeConfigEpoch = -1L
        runtimeConfigOrigin = YoutubePlayerConfigOrigin.VALIDATED
        if (old != null) old.close()
    }
}

internal enum class YoutubePlayerConfigOrigin {
    VALIDATED,
    ANALYZED
}

internal data class YoutubePlayerCipherConfig(
    val primaryHash: String,
    val signatureExpression: String,
    val nClass: String?,
    val signatureTimestamp: Int,
    val nExpressionOverride: String? = null,
    val origin: YoutubePlayerConfigOrigin = YoutubePlayerConfigOrigin.VALIDATED
) {
    val nExpression: String
        get() = nExpressionOverride ?: YoutubePlayerConfigParser.buildNExpression(
            nClass ?: throw IllegalStateException("nClass unavailable")
        )

    val identity: String
        get() = listOf(
            primaryHash,
            signatureExpression,
            nClass.orEmpty(),
            signatureTimestamp.toString(),
            nExpressionOverride.orEmpty(),
            origin.name
        ).joinToString(":")
}

internal sealed class YoutubePlayerConfigParseResult {
    data class Success(
        val configs: Map<String, YoutubePlayerCipherConfig>,
        val skippedEntries: List<String>
    ) : YoutubePlayerConfigParseResult()

    data class Failure(val reason: String) : YoutubePlayerConfigParseResult()
}

internal object YoutubePlayerConfigParser {
    private val hashRegex = Regex("^[a-f0-9]{8}$")
    private val signatureRegex = Regex("^[A-Za-z0-9${'$'}_]{1,8}\\(\\d+,\\d+,INPUT\\)$")
    private val nClassRegex = Regex("^[A-Za-z0-9${'$'}_]{1,8}$")

    fun isValidHash(value: String): Boolean = hashRegex.matches(value)

    fun buildNExpression(nClass: String): String = YoutubePlayerAnalyzer.buildNExpression(nClass)

    fun parse(jsonText: String): YoutubePlayerConfigParseResult {
        val root = try {
            JSONObject(jsonText)
        } catch (error: Throwable) {
            return YoutubePlayerConfigParseResult.Failure("malformed JSON: ${error.message}")
        }
        val schemaValue = root.opt("schemaVersion")
        val schema = (schemaValue as? Number)?.toInt()
            ?: return YoutubePlayerConfigParseResult.Failure("schemaVersion missing or not an int")
        if (schema != 1) return YoutubePlayerConfigParseResult.Failure("unsupported schemaVersion $schema")
        val players = root.optJSONObject("players")
            ?: return YoutubePlayerConfigParseResult.Failure("players missing or not an object")

        val output = LinkedHashMap<String, YoutubePlayerCipherConfig>()
        val skipped = ArrayList<String>()
        val names = players.keys().asSequence().toList()
        names.forEach { hash ->
            val entry = parseEntry(hash, players.optJSONObject(hash))
            if (entry == null) {
                skipped += hash
                return@forEach
            }
            val keys = buildList {
                add(hash)
                addAll(entry.second)
            }
            val repeatedWithinEntry = keys.groupingBy { it }.eachCount().entries.firstOrNull { it.value > 1 }?.key
            val repeatedAcrossEntries = keys.firstOrNull { output.containsKey(it) }
            val duplicate = repeatedWithinEntry ?: repeatedAcrossEntries
            if (duplicate != null) {
                return YoutubePlayerConfigParseResult.Failure("duplicate hash/alias '$duplicate' in entry $hash")
            }
            keys.forEach { output[it] = entry.first }
        }
        return YoutubePlayerConfigParseResult.Success(output, skipped)
    }

    fun merge(
        bundled: Map<String, YoutubePlayerCipherConfig>,
        remote: Map<String, YoutubePlayerCipherConfig>
    ): Map<String, YoutubePlayerCipherConfig> {
        if (remote.isEmpty()) return bundled
        val overriddenPrimaryHashes = remote.values.mapTo(HashSet()) { it.primaryHash }
        return LinkedHashMap<String, YoutubePlayerCipherConfig>(bundled.size + remote.size).apply {
            bundled.forEach { (key, value) ->
                if (value.primaryHash !in overriddenPrimaryHashes) put(key, value)
            }
            putAll(remote)
        }
    }

    private fun parseEntry(
        hash: String,
        entry: JSONObject?
    ): Pair<YoutubePlayerCipherConfig, List<String>>? {
        if (!hashRegex.matches(hash) || entry == null) return null
        val sigValue = entry.opt("sig")
        val sig = sigValue as? String ?: return null
        if (!signatureRegex.matches(sig)) return null
        val nClassValue = entry.opt("nClass")
        val nClass = nClassValue as? String ?: return null
        if (!nClassRegex.matches(nClass)) return null
        val stsValue = entry.opt("sts")
        val sts = (stsValue as? Number)?.toInt() ?: return null
        if (sts <= 0) return null
        val aliases = parseAliases(entry.opt("aliases")) ?: return null
        return YoutubePlayerCipherConfig(hash, sig, nClass, sts) to aliases
    }

    private fun parseAliases(value: Any?): List<String>? {
        if (value == null || value === JSONObject.NULL) return emptyList()
        val array = value as? JSONArray ?: return null
        val aliases = ArrayList<String>(array.length())
        for (index in 0 until array.length()) {
            val alias = array.opt(index) as? String ?: return null
            if (!hashRegex.matches(alias)) return null
            aliases += alias
        }
        return aliases
    }
}

internal class YoutubeRefreshCooldowns(
    private val unknownWindowMs: Long,
    private val rejectionWindowMs: Long
) {
    private val unknownStamp = AtomicLong(0L)
    private val rejectionStamp = AtomicLong(0L)

    fun claimUnknown(now: Long): Boolean = claim(unknownStamp, now, unknownWindowMs)

    fun claimRejection(now: Long): Boolean = claim(rejectionStamp, now, rejectionWindowMs)

    fun resetUnknown() {
        unknownStamp.set(0L)
    }

    fun resetRejection() {
        rejectionStamp.set(0L)
    }

    internal fun unknownActive(now: Long): Boolean = YoutubePlayerConfigStore.withinWindow(
        now,
        unknownStamp.get(),
        unknownWindowMs
    )

    internal fun rejectionActive(now: Long): Boolean = YoutubePlayerConfigStore.withinWindow(
        now,
        rejectionStamp.get(),
        rejectionWindowMs
    )

    private fun claim(clock: AtomicLong, now: Long, cooldown: Long): Boolean {
        while (true) {
            val previous = clock.get()
            if (YoutubePlayerConfigStore.withinWindow(now, previous, cooldown)) return false
            if (clock.compareAndSet(previous, now)) return true
        }
    }
}

internal enum class YoutubeStreamRefreshResult {
    SKIPPED,
    NETWORK_FAILURE,
    UNCHANGED,
    CHANGED
}

private data class YoutubeConfigRefreshOutcome(
    val changed: Boolean,
    val reachedServer: Boolean
)

private data class YoutubeConfigRecovery(
    val requiredHash: String,
    val priorIdentity: String?
)

private data class YoutubeEmergencyOverride(
    val config: YoutubePlayerCipherConfig,
    val displacedIdentity: String
)

internal enum class YoutubePlayerConfigTrust {
    VERIFIED,
    PROVISIONAL
}

internal data class YoutubePlayerConfigSource(
    val id: String,
    val url: String,
    val trust: YoutubePlayerConfigTrust = YoutubePlayerConfigTrust.VERIFIED
) {
    init {
        require(id.isNotBlank()) { "Player config source id is blank" }
        require(url.startsWith("https://")) { "Player config source $id must use https" }
    }
}

internal object YoutubePlayerConfigSources {
    val ZEMER_UPSTREAM = YoutubePlayerConfigSource(
        id = "zemer-upstream",
        url = "https://raw.githubusercontent.com/ZemerTeam/zemer-cipher/master/library/src/main/assets/player_configs.json",
        trust = YoutubePlayerConfigTrust.PROVISIONAL
    )

    const val LEVYRA_VERIFIED_MIRROR_ID = "levyra-verified-mirror"
    const val LEVYRA_VERIFIED_MIRROR_URL =
        "https://raw.githubusercontent.com/LUC4N3X/Levyra-deepsound/main/app/src/main/assets/player_configs.json"

    val LEVYRA_VERIFIED_MIRROR = YoutubePlayerConfigSource(
        id = LEVYRA_VERIFIED_MIRROR_ID,
        url = LEVYRA_VERIFIED_MIRROR_URL,
        trust = YoutubePlayerConfigTrust.VERIFIED
    )

    val FARADAY_UPSTREAM = YoutubePlayerConfigSource(
        id = "faraday-upstream",
        url = "https://raw.githubusercontent.com/MetrolistGroup/faraday/master/registry/player_configs.json",
        trust = YoutubePlayerConfigTrust.PROVISIONAL
    )

    val active: List<YoutubePlayerConfigSource> = listOf(
        LEVYRA_VERIFIED_MIRROR,
        ZEMER_UPSTREAM,
        FARADAY_UPSTREAM
    )
}

private sealed class YoutubeConfigFetchResult {
    data object Unreachable : YoutubeConfigFetchResult()
    data object NotModified : YoutubeConfigFetchResult()
    data object Rejected : YoutubeConfigFetchResult()
    data class Accepted(
        val body: String,
        val etag: String,
        val parsed: YoutubePlayerConfigParseResult.Success
    ) : YoutubeConfigFetchResult()
}

internal class YoutubePlayerConfigStore(
    private val httpClient: OkHttpClient,
    private val cacheDir: File,
    private val bundledConfigText: () -> String,
    private val sources: List<YoutubePlayerConfigSource> = YoutubePlayerConfigSources.active,
    private val clock: () -> Long = System::currentTimeMillis,
    private val failStorageCommit: () -> Boolean = { false },
    private val failStagedVerification: () -> Boolean = { false }
) {
    constructor(context: Context, httpClient: OkHttpClient) : this(
        httpClient = httpClient,
        cacheDir = File(context.filesDir, "youtube_decoder"),
        bundledConfigText = {
            context.assets.open(BUNDLED_CONFIG_ASSET).bufferedReader().use { it.readText() }
        }
    )

    init {
        require(sources.isNotEmpty()) { "At least one player config source is required" }
        require(sources.map { it.id }.toSet().size == sources.size) { "Duplicate player config source id" }
    }

    private val mutex = Mutex()
    private val remoteFile = File(cacheDir, "player_configs_remote.json")
    private val metadataFile = File(cacheDir, "player_configs_meta.json")
    private val provisionalFile = File(cacheDir, "player_configs_provisional.json")
    private val provisionalMetadataFile = File(cacheDir, "player_configs_provisional_meta.json")
    private val cooldowns = YoutubeRefreshCooldowns(
        UNKNOWN_REFRESH_COOLDOWN_MS,
        REJECTION_REFRESH_COOLDOWN_MS
    )
    private var bundledConfigs: Map<String, YoutubePlayerCipherConfig> = emptyMap()
    private var verifiedConfigs: Map<String, YoutubePlayerCipherConfig> = emptyMap()
    private var provisionalConfigs: Map<String, YoutubePlayerCipherConfig> = emptyMap()
    private var emergencyOverrides: Map<String, YoutubeEmergencyOverride> = emptyMap()

    @Volatile
    private var mergedConfigs: Map<String, YoutubePlayerCipherConfig> = emptyMap()

    @Volatile
    private var initialized = false

    private val epochCounter = AtomicLong(1L)

    val epoch: Long
        get() = epochCounter.get()

    suspend fun configFor(hash: String, refreshUnknown: Boolean): YoutubePlayerCipherConfig? {
        ensureInitialized()
        mergedConfigs[hash]?.let { return it }
        if (refreshUnknown) refreshUnknownPlayer(hash)
        return mergedConfigs[hash]
    }

    suspend fun refreshAfterStreamRejection(rejectedHash: String): YoutubeStreamRefreshResult {
        ensureInitialized()
        return mutex.withLock {
            val now = clock()
            if (!cooldowns.claimRejection(now)) return@withLock YoutubeStreamRefreshResult.SKIPPED
            val priorIdentity = mergedConfigs[rejectedHash]?.identity
            val outcome = refreshLocked(
                force = true,
                reason = "stream-rejected",
                recovery = YoutubeConfigRecovery(requiredHash = rejectedHash, priorIdentity = priorIdentity)
            )
            if (!outcome.reachedServer) {
                cooldowns.resetRejection()
                return@withLock YoutubeStreamRefreshResult.NETWORK_FAILURE
            }
            if (outcome.changed) YoutubeStreamRefreshResult.CHANGED else YoutubeStreamRefreshResult.UNCHANGED
        }
    }

    suspend fun refresh(force: Boolean, reason: String): Boolean {
        ensureInitialized()
        return mutex.withLock { refreshLocked(force, reason).changed }
    }

    private suspend fun refreshUnknownPlayer(hash: String): Boolean {
        return mutex.withLock {
            if (mergedConfigs.containsKey(hash)) return@withLock true
            val now = clock()
            if (!cooldowns.claimUnknown(now)) return@withLock false
            val outcome = refreshLocked(
                force = true,
                reason = "unknown-player-$hash",
                recovery = YoutubeConfigRecovery(requiredHash = hash, priorIdentity = null)
            )
            if (!outcome.reachedServer) cooldowns.resetUnknown()
            mergedConfigs.containsKey(hash)
        }
    }

    private suspend fun ensureInitialized() {
        if (initialized) return
        mutex.withLock {
            if (initialized) return
            val bundled = withContext(Dispatchers.IO) { loadBundled() }
            val verified = withContext(Dispatchers.IO) { loadLayer(remoteFile, metadataFile, "verified") }
            val provisional = withContext(Dispatchers.IO) {
                loadLayer(provisionalFile, provisionalMetadataFile, "provisional")
            }
            bundledConfigs = bundled
            verifiedConfigs = verified
            provisionalConfigs = provisional
            mergedConfigs = mergeConfigs()
            initialized = true
        }
    }

    private suspend fun refreshLocked(
        force: Boolean,
        reason: String,
        recovery: YoutubeConfigRecovery? = null
    ): YoutubeConfigRefreshOutcome {
        val verifiedMetadata = withContext(Dispatchers.IO) { readMetadata(metadataFile) }
        val now = clock()
        if (!force && withinWindow(now, verifiedMetadata.checkedAtMs, CONFIG_TTL_MS)) {
            return YoutubeConfigRefreshOutcome(changed = false, reachedServer = false)
        }

        var reachedServer = false
        for (source in sources) {
            val metadata = if (source.trust == YoutubePlayerConfigTrust.VERIFIED) {
                verifiedMetadata
            } else {
                withContext(Dispatchers.IO) { readMetadata(provisionalMetadataFile) }
            }
            when (val result = fetchValidated(source, metadata, reason)) {
                YoutubeConfigFetchResult.Unreachable -> Unit
                YoutubeConfigFetchResult.Rejected -> reachedServer = true
                YoutubeConfigFetchResult.NotModified -> {
                    reachedServer = true
                    onNotModified(source, metadata, now, recovery)?.let { return it }
                }
                is YoutubeConfigFetchResult.Accepted -> {
                    onAccepted(source, result, now, reason, recovery)?.let { return it }
                }
            }
        }
        return YoutubeConfigRefreshOutcome(changed = false, reachedServer = reachedServer)
    }

    /** Handles a 304 for one source during a refresh. Returns a finished outcome, or null
     * when the recovery loop must continue with the next source. */
    private suspend fun onNotModified(
        source: YoutubePlayerConfigSource,
        metadata: YoutubeConfigMetadata,
        now: Long,
        recovery: YoutubeConfigRecovery?
    ): YoutubeConfigRefreshOutcome? {
        withContext(Dispatchers.IO) {
            runCatching { writeMetadata(metadataFileFor(source.trust), metadata.copy(checkedAtMs = now)) }
                .onFailure { Timber.w(it, "Player config metadata persistence failed") }
        }
        if (recovery == null) return YoutubeConfigRefreshOutcome(changed = false, reachedServer = true)
        if (source.trust == YoutubePlayerConfigTrust.PROVISIONAL) {
            val overrideChanged = installEmergencyOverride(recovery.requiredHash)
            if (overrideChanged != null) {
                return YoutubeConfigRefreshOutcome(changed = overrideChanged, reachedServer = true)
            }
        }
        return null
    }

    /** Handles an accepted payload for one source during a refresh. Returns a finished
     * outcome, or null when the recovery loop must continue with the next source. */
    private suspend fun onAccepted(
        source: YoutubePlayerConfigSource,
        result: YoutubeConfigFetchResult.Accepted,
        now: Long,
        reason: String,
        recovery: YoutubeConfigRecovery?
    ): YoutubeConfigRefreshOutcome? {
        val published = publishConfig(source, result, now, reason)
        if (published == null) return YoutubeConfigRefreshOutcome(changed = false, reachedServer = true)
        if (recovery == null) return YoutubeConfigRefreshOutcome(changed = published, reachedServer = true)
        if (source.trust == YoutubePlayerConfigTrust.VERIFIED) {
            if (recoveryResolvedByVerified(recovery)) {
                return YoutubeConfigRefreshOutcome(changed = published, reachedServer = true)
            }
            return null
        }
        val overrideChanged = installEmergencyOverride(recovery.requiredHash)
        if (overrideChanged != null) {
            return YoutubeConfigRefreshOutcome(changed = published || overrideChanged, reachedServer = true)
        }
        return null
    }

    private fun recoveryResolvedByVerified(recovery: YoutubeConfigRecovery): Boolean {
        val prior = recovery.priorIdentity
        return if (prior == null) {
            mergedConfigs.containsKey(recovery.requiredHash)
        } else {
            mergedConfigs[recovery.requiredHash]?.identity != prior
        }
    }

    private fun metadataFileFor(trust: YoutubePlayerConfigTrust): File {
        return if (trust == YoutubePlayerConfigTrust.VERIFIED) metadataFile else provisionalMetadataFile
    }

    private fun configFileFor(trust: YoutubePlayerConfigTrust): File {
        return if (trust == YoutubePlayerConfigTrust.VERIFIED) remoteFile else provisionalFile
    }

    private fun cachedConfigsFor(trust: YoutubePlayerConfigTrust): Map<String, YoutubePlayerCipherConfig> {
        return if (trust == YoutubePlayerConfigTrust.VERIFIED) verifiedConfigs else provisionalConfigs
    }

    private suspend fun fetchValidated(
        source: YoutubePlayerConfigSource,
        metadata: YoutubeConfigMetadata,
        reason: String
    ): YoutubeConfigFetchResult {
        val conditionalEtag = metadata.etag.takeIf {
            it.isNotBlank() &&
                cachedConfigsFor(source.trust).isNotEmpty() &&
                metadata.effectiveSourceId == source.id
        }
        val request = Request.Builder()
            .url(source.url)
            .get()
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .apply { conditionalEtag?.let { header("If-None-Match", it) } }
            .build()

        val response = try {
            httpClient.awaitText(request, MAX_CONFIG_BYTES)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "Player config refresh failed source=%s reason=%s", source.id, reason)
            return YoutubeConfigFetchResult.Unreachable
        }

        if (response.code == 304) {
            if (conditionalEtag != null) return YoutubeConfigFetchResult.NotModified
            Timber.w("Player config refresh rejected unsolicited 304 source=%s reason=%s", source.id, reason)
            return YoutubeConfigFetchResult.Rejected
        }
        if (response.code !in 200..299) {
            Timber.w("Player config refresh failed HTTP %s source=%s reason=%s", response.code, source.id, reason)
            return YoutubeConfigFetchResult.Rejected
        }
        val body = response.body
        if (body.length !in 32..MAX_CONFIG_BYTES) {
            Timber.w("Player config refresh rejected size=%s source=%s reason=%s", body.length, source.id, reason)
            return YoutubeConfigFetchResult.Rejected
        }
        val parsed = YoutubePlayerConfigParser.parse(body)
        if (parsed !is YoutubePlayerConfigParseResult.Success) {
            val failure = parsed as YoutubePlayerConfigParseResult.Failure
            Timber.w("Player config refresh rejected source=%s: %s", source.id, failure.reason)
            return YoutubeConfigFetchResult.Rejected
        }
        if (parsed.configs.isEmpty()) {
            Timber.w("Player config refresh rejected empty table source=%s reason=%s", source.id, reason)
            return YoutubeConfigFetchResult.Rejected
        }
        return YoutubeConfigFetchResult.Accepted(body, response.etag, parsed)
    }

    private fun mergeConfigs(): Map<String, YoutubePlayerCipherConfig> {
        val base = if (verifiedConfigs.isEmpty()) {
            bundledConfigs
        } else {
            YoutubePlayerConfigParser.merge(bundledConfigs, verifiedConfigs)
        }
        if (emergencyOverrides.isEmpty()) return base
        return YoutubePlayerConfigParser.merge(base, emergencyOverrides.mapValues { it.value.config })
    }

    private fun applyMerged(next: Map<String, YoutubePlayerCipherConfig>): Boolean {
        val changed = fingerprint(mergedConfigs) != fingerprint(next)
        mergedConfigs = next
        if (changed) epochCounter.incrementAndGet()
        return changed
    }

    /** Installs a temporary in-memory override for one logical player recovered from the
     * provisional cache. Returns null when the provisional cache has no entry for the hash,
     * false when an identical override is already active, and true when the effective
     * configuration changed. Verified disk state is never touched. */
    private fun installEmergencyOverride(hash: String): Boolean? {
        val entry = provisionalConfigs[hash] ?: return null
        val keys = provisionalConfigs.entries
            .filter { it.value.primaryHash == entry.primaryHash }
            .map { it.key }
            .toSet()
        if (keys.isEmpty()) return null
        if (keys.all { emergencyOverrides[it]?.config == entry }) return false
        val next = emergencyOverrides.toMutableMap()
        for (key in keys) {
            next[key] = YoutubeEmergencyOverride(
                config = entry,
                displacedIdentity = mergedConfigs[key]?.identity.orEmpty()
            )
        }
        emergencyOverrides = next
        return applyMerged(mergeConfigs())
    }

    /** Drops emergency overrides for players whose verified configuration genuinely changed,
     * so verified data becomes authoritative again. Overrides stay when the verified config
     * is still the rejected generation or the player is absent from verified data. */
    private fun clearResolvedEmergencyOverrides() {
        if (emergencyOverrides.isEmpty()) return
        val remaining = emergencyOverrides.filter { (hash, override) ->
            val verifiedEntry = verifiedConfigs[hash]
            verifiedEntry == null || verifiedEntry.identity == override.displacedIdentity
        }
        if (remaining.size != emergencyOverrides.size) {
            emergencyOverrides = remaining
        }
    }

    private suspend fun publishConfig(
        source: YoutubePlayerConfigSource,
        accepted: YoutubeConfigFetchResult.Accepted,
        now: Long,
        reason: String
    ): Boolean? {
        val nextRemote = accepted.parsed.configs
        val metadata = YoutubeConfigMetadata(
            etag = accepted.etag,
            checkedAtMs = now,
            contentSha256 = sha256(accepted.body),
            sourceId = source.id
        )
        val persisted = withContext(Dispatchers.IO) {
            writeConfigTransaction(
                configFileFor(source.trust),
                accepted.body,
                metadataFileFor(source.trust),
                metadata
            )
        }
        if (!persisted) {
            Timber.w(
                "Player config persistence failed source=%s reason=%s; keeping previous generation",
                source.id,
                reason
            )
            return null
        }
        if (source.trust == YoutubePlayerConfigTrust.VERIFIED) {
            verifiedConfigs = nextRemote
            clearResolvedEmergencyOverrides()
        } else {
            provisionalConfigs = nextRemote
        }
        val changed = applyMerged(mergeConfigs())
        Timber.d(
            "Player config refresh completed changed=%s epoch=%s entries=%s skipped=%s trust=%s source=%s reason=%s",
            changed,
            epoch,
            nextRemote.size,
            accepted.parsed.skippedEntries.size,
            source.trust,
            source.id,
            reason
        )
        return changed
    }

    /** Publishes a config body and its metadata as one recoverable transaction. Both files are
     * staged and verified first, the previous pair is preserved, then both are committed. Any
     * commit failure restores the previous pair and removes staging/backup files. */
    private fun writeConfigTransaction(
        configFile: File,
        configText: String,
        metaFile: File,
        metadata: YoutubeConfigMetadata
    ): Boolean {
        val parent = configFile.parentFile ?: return false
        if (!parent.exists() && !parent.mkdirs()) return false
        val staged = stageConfigPair(parent, configFile, configText, metaFile, metadata.toJson())
            ?: return false
        return commitConfigPair(configFile, metaFile, staged.first, staged.second)
    }

    private fun stageConfigPair(
        parent: File,
        configFile: File,
        configText: String,
        metaFile: File,
        metaText: String
    ): Pair<File, File>? {
        val stagedConfig = File(parent, ".${configFile.name}.${UUID.randomUUID()}.tmp")
        val stagedMeta = File(parent, ".${metaFile.name}.${UUID.randomUUID()}.tmp")
        val staged = writeFsynced(stagedConfig, configText) &&
            writeFsynced(stagedMeta, metaText) &&
            verifyStaged(stagedConfig, configText) &&
            verifyStaged(stagedMeta, metaText)
        if (!staged) {
            stagedConfig.delete()
            stagedMeta.delete()
            return null
        }
        return stagedConfig to stagedMeta
    }

    /** Reads a staged file back and compares it with the expected content. Filesystem or
     * decoding failures fail closed instead of escaping as transaction-internal errors. */
    private fun verifyStaged(file: File, expected: String): Boolean {
        if (failStagedVerification()) return false
        return try {
            file.readText() == expected
        } catch (error: IOException) {
            false
        } catch (error: SecurityException) {
            false
        }
    }

    private fun commitConfigPair(
        configFile: File,
        metaFile: File,
        stagedConfig: File,
        stagedMeta: File
    ): Boolean {
        val parent = configFile.parentFile ?: return false
        val backupConfig = File(parent, ".${configFile.name}.${UUID.randomUUID()}.bak")
        val backupMeta = File(parent, ".${metaFile.name}.${UUID.randomUUID()}.bak")
        val hadConfig = configFile.exists()
        val hadMeta = metaFile.exists()
        try {
            if (hadConfig && !configFile.renameTo(backupConfig)) return false
            if (hadMeta && !metaFile.renameTo(backupMeta)) {
                if (hadConfig) backupConfig.renameTo(configFile)
                return false
            }
            if (!stagedConfig.renameTo(configFile)) {
                restoreConfigPair(configFile, metaFile, backupConfig, backupMeta, hadConfig, hadMeta)
                return false
            }
            if (failStorageCommit() || !stagedMeta.renameTo(metaFile)) {
                restoreConfigPair(configFile, metaFile, backupConfig, backupMeta, hadConfig, hadMeta)
                return false
            }
            backupConfig.delete()
            backupMeta.delete()
            return true
        } finally {
            cleanupConfigPair(configFile, metaFile, stagedConfig, stagedMeta, backupConfig, backupMeta)
        }
    }

    private fun restoreConfigPair(
        configFile: File,
        metaFile: File,
        backupConfig: File,
        backupMeta: File,
        hadConfig: Boolean,
        hadMeta: Boolean
    ) {
        configFile.delete()
        if (hadConfig) backupConfig.renameTo(configFile)
        if (hadMeta) backupMeta.renameTo(metaFile)
    }

    private fun cleanupConfigPair(
        configFile: File,
        metaFile: File,
        stagedConfig: File,
        stagedMeta: File,
        backupConfig: File,
        backupMeta: File
    ) {
        stagedConfig.delete()
        stagedMeta.delete()
        if (configFile.exists()) {
            backupConfig.delete()
        } else if (backupConfig.exists()) {
            backupConfig.renameTo(configFile)
        }
        if (metaFile.exists()) {
            backupMeta.delete()
        } else if (backupMeta.exists()) {
            backupMeta.renameTo(metaFile)
        }
    }

    private fun writeFsynced(file: File, text: String): Boolean {
        return runCatching {
            FileOutputStream(file).use { output ->
                output.write(text.toByteArray(StandardCharsets.UTF_8))
                output.flush()
                output.fd.sync()
            }
            true
        }.getOrDefault(false)
    }

    private fun loadBundled(): Map<String, YoutubePlayerCipherConfig> {
        val text = bundledConfigText()
        return when (val parsed = YoutubePlayerConfigParser.parse(text)) {
            is YoutubePlayerConfigParseResult.Success -> parsed.configs.takeIf { it.isNotEmpty() }
                ?: throw IllegalStateException("Bundled player config is empty")
            is YoutubePlayerConfigParseResult.Failure -> throw IllegalStateException("Invalid bundled player config: ${parsed.reason}")
        }
    }

    private fun loadLayer(
        configFile: File,
        metaFile: File,
        label: String
    ): Map<String, YoutubePlayerCipherConfig> {
        if (!configFile.isFile) return emptyMap()
        return runCatching {
            val body = configFile.readText()
            val metadata = readMetadata(metaFile)
            if (metadata.contentSha256.isNotBlank() && metadata.contentSha256 != sha256(body)) {
                throw IllegalStateException("$label player config checksum mismatch")
            }
            when (val parsed = YoutubePlayerConfigParser.parse(body)) {
                is YoutubePlayerConfigParseResult.Success -> parsed.configs.takeIf { it.isNotEmpty() }
                    ?: throw IllegalStateException("Cached $label player config is empty")
                is YoutubePlayerConfigParseResult.Failure -> throw IllegalStateException(parsed.reason)
            }
        }.onFailure {
            Timber.w(it, "Discarding invalid cached %s player config", label)
            configFile.delete()
            metaFile.delete()
        }.getOrDefault(emptyMap())
    }

    private fun readMetadata(metaFile: File): YoutubeConfigMetadata {
        if (!metaFile.isFile) return YoutubeConfigMetadata()
        return runCatching {
            val json = JSONObject(metaFile.readText())
            YoutubeConfigMetadata(
                etag = json.optString("etag"),
                checkedAtMs = json.optLong("checkedAtMs"),
                contentSha256 = json.optString("contentSha256"),
                sourceId = json.optString("sourceId")
            )
        }.getOrDefault(YoutubeConfigMetadata())
    }

    private fun writeMetadata(metaFile: File, metadata: YoutubeConfigMetadata) {
        val json = JSONObject()
            .put("etag", metadata.etag)
            .put("checkedAtMs", metadata.checkedAtMs)
            .put("contentSha256", metadata.contentSha256)
            .put("sourceId", metadata.sourceId)
        writeAtomic(metaFile, json.toString())
    }

    private fun fingerprint(configs: Map<String, YoutubePlayerCipherConfig>): String {
        return configs.entries
            .sortedBy { it.key }
            .joinToString("|") { (key, value) -> "$key:${value.identity}" }
    }

    companion object {
        private const val BUNDLED_CONFIG_ASSET = "player_configs.json"
        private const val USER_AGENT = "Levyra/2.3.20 Android local-decoder"
        private const val CONFIG_TTL_MS = 6L * 60L * 60L * 1000L
        private const val UNKNOWN_REFRESH_COOLDOWN_MS = 60_000L
        private const val REJECTION_REFRESH_COOLDOWN_MS = 5L * 60L * 1000L
        private const val MAX_CONFIG_BYTES = 512_000

        internal fun withinWindow(now: Long, timestamp: Long, window: Long): Boolean {
            return timestamp > 0L && (now - timestamp) in 0 until window
        }

        internal fun writeAtomic(file: File, text: String) {
            file.parentFile?.mkdirs()
            val parent = file.parentFile ?: throw IOException("Missing parent for ${file.name}")
            val temp = File(parent, ".${file.name}.${UUID.randomUUID()}.tmp")
            val backup = File(parent, ".${file.name}.${UUID.randomUUID()}.bak")
            try {
                FileOutputStream(temp).use { output ->
                    output.write(text.toByteArray(StandardCharsets.UTF_8))
                    output.flush()
                    output.fd.sync()
                }
                if (!file.exists()) {
                    if (!temp.renameTo(file)) throw IOException("Unable to install ${file.name}")
                    return
                }
                if (!file.renameTo(backup)) throw IOException("Unable to preserve ${file.name}")
                if (!temp.renameTo(file)) {
                    backup.renameTo(file)
                    throw IOException("Unable to replace ${file.name}")
                }
                backup.delete()
            } finally {
                temp.delete()
                if (backup.exists() && !file.exists()) backup.renameTo(file)
                if (backup.exists() && file.exists()) backup.delete()
            }
        }
    }
}

private data class YoutubeConfigMetadata(
    val etag: String = "",
    val checkedAtMs: Long = 0L,
    val contentSha256: String = "",
    val sourceId: String = ""
) {
    val effectiveSourceId: String
        get() = sourceId.ifBlank { YoutubePlayerConfigSources.LEVYRA_VERIFIED_MIRROR_ID }

    fun toJson(): String = JSONObject()
        .put("etag", etag)
        .put("checkedAtMs", checkedAtMs)
        .put("contentSha256", contentSha256)
        .put("sourceId", sourceId)
        .toString()
}

private data class YoutubePlayerScript(
    val hash: String,
    val configKey: String,
    val javascript: String,
    val signatureTimestamp: Int?,
    val analyzedConfigs: List<YoutubePlayerCipherConfig> = emptyList()
) {
    val analyzedConfig: YoutubePlayerCipherConfig?
        get() = analyzedConfigs.firstOrNull()
}

private class YoutubePlayerJsSource(
    private val context: Context,
    private val httpClient: OkHttpClient,
    private val configStore: YoutubePlayerConfigStore
) {
    private val mutex = Mutex()
    private val diskMutex = Mutex()
    private val cacheDir = File(context.filesDir, "youtube_decoder")
    private val metadataFile = File(cacheDir, "current_player.json")
    private val rejectedAnalyzerIdentities = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var memory: YoutubePlayerScript? = null

    suspend fun get(forceRefresh: Boolean): YoutubePlayerScript = mutex.withLock {
        if (!forceRefresh) {
            memory?.let { return@withLock rebindConfig(it, refreshUnknown = false) }
            withContext(Dispatchers.IO) { readDisk() }?.let { cached ->
                val rebound = rebindConfig(cached, refreshUnknown = false)
                memory = rebound
                return@withLock rebound
            }
        }
        val hash = fetchPlayerHash()
        val javascript = downloadPlayerJs(hash)
        val player = resolvePlayer(hash, javascript, refreshUnknown = true)
        writeDisk(player)
        memory = player
        player
    }

    suspend fun rejectAnalyzedConfig(hash: String, identity: String) = mutex.withLock {
        if (identity.isBlank()) return@withLock
        if (rejectedAnalyzerIdentities.size >= MAX_TRACKED_CONFIG_IDENTITIES) {
            rejectedAnalyzerIdentities.clear()
        }
        rejectedAnalyzerIdentities += identity
        if (memory?.hash == hash) {
            memory = memory?.copy(
                analyzedConfigs = memory?.analyzedConfigs.orEmpty().filterNot { it.identity == identity }
            )
        }
    }

    private suspend fun resolvePlayer(
        hash: String,
        javascript: String,
        refreshUnknown: Boolean
    ): YoutubePlayerScript {
        val configKey = resolveConfigKey(hash, javascript, refreshUnknown) ?: hash
        val validated = configStore.configFor(configKey, refreshUnknown = false)
        val analyzed = if (validated == null) {
            YoutubePlayerJsAnalyzer.analyzeCandidates(hash, javascript)
                .filterNot { it.identity in rejectedAnalyzerIdentities }
        } else {
            emptyList()
        }
        val sts = YoutubePlayerJsAnalyzer.extractSignatureTimestamp(hash, javascript)
            ?: validated?.signatureTimestamp
            ?: analyzed.firstOrNull()?.signatureTimestamp
        return YoutubePlayerScript(hash, configKey, javascript, sts, analyzed)
    }

    private suspend fun rebindConfig(
        player: YoutubePlayerScript,
        refreshUnknown: Boolean
    ): YoutubePlayerScript {
        val configKey = resolveConfigKey(player.hash, player.javascript, refreshUnknown) ?: player.hash
        val validated = configStore.configFor(configKey, refreshUnknown = false)
        val analyzed = when {
            validated != null -> emptyList()
            player.analyzedConfigs.isNotEmpty() -> player.analyzedConfigs
            else -> YoutubePlayerJsAnalyzer.analyzeCandidates(player.hash, player.javascript)
        }.filterNot { it.identity in rejectedAnalyzerIdentities }
        return player.copy(
            configKey = configKey,
            signatureTimestamp = YoutubePlayerJsAnalyzer.extractSignatureTimestamp(player.hash, player.javascript)
                ?: validated?.signatureTimestamp
                ?: analyzed.firstOrNull()?.signatureTimestamp,
            analyzedConfigs = analyzed
        )
    }

    private suspend fun resolveConfigKey(
        hash: String,
        javascript: String,
        refreshUnknown: Boolean
    ): String? {
        if (configStore.configFor(hash, refreshUnknown = false) != null) return hash
        val fingerprint = YoutubePlayerJsSupport.playerFingerprint(javascript)
        if (configStore.configFor(fingerprint, refreshUnknown = false) != null) return fingerprint
        if (!refreshUnknown) return null
        configStore.configFor(hash, refreshUnknown = true)
        return when {
            configStore.configFor(hash, refreshUnknown = false) != null -> hash
            configStore.configFor(fingerprint, refreshUnknown = false) != null -> fingerprint
            else -> null
        }
    }

    suspend fun invalidate() = mutex.withLock {
        memory = null
        diskMutex.withLock {
            withContext(Dispatchers.IO) {
                cacheDir.listFiles()
                    ?.filter { YoutubePlayerJsSupport.isPlayerJsCacheFile(it.name) || it.name == metadataFile.name }
                    ?.forEach { it.delete() }
            }
        }
    }

    suspend fun trimMemory() = mutex.withLock {
        memory = null
    }

    private fun readDisk(): YoutubePlayerScript? {
        return runCatching {
            if (!metadataFile.isFile) return null
            val json = JSONObject(metadataFile.readText())
            val hash = json.optString("hash")
            val savedAt = json.optLong("savedAt")
            if (!YoutubePlayerConfigParser.isValidHash(hash)) return null
            if (!YoutubePlayerConfigStore.withinWindow(System.currentTimeMillis(), savedAt, PLAYER_TTL_MS)) return null
            val file = File(cacheDir, "player_$hash.js")
            if (!file.isFile) return null
            val javascript = file.readText()
            if (!isValidPlayerJs(javascript)) return null
            val expected = json.optString("sha256")
            if (expected.isNotBlank() && expected != sha256(javascript)) return null
            val configKey = json.optString("configKey")
                .takeIf { YoutubePlayerConfigParser.isValidHash(it) }
                ?: hash
            val sts = json.optInt("signatureTimestamp", 0).takeIf { it > 0 }
                ?: YoutubePlayerJsAnalyzer.extractSignatureTimestamp(hash, javascript)
            YoutubePlayerScript(hash, configKey, javascript, sts)
        }.onFailure { Timber.w(it, "Cached player JS rejected") }.getOrNull()
    }

    private suspend fun writeDisk(player: YoutubePlayerScript) {
        diskMutex.withLock {
            withContext(Dispatchers.IO) {
                cacheDir.mkdirs()
                val file = File(cacheDir, "player_${player.hash}.js")
                YoutubePlayerConfigStore.writeAtomic(file, player.javascript)
                val persisted = file.readText()
                if (!isValidPlayerJs(persisted) || sha256(persisted) != sha256(player.javascript)) {
                    throw IOException("Player JS cache verification failed")
                }
                val metadata = JSONObject()
                    .put("hash", player.hash)
                    .put("configKey", player.configKey)
                    .put("savedAt", System.currentTimeMillis())
                    .put("signatureTimestamp", player.signatureTimestamp ?: 0)
                    .put("sha256", sha256(player.javascript))
                YoutubePlayerConfigStore.writeAtomic(metadataFile, metadata.toString())
                prunePlayerFiles(player.hash)
            }
        }
    }

    private fun prunePlayerFiles(currentHash: String) {
        val files = cacheDir.listFiles()
            ?.filter { YoutubePlayerJsSupport.isPlayerJsCacheFile(it.name) }
            ?.map { it to it.lastModified() }
            ?.sortedByDescending { it.second }
            ?.map { it.first }
            .orEmpty()
        val keep = files.filter { it.name == "player_$currentHash.js" }.toMutableList()
        files.filterNot { it.name == "player_$currentHash.js" }
            .take(MAX_CACHED_PLAYERS - keep.size)
            .forEach(keep::add)
        val keepPaths = keep.mapTo(HashSet()) { it.absolutePath }
        files.filterNot { it.absolutePath in keepPaths }.forEach { it.delete() }
    }

    private suspend fun fetchPlayerHash(): String {
        val samples = ArrayList<YoutubePlayerSample>(PLAYER_SAMPLE_SOURCES.size)
        var primaryFailure: Throwable? = null
        PLAYER_SAMPLE_SOURCES.forEach { source ->
            try {
                sampleHash(source)?.let { samples += YoutubePlayerSample(it, source.name) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                if (source.required) primaryFailure = error
                Timber.w(error, "Player hash sample failed source=%s", source.name)
            }
        }
        val observation = YoutubePlayerSampleAggregator.aggregate(samples)
            ?: throw ParsingException(
                "Unable to extract YouTube player hash",
                primaryFailure
            )
        if (observation.rotating) {
            Timber.d(
                "Rotating YouTube player detected dominant=%s alternates=%s",
                observation.dominantHash,
                observation.alternateHashes
            )
            observation.alternateHashes.forEach { alternate ->
                runCatching { configStore.configFor(alternate, refreshUnknown = true) }
                    .onFailure { Timber.w(it, "Alternate player config lookup failed for %s", alternate) }
            }
        }
        return observation.dominantHash
    }

    private suspend fun sampleHash(source: PlayerSampleSource): String? {
        val request = Request.Builder()
            .url(source.url)
            .get()
            .header("User-Agent", USER_AGENT)
            .header("Accept", "*/*")
            .build()
        val response = httpClient.awaitText(request, source.maxBytes)
        if (response.code !in 200..299) throw ParsingException("${source.name} HTTP ${response.code}")
        return YoutubePlayerJsSupport.extractPlayerHash(response.body)
    }

    private data class PlayerSampleSource(
        val name: String,
        val url: String,
        val maxBytes: Int,
        val required: Boolean
    )

    private suspend fun downloadPlayerJs(hash: String): String {
        val failures = ArrayList<String>()
        PLAYER_LOCALES.forEach { locale ->
            val url = "https://www.youtube.com/s/player/$hash/player_ias.vflset/$locale/base.js"
            val request = Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", USER_AGENT)
                .header("Accept", "*/*")
                .build()
            try {
                val response = httpClient.awaitText(request, MAX_PLAYER_JS_BYTES)
                if (response.code !in 200..299) throw ParsingException("HTTP ${response.code}")
                if (!isValidPlayerJs(response.body)) throw ParsingException("invalid player JS")
                return response.body
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                failures += "$locale:${error.message.orEmpty()}"
            }
        }
        throw ParsingException("Unable to download player JS for $hash (${failures.joinToString()})")
    }

    companion object {
        private const val IFRAME_API_URL = "https://www.youtube.com/iframe_api"
        private const val EMBED_SAMPLE_URL = "https://www.youtube.com/embed/"
        private val PLAYER_SAMPLE_SOURCES = listOf(
            PlayerSampleSource("iframe_api", IFRAME_API_URL, MAX_IFRAME_BYTES, required = true),
            PlayerSampleSource("embed", EMBED_SAMPLE_URL, MAX_EMBED_BYTES, required = false)
        )
        private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 16) AppleWebKit/537.36 Chrome/150.0.0.0 Mobile Safari/537.36"
        private const val PLAYER_TTL_MS = 6L * 60L * 60L * 1000L
        private const val MAX_IFRAME_BYTES = 1_000_000
        private const val MAX_EMBED_BYTES = 2_000_000
        private const val MAX_PLAYER_JS_BYTES = 6_000_000
        private const val MAX_CACHED_PLAYERS = 2
        private val PLAYER_LOCALES = listOf("en_GB", "en_US", "it_IT")

        private fun isValidPlayerJs(value: String): Boolean {
            return value.length >= 100_000 && value.contains("_yt_player") && value.contains("})(_yt_player);")
        }

    }
}

internal object YoutubePlayerJsAnalyzer {
    fun analyze(hash: String, javascript: String): YoutubePlayerCipherConfig? =
        analyzeCandidates(hash, javascript).singleOrNull()

    fun analyzeCandidates(hash: String, javascript: String): List<YoutubePlayerCipherConfig> {
        if (!YoutubePlayerConfigParser.isValidHash(hash)) return emptyList()
        return candidatesByHash.getOrPut(playerMemoKey(hash, javascript)) { computeCandidates(hash, javascript) }
    }

    fun extractSignatureTimestamp(hash: String, javascript: String): Int? =
        if (YoutubePlayerConfigParser.isValidHash(hash)) {
            timestampByHash.getOrPut(playerMemoKey(hash, javascript)) { YoutubePlayerAnalyzer.extractSignatureTimestamp(javascript) }
        } else {
            YoutubePlayerAnalyzer.extractSignatureTimestamp(javascript)
        }

    private fun playerMemoKey(hash: String, javascript: String): String = "$hash:${javascript.length}:${javascript.hashCode()}"

    private val candidatesByHash = PlayerAnalysisMemo<List<YoutubePlayerCipherConfig>>()
    private val timestampByHash = PlayerAnalysisMemo<Int?>()

    private fun computeCandidates(hash: String, javascript: String): List<YoutubePlayerCipherConfig> {
        val analysis = YoutubePlayerAnalyzer.analyze(javascript) as? YoutubePlayerAnalysis.Candidates
            ?: return emptyList()
        return analysis.transforms.map { transform ->
            YoutubePlayerCipherConfig(
                primaryHash = hash,
                signatureExpression = transform.signatureExpression,
                nClass = null,
                signatureTimestamp = analysis.signatureTimestamp,
                nExpressionOverride = transform.nExpression,
                origin = YoutubePlayerConfigOrigin.ANALYZED
            )
        }
    }

    fun extractSignatureTimestamp(javascript: String): Int? =
        YoutubePlayerAnalyzer.extractSignatureTimestamp(javascript)
}

internal object YoutubeLocalDecoderFeedbackPolicy {
    private const val FEEDBACK_WINDOW_MS = 10L * 60L * 1000L

    fun shouldRefresh(source: String, now: Long, lastDecodeAtMs: Long): Boolean {
        val normalized = source.lowercase(Locale.ROOT)
        val relevantSource = normalized.contains("youtube") || normalized.contains("levyraextractor")
        return relevantSource && YoutubePlayerConfigStore.withinWindow(now, lastDecodeAtMs, FEEDBACK_WINDOW_MS)
    }
}

internal data class YoutubeStreamRejectionAction(
    val invalidateRuntime: Boolean,
    val invalidatePlayerSource: Boolean
)

internal object YoutubeStreamRejectionActionPolicy {
    fun decide(result: YoutubeStreamRefreshResult, generationMatches: Boolean): YoutubeStreamRejectionAction {
        val actionable = generationMatches && result == YoutubeStreamRefreshResult.CHANGED
        return YoutubeStreamRejectionAction(invalidateRuntime = actionable, invalidatePlayerSource = actionable)
    }
}

internal object YoutubeRuntimeReusePolicy {
    fun canReuse(
        isDead: Boolean,
        runtimeHash: String,
        requestedHash: String,
        runtimeConfigKey: String,
        requestedConfigKey: String,
        runtimeEpoch: Long,
        currentEpoch: Long
    ): Boolean {
        return !isDead &&
            runtimeHash == requestedHash &&
            runtimeConfigKey == requestedConfigKey &&
            runtimeEpoch == currentEpoch
    }
}

internal object YoutubeCipherRuntimeFailurePolicy {
    fun marksRuntimeDead(error: Throwable): Boolean {
        return error is TimeoutCancellationException ||
            (error !is CancellationException &&
                error.message?.contains("timeout", ignoreCase = true) == true)
    }
}

internal class YoutubeRendererBackoffException : ParsingException("Local decoder renderer in recovery backoff")

internal class YoutubeRendererFailureException(message: String) : ParsingException(message)

internal class YoutubeAnalyzedConfigFailureException(message: String) : ParsingException(message)

internal object YoutubeRendererFailureClassifier {
    fun countsAsRendererFailure(error: Throwable): Boolean = error is YoutubeRendererFailureException

    fun provesAnalyzedConfigWrong(error: Throwable): Boolean =
        error is YoutubeAnalyzedConfigFailureException
}

internal class YoutubeRendererRecoveryPolicy(
    private val maxConsecutiveFailures: Int = DEFAULT_MAX_CONSECUTIVE_FAILURES,
    private val backoffMs: Long = DEFAULT_BACKOFF_MS
) {
    private var consecutiveFailures = 0
    private var backoffUntilMs = 0L
    private var failureIdentity = ""

    @Synchronized
    fun shouldAttempt(identity: String, nowMs: Long): Boolean {
        if (identity != failureIdentity) return true
        return consecutiveFailures < maxConsecutiveFailures || nowMs >= backoffUntilMs
    }

    @Synchronized
    fun onFailure(identity: String, nowMs: Long) {
        if (identity != failureIdentity) {
            failureIdentity = identity
            consecutiveFailures = 0
            backoffUntilMs = 0L
        }
        consecutiveFailures++
        if (consecutiveFailures >= maxConsecutiveFailures) {
            backoffUntilMs = nowMs + backoffMs
        }
    }

    @Synchronized
    fun onSuccess() {
        consecutiveFailures = 0
        backoffUntilMs = 0L
        failureIdentity = ""
    }

    companion object {
        const val DEFAULT_MAX_CONSECUTIVE_FAILURES = 3
        const val DEFAULT_BACKOFF_MS = 60_000L
    }
}

internal object YoutubePlayerJsSupport {
    private val hashRegex = Regex("/s/player/([A-Za-z0-9_-]{8,32})/")
    private val playerCacheFileRegex = Regex("^player_[a-f0-9]{8}\\.js$")
    private val transformedNRegex = Regex("^[A-Za-z0-9_-]+$")

    fun isPlayerJsCacheFile(name: String): Boolean = playerCacheFileRegex.matches(name)

    fun extractPlayerHash(iframeApiBody: String): String? {
        val normalized = iframeApiBody.replace("\\/", "/")
        return hashRegex.find(normalized)?.groupValues?.getOrNull(1)
            ?.takeIf { YoutubePlayerConfigParser.isValidHash(it) }
    }

    fun playerFingerprint(javascript: String): String {
        val bytes = javascript.toByteArray(StandardCharsets.UTF_8)
        val length = minOf(bytes.size, 10_000)
        return MessageDigest.getInstance("MD5")
            .digest(bytes.copyOfRange(0, length))
            .joinToString("") { byte -> "%02x".format(byte) }
            .take(8)
    }

    fun isValidSignatureTransform(input: String, output: String): Boolean {
        return output.isNotBlank() && output != input
    }

    fun isValidNTransform(input: String, output: String): Boolean {
        return output != input && output.length >= 5 && transformedNRegex.matches(output)
    }

    fun injectExports(javascript: String, config: YoutubePlayerCipherConfig): String {
        val signature = config.signatureExpression.replace("INPUT", "sig")
        val nExpression = config.nExpression.replace("INPUT", "n")
        val exports = ";window.__levyraSig=function(sig){return $signature;};window.__levyraN=function(n){return $nExpression;};"
        val marker = "})(_yt_player);"
        val index = javascript.lastIndexOf(marker)
        if (index < 0) {
            throw YoutubeAnalyzedConfigFailureException("YouTube player export marker not found")
        }
        return javascript.substring(0, index) + exports + javascript.substring(index)
    }
}

private interface YoutubeCipherRuntime {
    val isDead: Boolean
    suspend fun decodeSignature(value: String): String
    suspend fun transformN(value: String): String
    suspend fun close()
}

internal class YoutubeQuickJsCircuit(private val clockMs: () -> Long) {
    private var failures = 0
    private var reopenAtMs = 0L

    @Synchronized
    fun allows(): Boolean = clockMs() >= reopenAtMs

    @Synchronized
    fun onFailure() {
        failures = (failures + 1).coerceAtMost(BACKOFF_MS.size)
        reopenAtMs = clockMs() + BACKOFF_MS[failures - 1]
    }

    @Synchronized
    fun onSuccess() {
        failures = 0
        reopenAtMs = 0L
    }

    private companion object {
        val BACKOFF_MS = longArrayOf(30_000L, 120_000L, 600_000L, 1_800_000L)
    }
}

private val quickJsCircuit = YoutubeQuickJsCircuit(SystemClock::elapsedRealtime)
private val quickJsRejectedConfigs: MutableSet<String> = ConcurrentHashMap.newKeySet()
private const val MAX_QUICKJS_REJECTED_CONFIGS = 64

private fun rememberQuickJsRejectedConfig(identity: String) {
    if (quickJsRejectedConfigs.size >= MAX_QUICKJS_REJECTED_CONFIGS) quickJsRejectedConfigs.clear()
    quickJsRejectedConfigs += identity
}

private class YoutubeCipherQuickJsRuntime private constructor(
    private val engine: QuickJsEngine,
    private val configIdentity: String
) : YoutubeCipherRuntime {
    @Volatile
    override var isDead: Boolean = false
        private set

    override suspend fun decodeSignature(value: String): String = evaluate("sig", value)

    override suspend fun transformN(value: String): String = evaluate("n", value)

    override suspend fun close() {
        isDead = true
        engine.close()
    }

    private suspend fun evaluate(kind: String, value: String): String {
        if (isDead || engine.isClosed) throw YoutubeRendererFailureException("Local decoder runtime unavailable")
        val output = try {
            engine.evaluate(
                "globalThis.__levyraDecode(${JSONObject.quote(kind)},${JSONObject.quote(value)})",
                "decode.js",
                EVALUATION_TIMEOUT_MS
            ).orEmpty()
        } catch (error: QuickJsException) {
            if (error.corruptsRuntime) isDead = true
            if (error.corruptsRuntime && error.kind != "closed") quickJsCircuit.onFailure()
            if (error.kind == "script") handOverToWebView("QuickJS script error")
            throw YoutubeRendererFailureException(error.message.orEmpty())
        }
        if (kind == "sig" && !YoutubePlayerJsSupport.isValidSignatureTransform(value, output)) {
            handOverToWebView("Invalid QuickJS signature result")
        }
        if (kind == "n" && !YoutubePlayerJsSupport.isValidNTransform(value, output)) {
            handOverToWebView("Invalid QuickJS n-transform result")
        }
        quickJsCircuit.onSuccess()
        return output
    }

    private fun handOverToWebView(reason: String): Nothing {
        isDead = true
        rememberQuickJsRejectedConfig(configIdentity)
        throw YoutubeRendererFailureException(reason)
    }

    companion object {
        private const val MEMORY_LIMIT_BYTES = 128L * 1024L * 1024L
        private const val STACK_LIMIT_BYTES = 8L * 1024L * 1024L
        private const val READY_TIMEOUT_MS = 6_000L
        private const val EVALUATION_TIMEOUT_MS = 2_500L

        suspend fun create(player: YoutubePlayerScript, config: YoutubePlayerCipherConfig): YoutubeCipherQuickJsRuntime {
            val modified = withContext(Dispatchers.Default) { YoutubePlayerJsSupport.injectExports(player.javascript, config) }
            val engine = QuickJsEngine.create(MEMORY_LIMIT_BYTES, STACK_LIMIT_BYTES, "levyra-cipher-js")
            try {
                engine.evaluate(PRELUDE, "prelude.js", READY_TIMEOUT_MS)
                engine.evaluate(modified, "player.js", READY_TIMEOUT_MS)
                val ready = engine.evaluate("globalThis.__levyraReadyState()", "ready.js", READY_TIMEOUT_MS).orEmpty()
                val (signatureAvailable, signatureValidated, nAvailable, nValidated) =
                    ready.split(',').map { it == "1" }.takeIf { it.size == 4 } ?: listOf(false, false, false, false)
                val strictSelfTest = config.origin == YoutubePlayerConfigOrigin.ANALYZED
                if (!signatureAvailable || !nAvailable || !nValidated || (strictSelfTest && !signatureValidated)) {
                    throw YoutubeAnalyzedConfigFailureException(
                        "Local decoder exports unavailable sig=$signatureAvailable sigValid=$signatureValidated n=$nAvailable nValid=$nValidated"
                    )
                }
                return YoutubeCipherQuickJsRuntime(engine, config.identity)
            } catch (error: Throwable) {
                engine.close()
                throw error
            }
        }

        private val PRELUDE = """
            var __levyraGlobal=globalThis;
            __levyraGlobal.window=__levyraGlobal;
            __levyraGlobal.self=__levyraGlobal;
            if(typeof __levyraGlobal.document==='undefined')__levyraGlobal.document={};
            if(typeof __levyraGlobal.navigator==='undefined')__levyraGlobal.navigator={userAgent:'Mozilla/5.0'};
            if(typeof __levyraGlobal.location==='undefined')__levyraGlobal.location={hash:'',host:'www.youtube.com',hostname:'www.youtube.com',href:'https://www.youtube.com/watch?v=levyra',origin:'https://www.youtube.com',pathname:'/watch',port:'',protocol:'https:',search:'?v=levyra'};
            if(typeof __levyraGlobal.XMLHttpRequest==='undefined'){__levyraGlobal.XMLHttpRequest=function(){};__levyraGlobal.XMLHttpRequest.prototype={};}
            __levyraGlobal.__levyraValidTransform=function(input,result){
              return typeof result==='string'&&result!==input&&result.length>=5&&/^[A-Za-z0-9_-]+${'$'}/.test(result);
            };
            __levyraGlobal.__levyraReadyState=function(){
              var sigAvailable=typeof __levyraGlobal.__levyraSig==='function';
              var nAvailable=typeof __levyraGlobal.__levyraN==='function';
              var sigValidated=false;
              var nValidated=false;
              if(sigAvailable){try{var sigProbe='abcdefghijklmnopqrstuvwxyz';sigValidated=__levyraGlobal.__levyraValidTransform(sigProbe,String(__levyraGlobal.__levyraSig(sigProbe)));}catch(error){sigValidated=false;}}
              if(nAvailable){try{var probe='KdrqFlzJXl9EcCwlmEy';nValidated=__levyraGlobal.__levyraValidTransform(probe,String(__levyraGlobal.__levyraN(probe)));}catch(error){nValidated=false;}}
              return [sigAvailable,sigValidated,nAvailable,nValidated].map(function(v){return v?'1':'0';}).join(',');
            };
            __levyraGlobal.__levyraDecode=function(kind,input){
              var fn=kind==='sig'?__levyraGlobal.__levyraSig:__levyraGlobal.__levyraN;
              if(typeof fn!=='function')throw new Error('decoder function unavailable: '+kind);
              var result=fn(input);
              if(result===null||result===undefined||String(result).length===0)throw new Error('empty decoder result: '+kind);
              result=String(result);
              if(kind==='n'&&!__levyraGlobal.__levyraValidTransform(input,result))throw new Error('invalid n-transform result');
              return result;
            };
        """.trimIndent()
    }
}

private class YoutubeCipherWebRuntime private constructor(
    private val webView: WebView,
    private val ready: CompletableDeferred<Unit>,
    private val strictSelfTest: Boolean
) : YoutubeCipherRuntime {
    private val waiters = ConcurrentHashMap<String, CompletableDeferred<String>>()
    private val closed = AtomicBoolean(false)

    @Volatile
    override var isDead: Boolean = false
        private set

    override suspend fun decodeSignature(value: String): String = evaluate("sig", value)

    override suspend fun transformN(value: String): String = evaluate("n", value)

    override suspend fun close() {
        if (!closed.compareAndSet(false, true)) return
        isDead = true
        val error = ParsingException("Local decoder runtime closed")
        waiters.values.forEach { it.completeExceptionally(error) }
        waiters.clear()
        withContext(NonCancellable + Dispatchers.Main.immediate) {
            runCatching {
                webView.removeJavascriptInterface(JS_INTERFACE)
                webView.stopLoading()
                webView.loadUrl("about:blank")
                webView.clearHistory()
                webView.removeAllViews()
                webView.destroy()
            }
        }
    }

    private suspend fun evaluate(kind: String, value: String): String {
        if (isDead || closed.get()) {
            throw YoutubeRendererFailureException("Local decoder runtime unavailable")
        }
        var requestId: String? = null
        try {
            withTimeout(READY_TIMEOUT_MS) { ready.await() }
            val id = UUID.randomUUID().toString()
            requestId = id
            val deferred = CompletableDeferred<String>()
            waiters[id] = deferred
            withContext(Dispatchers.Main.immediate) {
                if (isDead || closed.get()) {
                    throw YoutubeRendererFailureException("Local decoder renderer unavailable")
                }
                val script = "window.__levyraDecode(${JSONObject.quote(kind)},${JSONObject.quote(value)},${JSONObject.quote(id)});"
                webView.evaluateJavascript(script, null)
            }
            val output = withTimeout(EVALUATION_TIMEOUT_MS) { deferred.await() }
            if (kind == "sig" && !YoutubePlayerJsSupport.isValidSignatureTransform(value, output)) {
                isDead = true
                throw YoutubeAnalyzedConfigFailureException("Invalid local signature result")
            }
            if (kind == "n" && !YoutubePlayerJsSupport.isValidNTransform(value, output)) {
                isDead = true
                throw YoutubeAnalyzedConfigFailureException("Invalid local n-transform result")
            }
            return output
        } catch (error: Throwable) {
            if (error is TimeoutCancellationException && currentCoroutineContext().isActive) {
                isDead = true
                throw YoutubeRendererFailureException("Local decoder renderer evaluation timeout")
            }
            if (YoutubeCipherRuntimeFailurePolicy.marksRuntimeDead(error)) isDead = true
            throw error
        } finally {
            requestId?.let { waiters.remove(it) }
        }
    }

    private fun complete(requestId: String, result: String) {
        waiters[requestId]?.complete(result)
    }

    private fun fail(requestId: String, message: String) {
        waiters[requestId]?.completeExceptionally(YoutubeAnalyzedConfigFailureException(message))
    }

    private fun rendererGone(message: String) {
        isDead = true
        val error = YoutubeRendererFailureException(message)
        if (!ready.isCompleted) ready.completeExceptionally(error)
        waiters.values.forEach { it.completeExceptionally(error) }
        waiters.clear()
    }

    private class Bridge(private val runtime: YoutubeCipherWebRuntime) {
        @JavascriptInterface
        fun onReady(
            signatureAvailable: Boolean,
            signatureValidated: Boolean,
            nAvailable: Boolean,
            nValidated: Boolean
        ) {
            if (!signatureAvailable || !nAvailable || !nValidated || (runtime.strictSelfTest && !signatureValidated)) {
                runtime.ready.completeExceptionally(
                    YoutubeAnalyzedConfigFailureException(
                        "Local decoder exports unavailable sig=$signatureAvailable sigValid=$signatureValidated n=$nAvailable nValid=$nValidated"
                    )
                )
                return
            }
            runtime.ready.complete(Unit)
        }

        @JavascriptInterface
        fun onResult(requestId: String, result: String) {
            runtime.complete(requestId, result)
        }

        @JavascriptInterface
        fun onError(requestId: String, error: String) {
            runtime.fail(requestId, error)
        }

        @JavascriptInterface
        fun onLoadError(error: String) {
            runtime.rendererGone("Local player JS load failed: $error")
        }
    }

    companion object {
        private const val JS_INTERFACE = "LevyraDecoderBridge"
        private const val READY_TIMEOUT_MS = 6_000L
        private const val EVALUATION_TIMEOUT_MS = 2_500L

        suspend fun create(
            context: Context,
            player: YoutubePlayerScript,
            config: YoutubePlayerCipherConfig
        ): YoutubeCipherWebRuntime {
            val directory = withContext(Dispatchers.IO) {
                val modified = YoutubePlayerJsSupport.injectExports(player.javascript, config)
                val dir = File(context.cacheDir, "youtube_local_decoder").apply { mkdirs() }
                YoutubePlayerConfigStore.writeAtomic(File(dir, "player.js"), modified)
                dir
            }
            YoutubeWebViewStartup.await(context)
            val runtime = withContext(Dispatchers.Main.immediate) {
                val webView = WebView(context)
                val ready = CompletableDeferred<Unit>()
                val created = YoutubeCipherWebRuntime(
                    webView,
                    ready,
                    strictSelfTest = config.origin == YoutubePlayerConfigOrigin.ANALYZED
                )
                val bridge = Bridge(created)
                webView.settings.javaScriptEnabled = true
                webView.settings.allowFileAccess = true
                webView.settings.allowContentAccess = false
                webView.settings.javaScriptCanOpenWindowsAutomatically = false
                webView.settings.setSupportMultipleWindows(false)
                @Suppress("DEPRECATION")
                run { webView.settings.allowFileAccessFromFileURLs = true }
                webView.settings.blockNetworkLoads = true
                webView.settings.domStorageEnabled = false
                webView.addJavascriptInterface(bridge, JS_INTERFACE)
                webView.webChromeClient = WebChromeClient()
                webView.webViewClient = object : WebViewClient() {
                    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                        created.rendererGone("Local decoder render process gone")
                        return true
                    }
                }
                webView.loadDataWithBaseURL(
                    "file://${directory.absolutePath}/",
                    HTML,
                    "text/html",
                    StandardCharsets.UTF_8.name(),
                    null
                )
                created
            }
            try {
                withTimeout(READY_TIMEOUT_MS) { runtime.ready.await() }
                return runtime
            } catch (error: Throwable) {
                runtime.close()
                if (error is TimeoutCancellationException && currentCoroutineContext().isActive) {
                    throw YoutubeRendererFailureException("Local decoder renderer ready timeout")
                }
                throw error
            }
        }

        private val HTML = """
            <!doctype html><html><head><meta charset="utf-8"><script>
            window.__levyraValidTransform=function(input,result){
              return typeof result==='string'&&result!==input&&result.length>=5&&/^[A-Za-z0-9_-]+$/.test(result);
            };
            window.__levyraValidN=window.__levyraValidTransform;
            window.__levyraReady=function(){
              var sigAvailable=typeof window.__levyraSig==='function';
              var nAvailable=typeof window.__levyraN==='function';
              var sigValidated=false;
              var nValidated=false;
              if(sigAvailable){
                try{
                  var sigProbe='abcdefghijklmnopqrstuvwxyz';
                  sigValidated=window.__levyraValidTransform(sigProbe,String(window.__levyraSig(sigProbe)));
                }catch(error){sigValidated=false;}
              }
              if(nAvailable){
                try{
                  var probe='KdrqFlzJXl9EcCwlmEy';
                  nValidated=window.__levyraValidN(probe,String(window.__levyraN(probe)));
                }catch(error){nValidated=false;}
              }
              LevyraDecoderBridge.onReady(sigAvailable,sigValidated,nAvailable,nValidated);
            };
            window.__levyraDecode=function(kind,input,id){
              try{
                var fn=kind==='sig'?window.__levyraSig:window.__levyraN;
                if(typeof fn!=='function'){LevyraDecoderBridge.onError(id,'decoder function unavailable: '+kind);return;}
                var result=fn(input);
                if(result===null||result===undefined||String(result).length===0){LevyraDecoderBridge.onError(id,'empty decoder result: '+kind);return;}
                result=String(result);
                if(kind==='n'&&!window.__levyraValidN(input,result)){LevyraDecoderBridge.onError(id,'invalid n-transform result');return;}
                LevyraDecoderBridge.onResult(id,result);
              }catch(error){LevyraDecoderBridge.onError(id,String(error&&error.stack?error.stack:error));}
            };
            </script><script src="player.js" onload="window.__levyraReady()" onerror="LevyraDecoderBridge.onLoadError('player.js')"></script></head><body></body></html>
        """.trimIndent()
    }
}

private class BoundedDecodeCache(private val maxEntries: Int) {
    private val values = object : LinkedHashMap<String, YoutubeCachedDecode>(maxEntries, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, YoutubeCachedDecode>?): Boolean {
            return size > maxEntries
        }
    }

    @Synchronized
    fun get(key: String): YoutubeCachedDecode? = values[key]

    @Synchronized
    fun put(key: String, value: YoutubeCachedDecode) {
        values[key] = value
    }

    @Synchronized
    fun findProvenanceByConfigIdentity(identity: String): YoutubeDecoderProvenance? =
        values.values
            .asSequence()
            .map { it.provenance }
            .filter { it.configIdentity == identity }
            .maxByOrNull { it.decodedAtMs }

    @Synchronized
    fun removeByConfigIdentity(identity: String) {
        val iterator = values.entries.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().value.provenance.configIdentity == identity) iterator.remove()
        }
    }

    @Synchronized
    fun clear() {
        values.clear()
    }
}

private fun sha256(value: String): String {
    return MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(StandardCharsets.UTF_8))
        .joinToString("") { byte -> "%02x".format(byte) }
}

private data class YoutubeHttpTextResponse(
    val code: Int,
    val body: String,
    val etag: String
)

private suspend fun OkHttpClient.awaitText(request: Request, maxBytes: Int): YoutubeHttpTextResponse {
    return suspendCancellableCoroutine { continuation ->
        val call = newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) runCatching { continuation.resumeWithException(e) }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    if (!continuation.isActive) return
                    runCatching {
                        val body = response.body
                        val declaredLength = body.contentLength()
                        if (declaredLength > maxBytes) {
                            throw IOException("Response exceeded $maxBytes bytes")
                        }
                        val bytes = body.bytes()
                        if (bytes.size > maxBytes) {
                            throw IOException("Response exceeded $maxBytes bytes")
                        }
                        YoutubeHttpTextResponse(
                            code = response.code,
                            body = String(bytes, StandardCharsets.UTF_8),
                            etag = response.header("ETag").orEmpty()
                        )
                    }.onSuccess { result ->
                        if (continuation.isActive) runCatching { continuation.resume(result) }
                    }.onFailure { error ->
                        if (continuation.isActive) runCatching { continuation.resumeWithException(error) }
                    }
                }
            }
        })
    }
}

private class PlayerAnalysisMemo<T> {
    private val entries = object : LinkedHashMap<String, Any?>(PLAYER_ANALYSIS_MEMO_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Any?>): Boolean = size > PLAYER_ANALYSIS_MEMO_SIZE
    }

    @Suppress("UNCHECKED_CAST")
    fun getOrPut(key: String, compute: () -> T): T {
        synchronized(entries) {
            if (entries.containsKey(key)) return entries[key] as T
        }
        val value = compute()
        synchronized(entries) { entries[key] = value }
        return value
    }
}

private const val PLAYER_ANALYSIS_MEMO_SIZE = 4

package com.luc4n3x.levyra.extraction.youtube

import com.dokar.quickjs.QuickJs
import com.dokar.quickjs.QuickJsException
import com.dokar.quickjs.QuickJsInterruptedException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import java.util.concurrent.atomic.AtomicBoolean

enum class YoutubeChallengeFailure {
    ANALYSIS, RUNTIME, TIMEOUT, MEMORY_LIMIT, INVALID_RESULT, STALE_CONFIGURATION,
    NETWORK, ACCESS_RESTRICTION, UNAVAILABLE
}

class YoutubeChallengeException(
    val failure: YoutubeChallengeFailure,
    cause: Throwable? = null,
    val stage: String = "decode",
    val allocatedBytes: Long = 0L
) : Exception("YouTube challenge: $failure stage=$stage allocatedBytes=$allocatedBytes", cause)

data class YoutubeChallengeBatch(
    val signatures: Map<String, String>,
    val nParameters: Map<String, String>
)

class YoutubeChallengeRuntime private constructor(private val js: QuickJs) : AutoCloseable {
    private val mutex = Mutex()
    private val closed = AtomicBoolean(false)
    private val cache = object : LinkedHashMap<Pair<String, String>, String>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<String, String>, String>?): Boolean = size > 256
    }

    val isDead: Boolean get() = closed.get()
    val memoryUsedBytes: Long get() = if (isDead) 0L else js.memoryUsage.memoryUsedSize

    suspend fun decodeBatch(signatures: List<String>, nParameters: List<String>): YoutubeChallengeBatch {
        require(signatures.size + nParameters.size <= MAX_BATCH)
        require((signatures + nParameters).all { it.length in 1..MAX_INPUT })
        return withContext(Dispatchers.Default) {
            mutex.withLock {
                currentCoroutineContext().ensureActive()
                if (isDead) throw YoutubeChallengeException(YoutubeChallengeFailure.UNAVAILABLE)
                val signatureInputs = signatures.distinct()
                val nInputs = nParameters.distinct()
                val missingSignatures = signatureInputs.filter { cache["sig" to it] == null }
                val missingNs = nInputs.filter { cache["n" to it] == null }
                if (missingSignatures.isNotEmpty() || missingNs.isNotEmpty()) {
                    try {
                        val requests = buildJsonArray {
                            missingSignatures.forEach { add(buildJsonArray { add("sig"); add(it) }) }
                            missingNs.forEach { add(buildJsonArray { add("n"); add(it) }) }
                        }
                        val raw = js.evaluate<String>("""
                            JSON.stringify($requests.map(function(r){
                              var v=__levyraSolvers[r[0]](r[1]);
                              if(typeof v!=='string'||!v.length||v.length>4096||v===r[1]||v.indexOf('enhanced_except_')===0)
                                throw Error('LEVYRA_INVALID_RESULT');
                              return [r[0],r[1],v];
                            }))
                        """.trimIndent(), "challenge-batch.js")
                        currentCoroutineContext().ensureActive()
                        val outputs = Json.parseToJsonElement(raw).jsonArray
                        val parsed = outputs.map { item ->
                            val row = item.jsonArray
                            val kind = row[0].jsonPrimitive.content
                            val input = row[1].jsonPrimitive.content
                            val output = row[2].jsonPrimitive.content
                            if (!validResult(kind, input, output)) throw YoutubeChallengeException(YoutubeChallengeFailure.INVALID_RESULT)
                            (kind to input) to output
                        }
                        parsed.forEach { (key, output) -> cache[key] = output }
                    } catch (error: CancellationException) {
                        close()
                        throw error
                    } catch (error: Exception) {
                        close()
                        throw classify(error, YoutubeChallengeFailure.RUNTIME)
                    }
                }
                YoutubeChallengeBatch(
                    signatureInputs.associateWith { cache.getValue("sig" to it) },
                    nInputs.associateWith { cache.getValue("n" to it) }
                )
            }
        }
    }

    override fun close() {
        if (closed.compareAndSet(false, true)) js.close()
    }

    companion object {
        const val DYNAMIC_SIGNATURE = "__levyraDynamicSig(INPUT)"
        const val DYNAMIC_N = "__levyraDynamicN(INPUT)"
        const val MEMORY_LIMIT_BYTES = 64L * 1024 * 1024
        private const val MAX_BATCH = 64
        private const val MAX_INPUT = 2048
        private val safeN = Regex("^[A-Za-z0-9_-]{5,4096}$")
        private val bundle: String by lazy {
            requireNotNull(YoutubeChallengeRuntime::class.java.getResourceAsStream("/youtube-ejs/solver.js"))
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
        }

        suspend fun create(
            source: String,
            signatureExpression: String? = null,
            nExpression: String? = null,
            timeoutMillis: Long = 1500,
            memoryLimitBytes: Long = MEMORY_LIMIT_BYTES
        ): YoutubeChallengeRuntime {
            var allocated: QuickJs? = null
            return try {
                withContext(Dispatchers.Default) {
                    require(source.length in 1..YoutubePlayerAnalyzer.MAX_SOURCE_LENGTH)
                    require(timeoutMillis in 1..5000 && memoryLimitBytes in (4L * 1024 * 1024)..MEMORY_LIMIT_BYTES)
                    val program = YoutubePlayerProgramPreparer.prepare(source)
                    val js = try { QuickJs.create(Dispatchers.Default) }
                    catch (error: LinkageError) { throw YoutubeChallengeException(YoutubeChallengeFailure.UNAVAILABLE, error) }
                    allocated = js
                    var stage = "bundle"
                    try {
                        js.memoryLimit = memoryLimitBytes
                        js.maxStackSize = 512 * 1024L
                        js.evaluationTimeoutMillis = 5000
                        val dynamic = signatureExpression == null || nExpression == null || signatureExpression == DYNAMIC_SIGNATURE
                        val exports = if (dynamic) {
                            js.evaluate<Unit>("globalThis.structuredClone=function(v){return JSON.parse(JSON.stringify(v));};\n$bundle\nvoid 0;", "ejs.js")
                            stage = "discover"
                            val result = js.evaluate<String>("LevyraEjs.exportsFor(${JsonPrimitive(program.discoverySource)})", "discover-player.js")
                            js.evaluate<Unit>("LevyraEjs=undefined;", "release-parser.js")
                            js.gc()
                            result
                        } else {
                            "_result.sig=function(INPUT){return $signatureExpression;};_result.n=function(INPUT){return $nExpression;};"
                        }
                        stage = "initialize"
                        js.evaluate<Unit>(SETUP + program.export(exports) + ";void 0;", "prepared-player.js")
                        js.evaluate<Unit>("if(typeof __levyraSolvers.sig!=='function'||typeof __levyraSolvers.n!=='function')throw Error('Missing solvers');", "check-exports.js")
                        js.evaluationTimeoutMillis = timeoutMillis
                        js.gc()
                        currentCoroutineContext().ensureActive()
                        YoutubeChallengeRuntime(js)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        val allocatedBytes = js.memoryUsage.mallocSize
                        val classified = classify(error, if (stage == "initialize") YoutubeChallengeFailure.RUNTIME else YoutubeChallengeFailure.ANALYSIS)
                        throw YoutubeChallengeException(classified.failure, error, stage, allocatedBytes)
                    }
                }
            } catch (error: Throwable) {
                allocated?.close()
                throw error
            }
        }

        private fun validResult(kind: String, input: String, output: String): Boolean =
            output.isNotBlank() && output != input && output.length <= 4096 &&
                !output.startsWith("enhanced_except_") && (kind == "sig" || safeN.matches(output))

        private const val SETUP = "var __levyraSolvers={},_result=__levyraSolvers;" +
            "var window=globalThis,self=globalThis,document=Object.create(null),navigator=Object.create(null);" +
            "var XMLHttpRequest={prototype:{}};var location={hash:'',host:'www.youtube.com',hostname:'www.youtube.com'," +
            "href:'https://www.youtube.com/watch?v=levyra',origin:'https://www.youtube.com',pathname:'/watch'," +
            "port:'',protocol:'https:',search:'?v=levyra',username:'',password:''};window.location=location;"

        private fun classify(error: Exception, fallback: YoutubeChallengeFailure): YoutubeChallengeException {
            if (error is YoutubeChallengeException) return error
            val failure = when {
                error is QuickJsInterruptedException -> YoutubeChallengeFailure.TIMEOUT
                error is QuickJsException && error.message.orEmpty().startsWith("SyntaxError:") -> YoutubeChallengeFailure.ANALYSIS
                error is QuickJsException && error.message.orEmpty().contains("out of memory", true) -> YoutubeChallengeFailure.MEMORY_LIMIT
                error.message.orEmpty().contains("LEVYRA_INVALID_RESULT") -> YoutubeChallengeFailure.INVALID_RESULT
                else -> fallback
            }
            return YoutubeChallengeException(failure, error)
        }
    }
}

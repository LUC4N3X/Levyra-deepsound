package com.luc4n3x.levyra.data

import com.luc4n3x.levyra.extraction.youtube.YoutubePlayerAnalysis
import com.luc4n3x.levyra.extraction.youtube.YoutubePlayerAnalyzer
import com.luc4n3x.levyra.js.QuickJsEngine
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.exceptions.ParsingException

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

internal class YoutubeAnalyzedConfigFailureException(message: String) : ParsingException(message)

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

    fun isValidPlayerJs(value: String): Boolean {
        return value.length >= 100_000 && value.contains("_yt_player") && value.contains("})(_yt_player);")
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

internal object YoutubeCipherEngine {
    private const val MEMORY_LIMIT_BYTES = 128L * 1024L * 1024L
    private const val STACK_LIMIT_BYTES = 8L * 1024L * 1024L
    private const val READY_TIMEOUT_MS = 6_000L
    private const val EVALUATION_TIMEOUT_MS = 2_500L

    suspend fun open(script: String, requireValidSignature: Boolean): QuickJsEngine {
        val engine = QuickJsEngine.create(MEMORY_LIMIT_BYTES, STACK_LIMIT_BYTES, "levyra-cipher-js")
        try {
            engine.evaluate(PRELUDE, "prelude.js", READY_TIMEOUT_MS)
            engine.evaluate(script, "player.js", READY_TIMEOUT_MS)
            val ready = engine.evaluate("globalThis.__levyraReadyState()", "ready.js", READY_TIMEOUT_MS).orEmpty()
            val (signatureAvailable, signatureValidated, nAvailable, nValidated) =
                ready.split(',').map { it == "1" }.takeIf { it.size == 4 } ?: listOf(false, false, false, false)
            if (!signatureAvailable || !nAvailable || !nValidated || (requireValidSignature && !signatureValidated)) {
                throw YoutubeAnalyzedConfigFailureException(
                    "Local decoder exports unavailable sig=$signatureAvailable sigValid=$signatureValidated n=$nAvailable nValid=$nValidated"
                )
            }
            return engine
        } catch (error: Throwable) {
            engine.close()
            throw error
        }
    }

    suspend fun decode(engine: QuickJsEngine, kind: String, value: String): String =
        engine.evaluate(
            "globalThis.__levyraDecode(${JSONObject.quote(kind)},${JSONObject.quote(value)})",
            "decode.js",
            EVALUATION_TIMEOUT_MS
        ).orEmpty()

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

package com.luc4n3x.levyra.feature.scrobbling

import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory
import com.luc4n3x.levyra.data.security.AndroidKeystoreCredentialStore
import com.luc4n3x.levyra.domain.Track
import java.io.IOException
import java.math.BigInteger
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import okhttp3.ResponseBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber

data class ScrobbleListen(val track: Track, val startedAtMs: Long, val listenedMs: Long)

interface ScrobbleProvider {
    val id: String
    fun isConfigured(): Boolean
    suspend fun nowPlaying(listen: ScrobbleListen)
    suspend fun scrobble(listen: ScrobbleListen)
    fun clear()
}

class LastFmScrobbleProvider(private val credentials: AndroidKeystoreCredentialStore) : QueuedScrobbleProvider {
    override val id = "lastfm"
    override val maxBatchSize = LAST_FM_MAX_BATCH
    override val maxListenAgeMs = LAST_FM_MAX_LISTEN_AGE_MS

    override fun accountKey(): String? = if (isConfigured()) credentials.read(KEY_SESSION)?.let(::sessionAccountKey) else null

    private fun sessionAccountKey(session: String): String =
        scrobbleAccountKey(id, credentials.read(KEY_ACCOUNT)?.takeIf(String::isNotBlank) ?: session)

    override fun isConfigured(): Boolean = credentials.read(LAST_FM_API_SLOT) != null &&
        credentials.read(LAST_FM_SECRET_SLOT) != null && credentials.read(KEY_SESSION) != null

    fun saveApiCredentials(apiKey: String, sharedSecret: String) {
        credentials.write(LAST_FM_API_SLOT, apiKey.trim())
        credentials.write(LAST_FM_SECRET_SLOT, sharedSecret.trim())
        credentials.clear(KEY_SESSION, KEY_ACCOUNT, KEY_PENDING_TOKEN)
    }

    fun accountName(): String? = if (isConfigured()) credentials.read(KEY_ACCOUNT).orEmpty() else null

    fun pendingToken(): String? = credentials.read(KEY_PENDING_TOKEN)

    fun authorizationUrl(token: String): String? = credentials.read(LAST_FM_API_SLOT)?.let { apiCredential ->
        "https://www.last.fm/api/auth/".toHttpUrl().newBuilder()
            .addQueryParameter("api_key", apiCredential)
            .addQueryParameter("token", token)
            .build()
            .toString()
    }

    suspend fun requestToken(): String? = call("auth.getToken", emptyMap())?.optString("token")
        ?.takeIf(String::isNotBlank)
        ?.also { credentials.write(KEY_PENDING_TOKEN, it) }

    suspend fun completeAuthorization(token: String): String? {
        val session = call("auth.getSession", mapOf("token" to token))?.optJSONObject("session") ?: return null
        val sessionKey = session.optString("key")
        if (sessionKey.isBlank()) return null
        val account = session.optString("name").trim()
        credentials.write(KEY_SESSION, sessionKey)
        credentials.write(KEY_ACCOUNT, account)
        credentials.clear(KEY_PENDING_TOKEN)
        return account
    }

    suspend fun chartPlaylists(user: String): List<LastFmPlaylist> = coroutineScope {
        lastFmChartRequests.map { request ->
            async {
                call(request.method, request.parameters(user), MAX_LIBRARY_RESPONSE_BYTES)
                    ?.let { LastFmJson.tracks(it, request.container) }
                    ?.takeIf(List<ListenBrainzTrack>::isNotEmpty)
                    ?.let { LastFmPlaylist(id = request.kind.name, kind = request.kind, tracks = it) }
            }
        }.awaitAll().filterNotNull()
    }

    suspend fun resolvedAccountName(): String? {
        if (!isConfigured()) return null
        credentials.read(KEY_ACCOUNT)?.let { return it }
        val session = credentials.read(KEY_SESSION)
        val name = call("user.getInfo", emptyMap())?.let(LastFmJson::userName).orEmpty()
        if (name.isBlank() || credentials.read(KEY_SESSION) != session) return null
        credentials.write(KEY_ACCOUNT, name)
        return name
    }

    override suspend fun nowPlaying(listen: ScrobbleListen) {
        submit("track.updateNowPlaying", listen, emptyMap())
    }

    override suspend fun submitBatch(accountKey: String, listens: List<ScrobbleListen>): ScrobbleBatchResult = withContext(Dispatchers.IO) {
        val session = credentials.read(KEY_SESSION)
        if (session == null || sessionAccountKey(session) != accountKey) return@withContext ScrobbleBatchResult.Unauthorized
        val request = signedRequest("track.scrobble", lastFmBatchParameters(listens), session) ?: return@withContext ScrobbleBatchResult.Unauthorized
        try {
            val reply = execute(request, MAX_LIBRARY_RESPONSE_BYTES)
            val result = lastFmBatchResult(reply.httpCode, reply.errorCode, reply.root?.has("scrobbles") == true)
            if (reply.errorCode == 9 && credentials.read(KEY_SESSION) == session) credentials.clear(KEY_SESSION)
            result
        } catch (error: CancellationException) {
            throw error
        } catch (_: IOException) {
            ScrobbleBatchResult.RetryLater()
        } catch (error: Throwable) {
            Timber.w("Last.fm batch scrobble failed: %s", error.javaClass.simpleName)
            ScrobbleBatchResult.RetryLater()
        }
    }

    override fun clear() = credentials.clear(LAST_FM_API_SLOT, LAST_FM_SECRET_SLOT, KEY_SESSION, KEY_ACCOUNT, KEY_PENDING_TOKEN)

    private suspend fun submit(method: String, listen: ScrobbleListen, extra: Map<String, String>) {
        if (!isConfigured()) return
        call(method, trackParameters(listen) + extra)
    }

    private suspend fun call(
        method: String,
        parameters: Map<String, String>,
        maxResponseBytes: Long = MAX_SCROBBLE_RESPONSE_BYTES
    ): JSONObject? = withContext(Dispatchers.IO) { callOnIo(method, parameters, maxResponseBytes) }

    private suspend fun callOnIo(method: String, parameters: Map<String, String>, maxResponseBytes: Long): JSONObject? {
        val request = signedRequest(method, parameters) ?: return null
        try {
            repeat(2) { attempt ->
                val reply = execute(request, maxResponseBytes)
                val root = reply.root ?: return null
                val errorCode = reply.errorCode ?: 0
                if (errorCode == 9) {
                    credentials.clear(KEY_SESSION)
                    return null
                }
                if (reply.httpCode in 200..299 && errorCode == 0) return root
                if (attempt == 1 || errorCode !in TRANSIENT_CODES) return null
                delay(400L)
            }
            return null
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            return null
        }
    }

    private class LastFmReply(val httpCode: Int, val root: JSONObject?) {
        val errorCode: Int? get() = root?.optInt("error", 0)
    }

    private fun execute(request: Request, maxResponseBytes: Long): LastFmReply =
        LevyraHttpClientFactory.externalIntegrations().newCall(request).execute().use { response ->
            LastFmReply(response.code, response.body.jsonPayload(maxResponseBytes)?.let(::JSONObject))
        }

    private fun signedRequest(method: String, parameters: Map<String, String>, session: String? = credentials.read(KEY_SESSION)): Request? {
        val apiCredential = credentials.read(LAST_FM_API_SLOT) ?: return null
        val signingCredential = credentials.read(LAST_FM_SECRET_SLOT) ?: return null
        val sessionParameters = if (method == "auth.getToken" || method == "auth.getSession" || session == null) {
            emptyMap()
        } else {
            mapOf("sk" to session.orEmpty())
        }
        val signed = (parameters + mapOf("method" to method, "api_key" to apiCredential) + sessionParameters).toSortedMap()
        val signature = md5(signed.entries.joinToString("") { it.key + it.value } + signingCredential)
        val body = FormBody.Builder().apply {
            signed.forEach { (key, value) -> add(key, value) }
            add("api_sig", signature)
            add("format", "json")
        }.build()
        return Request.Builder().url(LAST_FM_URL).post(body).build()
    }

    private fun trackParameters(listen: ScrobbleListen): Map<String, String> = buildMap {
        put("track", listen.track.title)
        put("artist", listen.track.artist)
        listen.track.album.takeIf(String::isNotBlank)?.let { put("album", it) }
        listen.track.durationMs.takeIf { it > 0 }?.let { put("duration", (it / 1000L).toString()) }
    }

    private fun md5(value: String): String = BigInteger(1, MessageDigest.getInstance("MD5").digest(value.toByteArray())).toString(16).padStart(32, '0')

    private companion object {
        const val LAST_FM_URL = "https://ws.audioscrobbler.com/2.0/"
        const val LAST_FM_API_SLOT = "lastfm_api_key"
        const val LAST_FM_SECRET_SLOT = "lastfm_shared_secret"
        const val KEY_SESSION = "lastfm_session"
        const val KEY_ACCOUNT = "lastfm_account"
        const val KEY_PENDING_TOKEN = "lastfm_pending_token"
        val TRANSIENT_CODES = setOf(11, 16, 29)
    }
}

class ListenBrainzScrobbleProvider(private val credentials: AndroidKeystoreCredentialStore) : QueuedScrobbleProvider {
    override val id = "listenbrainz"
    override val maxBatchSize = LISTEN_BRAINZ_MAX_BATCH
    override val maxListenAgeMs: Long? = null

    override fun accountKey(): String? = credentials.read(LISTEN_BRAINZ_CREDENTIAL_SLOT)?.let { scrobbleAccountKey(id, it) }

    override fun isConfigured(): Boolean = credentials.read(LISTEN_BRAINZ_CREDENTIAL_SLOT) != null

    fun token(): String? = credentials.read(LISTEN_BRAINZ_CREDENTIAL_SLOT)

    suspend fun saveToken(token: String): Boolean = withContext(Dispatchers.IO) {
        val clean = token.trim()
        if (clean.isBlank()) return@withContext false
        val request = Request.Builder().url("https://api.listenbrainz.org/1/validate-token")
            .header("Authorization", "Token $clean").build()
        try {
            LevyraHttpClientFactory.externalIntegrations().newCall(request).execute().use { response ->
                val payload = if (response.isSuccessful) response.body.jsonPayload() else null
                val valid = payload != null && JSONObject(payload).optBoolean("valid")
                if (valid) credentials.write(LISTEN_BRAINZ_CREDENTIAL_SLOT, clean)
                valid
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
            false
        }
    }

    override suspend fun nowPlaying(listen: ScrobbleListen) = submit("playing_now", listen)

    override suspend fun submitBatch(accountKey: String, listens: List<ScrobbleListen>): ScrobbleBatchResult = withContext(Dispatchers.IO) {
        val credentialValue = credentials.read(LISTEN_BRAINZ_CREDENTIAL_SLOT)
        if (credentialValue == null || scrobbleAccountKey(id, credentialValue) != accountKey) return@withContext ScrobbleBatchResult.Unauthorized
        val payload = listenBrainzPayload(if (listens.size == 1) "single" else "import", listens)
        val request = Request.Builder().url(LISTEN_BRAINZ_SUBMIT_URL)
            .header("Authorization", "Token $credentialValue")
            .post(payload.toString().toRequestBody(JSON)).build()
        try {
            LevyraHttpClientFactory.externalIntegrations().newCall(request).execute().use { response ->
                listenBrainzBatchResult(response.code, response.header("X-RateLimit-Reset-In")?.toLongOrNull())
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: IOException) {
            ScrobbleBatchResult.RetryLater()
        } catch (error: Throwable) {
            Timber.w("ListenBrainz batch submit failed: %s", error.javaClass.simpleName)
            ScrobbleBatchResult.RetryLater()
        }
    }

    override fun clear() = credentials.clear(LISTEN_BRAINZ_CREDENTIAL_SLOT)

    private suspend fun submit(type: String, listen: ScrobbleListen): Unit = withContext(Dispatchers.IO) {
        val credentialValue = credentials.read(LISTEN_BRAINZ_CREDENTIAL_SLOT) ?: return@withContext
        val payload = listenBrainzPayload(type, listOf(listen))
        val request = Request.Builder().url(LISTEN_BRAINZ_SUBMIT_URL)
            .header("Authorization", "Token $credentialValue")
            .post(payload.toString().toRequestBody(JSON)).build()
        try {
            LevyraHttpClientFactory.externalIntegrations().newCall(request).execute().close()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Throwable) {
        }
    }

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
        const val LISTEN_BRAINZ_CREDENTIAL_SLOT = "listenbrainz_token"
        const val LISTEN_BRAINZ_SUBMIT_URL = "https://api.listenbrainz.org/1/submit-listens"
    }
}

class ScrobblingCoordinator(
    private val providers: List<ScrobbleProvider>,
    private val queue: OfflineScrobbleQueue? = null,
    private val scheduleRetry: () -> Unit = {}
) {
    private val submitted = LinkedHashSet<String>()

    suspend fun nowPlaying(track: Track, startedAtMs: Long) {
        val listen = ScrobbleListen(track, startedAtMs, 0L)
        configuredProviders().forEach { provider ->
            isolate(provider) { provider.nowPlaying(listen) }
        }
    }

    suspend fun scrobble(track: Track, startedAtMs: Long, listenedMs: Long) {
        if (!reachedThreshold(track, listenedMs)) return
        if (submit(track, startedAtMs, listenedMs, includeDirect = true)) {
            scheduleRetry()
            drainQueue()
        }
    }

    fun scrobbleBlocking(track: Track, startedAtMs: Long, listenedMs: Long) {
        if (queue == null || !reachedThreshold(track, listenedMs)) return
        val queued = try {
            runBlocking { withTimeout(BLOCKING_ENQUEUE_TIMEOUT_MS) { submit(track, startedAtMs, listenedMs, includeDirect = false) } }
        } catch (error: Throwable) {
            Timber.w("Scrobble enqueue on close failed: %s", error.javaClass.simpleName)
            true
        }
        if (queued) scheduleRetry()
    }

    private fun reachedThreshold(track: Track, listenedMs: Long): Boolean {
        val threshold = scrobbleThresholdMs(track.durationMs) ?: return false
        return listenedMs >= threshold
    }

    private suspend fun submit(track: Track, startedAtMs: Long, listenedMs: Long, includeDirect: Boolean): Boolean {
        var queued = false
        configuredProviders().forEach { provider ->
            val queuedProvider = provider.takeIf { queue != null } as? QueuedScrobbleProvider
            if (queuedProvider == null && !includeDirect) return@forEach
            val key = "${provider.id}:${track.id}:${startedAtMs}"
            if (!markSubmitted(key)) return@forEach
            var delivered = false
            try {
                delivered = isolate(provider) {
                    if (queuedProvider != null && queue != null) {
                        if (queue.enqueue(queuedProvider, track, startedAtMs, listenedMs)) queued = true
                    } else {
                        provider.scrobble(ScrobbleListen(track, startedAtMs, listenedMs))
                    }
                }
            } finally {
                if (!delivered) releaseSubmitted(key)
            }
        }
        return queued
    }

    suspend fun resumePending() {
        val pending = queue ?: return
        val hasPending = try {
            pending.hasPending()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "Scrobble queue check failed")
            false
        }
        if (hasPending) drainQueue()
    }

    suspend fun forget(providerId: String) {
        synchronized(submitted) { submitted.removeAll { it.startsWith("$providerId:") } }
        try {
            queue?.forget(providerId)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "Scrobble queue cleanup failed for %s", providerId)
        }
    }

    private suspend fun drainQueue() {
        val pending = queue ?: return
        val outcome = try {
            pending.drain(respectBackoff = true)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "Scrobble queue drain failed")
            ScrobbleDrainOutcome.RetryLater
        }
        if (outcome == ScrobbleDrainOutcome.RetryLater) scheduleRetry()
    }

    private fun configuredProviders(): List<ScrobbleProvider> = providers.filter { provider ->
        try {
            provider.isConfigured()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "Scrobble provider %s configuration check failed", provider.id)
            false
        }
    }

    private suspend fun isolate(provider: ScrobbleProvider, block: suspend () -> Unit): Boolean {
        return try {
            block()
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Timber.w(error, "Scrobble provider %s failed", provider.id)
            false
        }
    }

    private fun releaseSubmitted(key: String) {
        synchronized(submitted) { submitted.remove(key) }
    }

    private fun markSubmitted(key: String): Boolean = synchronized(submitted) {
        if (!submitted.add(key)) return@synchronized false
        while (submitted.size > MAX_SUBMITTED_LISTENS) {
            val oldest = submitted.iterator()
            if (oldest.hasNext()) {
                oldest.next()
                oldest.remove()
            }
        }
        true
    }

    private companion object {
        const val MAX_SUBMITTED_LISTENS = 512
        const val BLOCKING_ENQUEUE_TIMEOUT_MS = 1_500L
    }
}

internal const val MAX_SCROBBLE_RESPONSE_BYTES = 64L * 1024L
internal const val MAX_LIBRARY_RESPONSE_BYTES = 2L * 1024L * 1024L

internal fun ResponseBody.jsonPayload(maxBytes: Long = MAX_SCROBBLE_RESPONSE_BYTES): String? {
    if (!contentType()?.subtype.orEmpty().endsWith("json", ignoreCase = true)) return null
    if (contentLength() > maxBytes) return null
    val payload = source()
    payload.request(maxBytes + 1L)
    if (payload.buffer.size > maxBytes) return null
    return payload.buffer.readUtf8()
}

internal fun scrobbleThresholdMs(durationMs: Long): Long? = durationMs.takeIf { it >= 30_000L }?.let { minOf(it / 2L, 240_000L) }

internal fun listenBrainzPayload(type: String, listens: List<ScrobbleListen>): JSONObject = JSONObject().put("listen_type", type).put("payload", JSONArray().apply {
    listens.forEach { listen ->
        put(JSONObject().apply {
            if (type != "playing_now") put("listened_at", listen.startedAtMs / 1000L)
            put("track_metadata", JSONObject().put("track_name", listen.track.title).put("artist_name", listen.track.artist).apply {
                listen.track.album.takeIf(String::isNotBlank)?.let { put("release_name", it) }
            })
        })
    }
})

internal const val LAST_FM_MAX_BATCH = 50
internal const val LAST_FM_MAX_LISTEN_AGE_MS = 14L * 24L * 60L * 60L * 1000L
internal const val LISTEN_BRAINZ_MAX_BATCH = 100
private const val LAST_FM_RATE_LIMIT_DELAY_MS = 5L * 60L * 1000L
private val LAST_FM_AUTH_ERRORS = setOf(4, 9, 10, 13, 14, 17, 26)
private val LAST_FM_TRANSIENT_ERRORS = setOf(8, 11, 16)

internal fun lastFmBatchParameters(listens: List<ScrobbleListen>): Map<String, String> = buildMap {
    listens.forEachIndexed { index, listen ->
        put("artist[$index]", listen.track.artist)
        put("track[$index]", listen.track.title)
        put("timestamp[$index]", (listen.startedAtMs / 1000L).toString())
        listen.track.album.takeIf(String::isNotBlank)?.let { put("album[$index]", it) }
        listen.track.durationMs.takeIf { it > 0 }?.let { put("duration[$index]", (it / 1000L).toString()) }
    }
}

internal fun lastFmBatchResult(httpCode: Int, errorCode: Int?, acknowledged: Boolean): ScrobbleBatchResult = when {
    errorCode == null || errorCode == 0 -> when {
        httpCode in 200..299 -> if (acknowledged) ScrobbleBatchResult.Accepted else ScrobbleBatchResult.RetryLater()
        httpCode == 429 -> ScrobbleBatchResult.RetryLater(LAST_FM_RATE_LIMIT_DELAY_MS)
        httpCode >= 500 -> ScrobbleBatchResult.RetryLater()
        else -> ScrobbleBatchResult.Rejected("HTTP $httpCode")
    }
    errorCode in LAST_FM_AUTH_ERRORS -> ScrobbleBatchResult.Unauthorized
    errorCode == 29 -> ScrobbleBatchResult.RetryLater(LAST_FM_RATE_LIMIT_DELAY_MS)
    errorCode in LAST_FM_TRANSIENT_ERRORS -> ScrobbleBatchResult.RetryLater()
    else -> ScrobbleBatchResult.Rejected("Last.fm error $errorCode")
}

internal fun listenBrainzBatchResult(httpCode: Int, rateLimitResetInSeconds: Long?): ScrobbleBatchResult = when {
    httpCode in 200..299 -> ScrobbleBatchResult.Accepted
    httpCode == 401 || httpCode == 403 -> ScrobbleBatchResult.Unauthorized
    httpCode == 429 -> ScrobbleBatchResult.RetryLater(rateLimitResetInSeconds?.coerceIn(1L, 3_600L)?.times(1_000L))
    httpCode == 408 || httpCode >= 500 -> ScrobbleBatchResult.RetryLater()
    else -> ScrobbleBatchResult.Rejected("HTTP $httpCode")
}

internal fun scrobbleAccountKey(providerId: String, credential: String): String =
    MessageDigest.getInstance("SHA-256").digest("$providerId:$credential".toByteArray())
        .joinToString("") { "%02x".format(it) }

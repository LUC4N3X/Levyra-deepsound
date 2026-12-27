package com.luc4n3x.levyra.data.hqaudio.tidal

import java.io.IOException
import okhttp3.Call
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.Buffer
import org.json.JSONArray
import org.json.JSONObject

internal class LoudlGrant(
    val id: String,
    private val tokens: List<String>,
    private val cacheKeys: List<String>,
    val approximateBytes: Long,
    val expiresAtMs: Long
) {
    val mediaSegments: Int get() = tokens.size - 1

    fun sign(request: Request, index: Int): Request {
        if (index !in tokens.indices) throw IOException("Unknown lossless segment")
        val url = LoudlStreams.segmentUrl(id, index).newBuilder().addQueryParameter("v", cacheKeys[index]).build()
        return request.newBuilder().url(url).header("Authorization", "Bearer ${tokens[index]}").build()
    }

    companion object {
        private val idPattern = Regex("^[A-Za-z0-9:_-]{1,128}$")
        private val tokenPattern = Regex("^[A-Za-z0-9._~+/=-]{1,8192}$")

        fun parse(body: String): LoudlGrant {
            val json = JSONObject(body)
            val transport = json.getJSONObject("transport")
            val tokens = transport.getJSONArray("tokens").strings()
            val cacheKeys = transport.getJSONArray("cacheKeys").strings()
            require(transport.getString("type") == "segments" && json.getJSONObject("source").getString("container") == "flac")
            require(tokens.size in 2..10_001 && tokens.size == cacheKeys.size)
            require(tokens.all(tokenPattern::matches) && cacheKeys.all(idPattern::matches))
            return LoudlGrant(
                id = json.getString("id").also { require(idPattern.matches(it)) },
                tokens = tokens,
                cacheKeys = cacheKeys,
                approximateBytes = json.getJSONObject("source").optLong("approxBytes"),
                expiresAtMs = json.getLong("expiresAt") * 1_000L
            )
        }

        private fun JSONArray.strings() = List(length()) { getString(it) }
    }
}

internal class LoudlStreams(private val clock: () -> Long = System::currentTimeMillis) : Interceptor {
    private class Session(val trackId: String, var grant: LoudlGrant)

    private val sessions = object : LinkedHashMap<String, Session>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Session>) = size > MAX_SESSIONS
    }

    fun register(trackId: String, grant: LoudlGrant) {
        synchronized(sessions) { sessions[grant.id] = Session(trackId, grant) }
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().let { if (accepts(it.url)) it.newBuilder().header("User-Agent", USER_AGENT).build() else it }
        val (sessionId, index) = segmentOf(request.url) ?: return chain.proceed(request)
        val session = synchronized(sessions) { sessions[sessionId] } ?: restore(chain, sessionId)
        val grant = synchronized(session) {
            if (clock() + EXPIRY_MARGIN_MS >= session.grant.expiresAtMs) renew(chain, session)
            session.grant
        }
        val response = chain.proceed(grant.sign(request, index))
        if (response.code != HTTP_GONE) return response
        response.close()
        val renewed = synchronized(session) {
            if (session.grant === grant) renew(chain, session)
            session.grant
        }
        return chain.proceed(renewed.sign(request, index))
    }

    fun callFactory(client: OkHttpClient): Call.Factory {
        val signed = signedClient(client)
        return Call.Factory { request -> (if (accepts(request.url)) signed else client).newCall(request) }
    }

    internal fun signedClient(client: OkHttpClient): OkHttpClient =
        client.newBuilder().followRedirects(false).followSslRedirects(false).addInterceptor(this).build()

    private fun restore(chain: Interceptor.Chain, sessionId: String): Session {
        val trackId = sessionId.removePrefix(SESSION_PREFIX)
        if (trackId == sessionId || !TidalPayload.isTrackId(trackId)) throw IOException("Lossless session expired")
        val session = Session(trackId, requestGrant(chain, trackId))
        synchronized(sessions) { sessions[sessionId] = session }
        return session
    }

    private fun renew(chain: Interceptor.Chain, session: Session) {
        val renewed = requestGrant(chain, session.trackId)
        if (renewed.mediaSegments != session.grant.mediaSegments) throw IOException("Lossless session changed")
        session.grant = renewed
    }

    private fun requestGrant(chain: Interceptor.Chain, trackId: String): LoudlGrant =
        chain.proceed(Request.Builder().url(prepareUrl(trackId)).header("User-Agent", USER_AGENT).build()).use { response ->
            if (!response.isSuccessful) throw IOException("Lossless session renewal HTTP ${response.code}")
            val body = Buffer()
            while (body.size < MAX_GRANT_BYTES && response.body.source().read(body, MAX_GRANT_BYTES - body.size) != -1L) Unit
            runCatching { LoudlGrant.parse(body.readUtf8()) }.getOrElse { throw IOException("Lossless session renewal malformed", it) }
        }

    companion object {
        const val MAX_GRANT_BYTES = 16_777_216L
        const val HOST = "loudl.top"
        private const val BASE = "https://$HOST"
        private const val HTTP_GONE = 410
        private const val EXPIRY_MARGIN_MS = 10_000L
        private const val MAX_SESSIONS = 64
        private const val SESSION_PREFIX = "tidal:"
        val USER_AGENT = if (System.getProperty("java.vm.vendor") == "The Android Project") {
            "LevyraPlayer/1.13 Android Music"
        } else {
            "LevyraPlayer/1.13 Desktop Music"
        }
        val warmupUrl = "$BASE/robots.txt".toHttpUrl()
        val shared = LoudlStreams()

        fun accepts(url: HttpUrl): Boolean = url.isHttps && url.port == 443 && url.username.isEmpty() &&
            url.password.isEmpty() && url.host == HOST

        fun prepareUrl(trackId: String): HttpUrl = "$BASE/api/download".toHttpUrl().newBuilder()
            .addQueryParameter("quality", "LOSSLESS").addQueryParameter("url", "https://tidal.com/track/$trackId").build()

        fun segmentUrl(sessionId: String, index: Int): HttpUrl = "${segmentBase(sessionId)}$index".toHttpUrl()

        fun segmentTemplate(sessionId: String): String = segmentBase(sessionId) + TidalDashManifest.NUMBER_TOKEN

        private fun segmentBase(sessionId: String) = "$BASE/api/download/$sessionId/segment/"

        private fun segmentOf(url: HttpUrl): Pair<String, Int>? {
            if (!accepts(url) || url.pathSize != 5 || url.pathSegments[3] != "segment") return null
            return url.pathSegments[4].toIntOrNull()?.let { url.pathSegments[2] to it }
        }
    }
}

package com.luc4n3x.levyra.desktop.core.stream

import com.luc4n3x.levyra.desktop.core.extractor.ExtractorHttp
import com.luc4n3x.levyra.desktop.core.extractor.ExtractorRuntime
import com.luc4n3x.levyra.desktop.core.model.*
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptPlayerManager

private const val MAX_VISITOR_RETRIES = 2

private class BlockedVisitorException : IOException("Guest visitor blocked by YouTube")

internal class VisionOsStreamSource(
    private val client: OkHttpClient = ExtractorHttp.client.newBuilder()
        .dns(YoutubeStreamNetworkPolicy.validatingDns())
        .followRedirects(false).followSslRedirects(false)
        .callTimeout(5, TimeUnit.SECONDS).build()
) {
    private val visitor = AtomicReference<Pair<String, Long>?>()

    fun resolve(
        track: Track,
        quality: AudioQuality,
        codec: PreferredCodec,
        verify: (String) -> StreamProbeVerdict
    ): ResolvedAudio? {
        repeat(MAX_VISITOR_RETRIES) {
            try {
                return resolveWithVisitor(track, quality, codec, verify)
            } catch (_: BlockedVisitorException) {
                return@repeat
            }
        }
        return resolveWithVisitor(track, quality, codec, verify)
    }

    private fun resolveWithVisitor(
        track: Track,
        quality: AudioQuality,
        codec: PreferredCodec,
        verify: (String) -> StreamProbeVerdict
    ): ResolvedAudio? {
        val country = ExtractorRuntime.contentCountry().countryCode
        val language = ExtractorRuntime.localization().localizationCode
        val identity = JSONObject().put("clientName", "VISIONOS").put("clientVersion", "1.04")
            .put("deviceMake", "Apple").put("deviceModel", "RealityDevice17,1")
            .put("osName", "visionOS").put("osVersion", "26.6.0.23O770")
            .put("platform", "MOBILE").put("clientScreen", "WATCH")
            .put("hl", language).put("gl", country).put("utcOffsetMinutes", 0).put("timeZone", "UTC")
        val guest = visitor.get()?.takeIf { System.currentTimeMillis() - it.second < 3_600_000L }
            ?: (loadVisitor(identity, country) to System.currentTimeMillis())
                .also { if (it.first.isNotBlank()) visitor.set(it) }
        val visitorData = guest.first
        if (visitorData.isNotBlank()) identity.put("visitorData", visitorData)
        val body = JSONObject().put("context", JSONObject().put("client", identity))
            .put("videoId", track.videoId).put("contentCheckOk", true).put("racyCheckOk", true)
            .put("playbackContext", JSONObject().put("contentPlaybackContext", JSONObject().put("html5Preference", "HTML5_PREF_WANTS")))
        val request = Request.Builder().url("https://www.youtube.com/youtubei/v1/player?prettyPrint=false")
            .header("User-Agent", visionOsUserAgent(country))
            .header("X-Youtube-Client-Name", "101").header("X-Youtube-Client-Version", "1.04")
            .header("Origin", "https://www.youtube.com").header("Referer", track.videoUrl)
            .apply { if (visitorData.isNotBlank()) header("X-Goog-Visitor-Id", visitorData) }
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        val response = client.newCall(request).execute().use {
            if (!it.isSuccessful) {
                System.getLogger("Levyra.YouTube").log(System.Logger.Level.WARNING, "VISIONOS player HTTP ${it.code}")
                return null
            }
            JSONObject(it.peekBody(2_097_152).string())
        }
        if (!isPlayable(response.optJSONObject("playabilityStatus"), guest)) return null
        val data = response.optJSONObject("streamingData") ?: return null
        val formats = data.optJSONArray("adaptiveFormats") ?: return null
        val candidates = (0 until formats.length()).mapNotNull { index ->
            val format = formats.optJSONObject(index) ?: return@mapNotNull null
            val mime = format.optString("mimeType")
            if (!mime.startsWith("audio/")) return@mapNotNull null
            val raw = format.optString("url").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val url = if (raw.contains("&n=") || raw.contains("?n=")) {
                YoutubeJavaScriptPlayerManager.getUrlWithThrottlingParameterDeobfuscated(track.videoId, raw)
            } else raw
            AudioCandidate(url, mime, if (mime.contains("mp4")) "m4a" else "webm", format.optInt("itag", -1),
                format.optInt("averageBitrate", format.optInt("bitrate", 0)) / 1_000)
        }.sortedByDescending { AudioStreamSelector.score(it, quality, codec) }
        val chosen = candidates.firstOrNull { candidate ->
            val verdict = verify(candidate.url)
            if (verdict == StreamProbeVerdict.Forbidden) rejectVisitor(guest)
            verdict.playable
        } ?: return null
        val details = response.optJSONObject("videoDetails")
        return ResolvedAudio(chosen.url, chosen.label,
            System.currentTimeMillis() + data.optLong("expiresInSeconds", 3_600) * 1_000L,
            details?.optString("lengthSeconds")?.toLongOrNull()?.times(1_000L) ?: track.durationMs,
            track.artworkUrl, track.title, track.artist)
    }

    private fun isPlayable(playability: JSONObject?, guest: Pair<String, Long>): Boolean {
        val status = playability?.optString("status")
        if (status == "OK") return true
        if (isBotCheck(playability)) rejectVisitor(guest)
        System.getLogger("Levyra.YouTube").log(System.Logger.Level.WARNING, "VISIONOS playability=$status")
        return false
    }

    private fun rejectVisitor(guest: Pair<String, Long>): Nothing {
        visitor.compareAndSet(guest, null)
        throw BlockedVisitorException()
    }

    private fun isBotCheck(playability: JSONObject?): Boolean =
        playability?.optString("status") == "LOGIN_REQUIRED" &&
            !playability.has("desktopLegacyAgeGateReason") &&
            !playability.has("messages")

    private fun loadVisitor(identity: JSONObject, country: String): String {
        val body = JSONObject().put("context", JSONObject().put("client", identity))
        val request = Request.Builder().url("https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false")
            .header("User-Agent", visionOsUserAgent(country))
            .header("X-Youtube-Client-Name", "101").header("X-Youtube-Client-Version", "1.04")
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        return client.newCall(request).execute().use {
            if (!it.isSuccessful) return ""
            JSONObject(it.peekBody(65_536).string()).optJSONObject("responseContext")?.optString("visitorData").orEmpty()
        }
    }
}

internal fun visionOsUserAgent(country: String): String =
    "com.google.visionos.youtube/1.04(RealityDevice17,1; U; CPU visionOS 26_6_0 like Mac OS X; $country)"

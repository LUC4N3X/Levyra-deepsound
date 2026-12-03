package com.luc4n3x.levyra.data.hqaudio.lossless.jumo

import com.luc4n3x.levyra.data.hqaudio.HighQualityAudioResolver
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

internal data class JumoStreamSpec(
    val manifestId: String,
    val trackId: String,
    val albumId: String,
    val formatId: String,
    val effectiveFormat: String,
    val contentKey: ByteArray,
    val urlTemplate: String,
    val segmentCount: Int,
    val initInfo: JumoContainer.InitInfo,
    val durationSeconds: Int,
    val bitDepth: Int,
    val sampleRateHz: Int,
    val contentLength: Long,
    val expiresAtMs: Long
) {
    val isLossless: Boolean get() = effectiveFormat != "5"
    val container: String get() = if (isLossless) "flac" else "mp3"
    val mimeType: String get() = if (isLossless) "audio/flac" else "audio/mpeg"
    val codec: String get() = if (isLossless) "flac" else "mp3"

    fun segmentUrl(index: Int): String =
        urlTemplate.replace("\$SEGMENT\$", index.toString())

    companion object {
        const val SCHEME = "jumo"
        const val HOST = "stream"

        fun isJumoUri(uriString: String): Boolean {
            return uriString.startsWith("jumo://stream", ignoreCase = true)
        }

        fun manifestIdFromUri(uriString: String): String? {
            if (!isJumoUri(uriString)) return null
            val query = uriString.substringAfter('?', "")
            if (query.isEmpty()) return null
            for (param in query.split('&')) {
                val parts = param.split('=', limit = 2)
                if (parts.size == 2 && parts[0] == "id") {
                    return runCatching { URLDecoder.decode(parts[1], "UTF-8") }.getOrNull()
                }
            }
            return null
        }
    }
}

internal object JumoStreamRegistry {
    private const val MAX_REGISTRY_ENTRIES = HighQualityAudioResolver.MAX_CACHED_STREAMS * 2
    private val entries = ConcurrentHashMap<String, JumoStreamSpec>()

    fun register(spec: JumoStreamSpec): String {
        cleanupExpired()
        if (entries.size >= MAX_REGISTRY_ENTRIES) {
            entries.entries.minByOrNull { it.value.expiresAtMs }?.let { entries.remove(it.key, it.value) }
        }
        entries[spec.manifestId] = spec
        val encodedId = runCatching { URLEncoder.encode(spec.manifestId, "UTF-8") }.getOrDefault(spec.manifestId)
        return "jumo://stream?id=$encodedId"
    }

    fun get(manifestId: String): JumoStreamSpec? {
        val spec = entries[manifestId] ?: return null
        if (System.currentTimeMillis() > spec.expiresAtMs) {
            entries.remove(manifestId)
            return null
        }
        return spec
    }

    fun getFromUri(uriString: String): JumoStreamSpec? {
        val id = JumoStreamSpec.manifestIdFromUri(uriString) ?: return null
        return get(id)
    }

    private fun cleanupExpired() {
        val now = System.currentTimeMillis()
        entries.entries.removeIf { now > it.value.expiresAtMs }
    }
}

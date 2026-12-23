package com.luc4n3x.levyra.data.hqaudio.lossless.cyan

import com.luc4n3x.levyra.data.hqaudio.HighQualityAudioResolver
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

internal data class CyanStreamSpec(
    val manifestId: String,
    val trackId: String,
    val contentKey: ByteArray,
    val cdnUrl: String,
    val initRange: String,
    val mediaRanges: List<String>,
    val initInfo: CyanContainer.InitInfo,
    val durationSeconds: Int,
    val bitDepth: Int,
    val sampleRateHz: Int,
    val contentLength: Long,
    val expiresAtMs: Long
) {
    val isLossless: Boolean get() = true
    val container: String get() = "flac"
    val mimeType: String get() = "audio/flac"
    val codec: String get() = "flac"
    val segmentCount: Int get() = mediaRanges.size

    fun segmentRange(index: Int): String = mediaRanges[index]

    companion object {
        const val SCHEME = "cyan"
        const val HOST = "stream"

        fun isCyanUri(uriString: String): Boolean {
            return uriString.startsWith("cyan://stream", ignoreCase = true)
        }

        fun manifestIdFromUri(uriString: String): String? {
            if (!isCyanUri(uriString)) return null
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

internal object CyanStreamRegistry {
    private const val MAX_REGISTRY_ENTRIES = HighQualityAudioResolver.MAX_CACHED_STREAMS * 2
    private val entries = ConcurrentHashMap<String, CyanStreamSpec>()

    fun register(spec: CyanStreamSpec): String {
        cleanupExpired()
        if (entries.size >= MAX_REGISTRY_ENTRIES) {
            entries.entries.minByOrNull { it.value.expiresAtMs }?.let { entries.remove(it.key, it.value) }
        }
        entries[spec.manifestId] = spec
        val encodedId = runCatching { URLEncoder.encode(spec.manifestId, "UTF-8") }.getOrDefault(spec.manifestId)
        return "cyan://stream?id=$encodedId"
    }

    fun get(manifestId: String): CyanStreamSpec? {
        val spec = entries[manifestId] ?: return null
        if (System.currentTimeMillis() > spec.expiresAtMs) {
            entries.remove(manifestId)
            return null
        }
        return spec
    }

    fun getFromUri(uriString: String): CyanStreamSpec? {
        val id = CyanStreamSpec.manifestIdFromUri(uriString) ?: return null
        return get(id)
    }

    private fun cleanupExpired() {
        val now = System.currentTimeMillis()
        entries.entries.removeIf { now > it.value.expiresAtMs }
    }
}
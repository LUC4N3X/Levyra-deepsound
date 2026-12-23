package com.luc4n3x.levyra.data

import org.json.JSONObject

internal data class HlsVideoManifest(
    val audioUrl: String,
    val videoCandidates: List<LevyraVideoCandidate>
) {
    fun hasBlockedStream(isBlocked: (String) -> Boolean): Boolean =
        isBlocked(audioUrl) || videoCandidates.any { isBlocked(it.url) }
}

private val hlsVideoCodecRegex = Regex("""\b(?:avc|hvc|hev|vp0?9|av01)[^,]*""")
private val hlsAttributeRegex = Regex("""([A-Z0-9-]+)=(?:"([^"]*)"|([^,]*))""")

internal fun parseHlsVideoManifest(master: String, preferredLanguage: String): HlsVideoManifest? {
    val audioRenditions = mutableListOf<Map<String, String>>()
    val variants = mutableListOf<Pair<Map<String, String>, String>>()
    var variant: Map<String, String>? = null
    master.lineSequence().map(String::trim).filter(String::isNotEmpty).forEach { line ->
        when {
            line.startsWith("#EXT-X-MEDIA:") -> hlsAttributes(line)
                .takeIf { it["TYPE"] == "AUDIO" }
                ?.let(audioRenditions::add)
            line.startsWith("#EXT-X-STREAM-INF:") -> variant = hlsAttributes(line)
            !line.startsWith("#") -> {
                variant?.takeIf { isAbsoluteHttpsUrl(line) }?.let { variants += it to line }
                variant = null
            }
        }
    }
    val bestAudioGroup = variants.maxByOrNull { (attributes, _) -> attributes.bandwidth() }?.first?.get("AUDIO")
    val audioUrl = audioRenditions
        .filter { it["GROUP-ID"] == bestAudioGroup }
        .map { it to it.audioLanguage(preferredLanguage) }
        .maxWithOrNull(compareBy({ it.second.tier }, { it.second.tieBreakerBonus }))
        ?.first?.get("URI")
        ?.takeIf(::isAbsoluteHttpsUrl)
        ?: return null
    return HlsVideoManifest(
        audioUrl = audioUrl,
        videoCandidates = variants.mapNotNull { (attributes, url) -> hlsVideoCandidate(attributes, url) }
    )
}

private fun hlsAttributes(line: String): Map<String, String> =
    hlsAttributeRegex.findAll(line.substringAfter(':')).associate { match ->
        match.groupValues[1] to match.groupValues[2].ifEmpty { match.groupValues[3] }
    }

private fun isAbsoluteHttpsUrl(url: String?): Boolean = url?.startsWith("https://", ignoreCase = true) == true

private fun Map<String, String>.bandwidth(): Int = get("BANDWIDTH")?.toIntOrNull() ?: 0

private fun Map<String, String>.audioLanguage(preferredLanguage: String): LevyraAudioTrackMetadata =
    AudioLanguageIntelligence.parseFromFormat(
        format = JSONObject()
            .put("xtags", get("YT-EXT-XTAGS").orEmpty())
            .put(
                "audioTrack",
                JSONObject()
                    .put("id", get("LANGUAGE").orEmpty())
                    .put("displayName", get("NAME").orEmpty())
                    .put("audioIsDefault", get("DEFAULT") == "YES")
            ),
        preferredLanguage = preferredLanguage
    )

private fun hlsVideoCandidate(attributes: Map<String, String>, url: String): LevyraVideoCandidate? {
    val (width, height) = attributes["RESOLUTION"].orEmpty().split('x').mapNotNull(String::toIntOrNull)
        .takeIf { it.size == 2 } ?: return null
    return LevyraVideoCandidate(
        url = url,
        mimeType = "video/mp4",
        codec = hlsVideoCodecRegex.find(attributes["CODECS"].orEmpty())?.value.orEmpty(),
        width = width,
        height = height,
        fps = attributes["FRAME-RATE"]?.toDoubleOrNull()?.toInt() ?: 0,
        bitrate = attributes.bandwidth(),
        itag = 0,
        muxed = false,
        label = "hls"
    )
}

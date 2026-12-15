package com.luc4n3x.levyra.domain

private val CONTENT_YOUTUBE_URL_VIDEO_ID = Regex("(?:v=|/shorts/|/embed/|/live/|youtu\\.be/)([A-Za-z0-9_-]{11})")

fun contentTrackKeys(track: Track): List<String> {
    val keys = ArrayList<String>(4)
    fun addYoutube(videoId: String) {
        val key = youtubeContentTrackKey(videoId)
        if (key.isNotEmpty() && key !in keys) keys += key
    }
    val urlVideoId = CONTENT_YOUTUBE_URL_VIDEO_ID.find(track.videoUrl)?.groupValues?.getOrNull(1).orEmpty()
    addYoutube(urlVideoId)
    addYoutube(track.audioVideoId)
    addYoutube(track.id)
    addYoutube(track.counterpartVideoId)
    if (keys.isEmpty()) {
        providerContentTrackKey(track.source, track.id).takeIf(String::isNotEmpty)?.let(keys::add)
    }
    return keys
}

fun primaryContentArtistId(track: Track): String =
    track.artistBrowseIds.firstOrNull { it.isNotBlank() }?.trim().orEmpty()

fun ContentFilterRules.reasonFor(track: Track): ContentFilterReason? {
    if (isInactive) return null
    return reasonFor(contentTrackKeys(track), primaryContentArtistId(track))
}

fun AiMusicClassifier.assess(track: Track): AiAssessment =
    if (isEmpty) AiAssessment.Unknown else assess(contentTrackKeys(track), primaryContentArtistId(track))

fun disclosureIsOnAudioTrack(track: Track, sourceVideoId: String): Boolean {
    val source = sourceVideoId.trim()
    if (source.isEmpty()) return false
    if (source == track.audioVideoId.trim()) return true
    if (source == track.counterpartVideoId.trim() && YoutubeMusicVideoType.isVideo(track.videoType)) return true
    val ownVideoId = CONTENT_YOUTUBE_URL_VIDEO_ID.find(track.videoUrl)?.groupValues?.getOrNull(1)
        ?: track.id.trim()
    return source == ownVideoId && YoutubeMusicVideoType.isArtTrack(track.videoType)
}

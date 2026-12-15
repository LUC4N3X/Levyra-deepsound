package com.luc4n3x.levyra.domain

enum class AiClassification {
    CONFIRMED_AI,
    SUSPECTED_AI,
    UNKNOWN
}

enum class AiContentKind {
    GENERATED_MUSIC,
    SYNTHETIC_VOICE,
    UNSPECIFIED
}

enum class AiAssessmentSource {
    PLATFORM_LABEL,
    USER_LABEL,
    ARTIST_CATALOG,
    NONE
}

enum class AiTrackLabel(val storageValue: String) {
    PLATFORM_AUDIO_DISCLOSURE("platform_audio"),
    PLATFORM_VIDEO_DISCLOSURE("platform_video"),
    USER_AI_MUSIC("user_ai_music"),
    USER_SYNTHETIC_VOICE("user_synthetic_voice"),
    USER_NOT_AI("user_not_ai");

    val isUserVerdict: Boolean
        get() = this == USER_AI_MUSIC || this == USER_SYNTHETIC_VOICE || this == USER_NOT_AI

    val confirmsAi: Boolean
        get() = this == PLATFORM_AUDIO_DISCLOSURE || this == USER_AI_MUSIC || this == USER_SYNTHETIC_VOICE

    companion object {
        fun fromStorage(value: String): AiTrackLabel? = entries.firstOrNull { it.storageValue == value.trim() }

        fun platformDisclosure(onAudioTrack: Boolean): AiTrackLabel =
            if (onAudioTrack) PLATFORM_AUDIO_DISCLOSURE else PLATFORM_VIDEO_DISCLOSURE
    }
}

data class AiTrackRecord(
    val trackKey: String,
    val label: AiTrackLabel,
    val primaryArtistId: String = "",
    val title: String = "",
    val artist: String = "",
    val updatedAt: Long = 0L
)

data class AiAssessment(
    val classification: AiClassification,
    val kind: AiContentKind = AiContentKind.UNSPECIFIED,
    val source: AiAssessmentSource = AiAssessmentSource.NONE,
    val correctedByUser: Boolean = false
) {
    companion object {
        val Unknown = AiAssessment(AiClassification.UNKNOWN)
    }
}

class AiMusicClassifier(records: Collection<AiTrackRecord>) {
    private val byKey: Map<String, AiTrackRecord> = records
        .filter { it.trackKey.isNotBlank() }
        .associateBy { it.trackKey.trim() }

    private val confirmedTracksByArtist: Map<String, Int> = byKey.values
        .filter { it.primaryArtistId.isNotBlank() }
        .groupBy { it.primaryArtistId.trim() }
        .mapValues { (_, artistRecords) ->
            val clearedRecordings = artistRecords.filter { it.label == AiTrackLabel.USER_NOT_AI }.mapTo(HashSet(), ::recordingKey)
            artistRecords.filter { it.label.confirmsAi }
                .mapTo(HashSet(), ::recordingKey)
                .count { it !in clearedRecordings }
        }

    val isEmpty: Boolean get() = byKey.isEmpty()

    val records: Collection<AiTrackRecord> get() = byKey.values

    fun labelFor(trackKeys: Collection<String>): AiTrackRecord? {
        if (byKey.isEmpty()) return null
        var user: AiTrackRecord? = null
        var platform: AiTrackRecord? = null
        for (key in trackKeys) {
            val record = byKey[key] ?: continue
            if (record.label.isUserVerdict) {
                if (user == null || record.updatedAt > user.updatedAt) user = record
            } else if (platform == null || record.label == AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE) {
                platform = record
            }
        }
        return user ?: platform
    }

    fun assess(trackKeys: Collection<String>, primaryArtistId: String = ""): AiAssessment {
        if (byKey.isEmpty()) return AiAssessment.Unknown
        val record = labelFor(trackKeys)
        if (record != null) {
            return when (record.label) {
                AiTrackLabel.USER_NOT_AI -> AiAssessment(
                    classification = AiClassification.UNKNOWN,
                    source = AiAssessmentSource.USER_LABEL,
                    correctedByUser = true
                )
                AiTrackLabel.USER_SYNTHETIC_VOICE -> AiAssessment(
                    AiClassification.CONFIRMED_AI,
                    AiContentKind.SYNTHETIC_VOICE,
                    AiAssessmentSource.USER_LABEL
                )
                AiTrackLabel.USER_AI_MUSIC -> AiAssessment(
                    AiClassification.CONFIRMED_AI,
                    AiContentKind.GENERATED_MUSIC,
                    AiAssessmentSource.USER_LABEL
                )
                AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE -> AiAssessment(
                    AiClassification.CONFIRMED_AI,
                    AiContentKind.UNSPECIFIED,
                    AiAssessmentSource.PLATFORM_LABEL
                )
                AiTrackLabel.PLATFORM_VIDEO_DISCLOSURE -> AiAssessment(
                    AiClassification.SUSPECTED_AI,
                    AiContentKind.UNSPECIFIED,
                    AiAssessmentSource.PLATFORM_LABEL
                )
            }
        }
        val artist = primaryArtistId.trim()
        if (artist.isNotEmpty() && (confirmedTracksByArtist[artist] ?: 0) >= ARTIST_CATALOG_MIN_CONFIRMED_TRACKS) {
            return AiAssessment(
                AiClassification.SUSPECTED_AI,
                AiContentKind.UNSPECIFIED,
                AiAssessmentSource.ARTIST_CATALOG
            )
        }
        return AiAssessment.Unknown
    }

    companion object {
        const val ARTIST_CATALOG_MIN_CONFIRMED_TRACKS = 2
        val Empty = AiMusicClassifier(emptyList())
    }
}

data class AiMusicFilterSettings(
    val skipAiMusic: Boolean = false,
    val includeSuspected: Boolean = false,
    val allowManualPlayback: Boolean = true
) {
    companion object {
        val Default = AiMusicFilterSettings()
    }
}

enum class ContentFilterReason {
    BLOCKED_SONG,
    AI_CONFIRMED,
    AI_SUSPECTED
}

class ContentFilterRules(
    val settings: AiMusicFilterSettings = AiMusicFilterSettings.Default,
    blockedTrackKeys: Collection<String> = emptyList(),
    val classifier: AiMusicClassifier = AiMusicClassifier.Empty
) {
    val blockedTrackKeys: Set<String> = blockedTrackKeys.mapNotNullTo(HashSet()) { key ->
        key.trim().takeIf(String::isNotEmpty)
    }

    val isInactive: Boolean =
        this.blockedTrackKeys.isEmpty() && (!settings.skipAiMusic || classifier.isEmpty)

    fun reasonFor(trackKeys: Collection<String>, primaryArtistId: String = ""): ContentFilterReason? {
        if (isInactive || trackKeys.isEmpty()) return null
        if (blockedTrackKeys.isNotEmpty() && trackKeys.any(blockedTrackKeys::contains)) {
            return ContentFilterReason.BLOCKED_SONG
        }
        if (!settings.skipAiMusic) return null
        return when (classifier.assess(trackKeys, primaryArtistId).classification) {
            AiClassification.CONFIRMED_AI -> ContentFilterReason.AI_CONFIRMED
            AiClassification.SUSPECTED_AI -> ContentFilterReason.AI_SUSPECTED.takeIf { settings.includeSuspected }
            AiClassification.UNKNOWN -> null
        }
    }

    fun exemptsManualPick(): Boolean = settings.allowManualPlayback

    companion object {
        val Inactive = ContentFilterRules()
    }
}

private val YOUTUBE_CONTENT_VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")

fun youtubeContentTrackKey(videoId: String): String {
    val clean = videoId.trim()
    return if (YOUTUBE_CONTENT_VIDEO_ID.matches(clean)) "yt:$clean" else ""
}

fun providerContentTrackKey(provider: String, id: String): String {
    val cleanProvider = provider.trim().lowercase()
    val cleanId = id.trim()
    if (cleanProvider.isEmpty() || cleanId.isEmpty()) return ""
    return "$cleanProvider:$cleanId"
}

data class BlockedTrack(
    val trackKey: String,
    val title: String,
    val artist: String,
    val artworkUrl: String = "",
    val blockedAt: Long = 0L
)

private fun recordingKey(record: AiTrackRecord): String =
    record.title.trim().lowercase(java.util.Locale.ROOT).ifEmpty { record.trackKey.trim() }

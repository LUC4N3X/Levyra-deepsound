package com.luc4n3x.levyra.desktop.core.storage

import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.domain.AiMusicClassifier
import com.luc4n3x.levyra.domain.AiMusicFilterSettings
import com.luc4n3x.levyra.domain.AiTrackLabel
import com.luc4n3x.levyra.domain.AiTrackRecord
import com.luc4n3x.levyra.domain.BlockedTrack
import com.luc4n3x.levyra.domain.ContentFilterReason
import com.luc4n3x.levyra.domain.ContentFilterRules
import com.luc4n3x.levyra.domain.providerContentTrackKey
import com.luc4n3x.levyra.domain.youtubeContentTrackKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import java.util.Locale

@Serializable
data class StoredBlockedTrack(
    val trackKey: String,
    val title: String = "",
    val artist: String = "",
    val artworkUrl: String = "",
    val blockedAt: Long = 0L
)

@Serializable
data class StoredAiLabel(
    val trackKey: String,
    val label: String,
    val primaryArtistId: String = "",
    val title: String = "",
    val artist: String = "",
    val updatedAt: Long = 0L
)

@Serializable
data class ContentFilterData(
    val skipAiMusic: Boolean = false,
    val includeSuspected: Boolean = false,
    val allowManualPlayback: Boolean = true,
    val blockedTracks: List<StoredBlockedTrack> = emptyList(),
    val aiLabels: List<StoredAiLabel> = emptyList()
) {
    val settings: AiMusicFilterSettings
        get() = AiMusicFilterSettings(skipAiMusic, includeSuspected, allowManualPlayback)

    val blocked: List<BlockedTrack>
        get() = blockedTracks.map { BlockedTrack(it.trackKey, it.title, it.artist, it.artworkUrl, it.blockedAt) }

    val records: List<AiTrackRecord>
        get() = aiLabels.mapNotNull { stored ->
            AiTrackLabel.fromStorage(stored.label)?.let { label ->
                AiTrackRecord(stored.trackKey, label, stored.primaryArtistId.ifBlank { desktopArtistKey(stored.artist) }, stored.title, stored.artist, stored.updatedAt)
            }
        }

    fun rules(): ContentFilterRules =
        ContentFilterRules(settings, blockedTracks.map(StoredBlockedTrack::trackKey), AiMusicClassifier(records))
}

fun desktopContentTrackKeys(track: Track): List<String> {
    if (track.isLocalFile) return listOfNotNull(providerContentTrackKey("local", track.offlinePath).takeIf(String::isNotEmpty))
    val keys = LinkedHashSet<String>(2)
    youtubeContentTrackKey(Track.videoIdOf(track.videoUrl)).takeIf(String::isNotEmpty)?.let(keys::add)
    youtubeContentTrackKey(track.id).takeIf(String::isNotEmpty)?.let(keys::add)
    if (keys.isEmpty()) providerContentTrackKey("desktop", track.id).takeIf(String::isNotEmpty)?.let(keys::add)
    return keys.toList()
}

fun desktopDisclosureOnAudioTrack(track: Track, uploaderName: String): Boolean =
    !track.musicVideo && uploaderName.trim().endsWith(TOPIC_CHANNEL_SUFFIX, ignoreCase = true)

private const val TOPIC_CHANNEL_SUFFIX = " - Topic"

fun desktopArtistKey(artist: String): String =
    artist.trim().lowercase(Locale.ROOT).takeIf(String::isNotEmpty)?.let { "name:$it" }.orEmpty()

fun ContentFilterRules.reasonFor(track: Track): ContentFilterReason? =
    if (isInactive) null else reasonFor(desktopContentTrackKeys(track), desktopArtistKey(track.artist))

class ContentFilterStore(
    private val store: JsonFileStore<ContentFilterData>,
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    private val state = MutableStateFlow(store.read())
    private val rulesState = MutableStateFlow(state.value.rules())

    val data: StateFlow<ContentFilterData> = state.asStateFlow()
    val rules: StateFlow<ContentFilterRules> = rulesState.asStateFlow()

    fun setSettings(settings: AiMusicFilterSettings) = updateSettings { settings }

    fun updateSettings(transform: (AiMusicFilterSettings) -> AiMusicFilterSettings) = mutate { data ->
        val settings = transform(data.settings)
        data.copy(
            skipAiMusic = settings.skipAiMusic,
            includeSuspected = settings.includeSuspected,
            allowManualPlayback = settings.allowManualPlayback
        )
    }

    fun isBlocked(track: Track): Boolean {
        val blocked = rulesState.value.blockedTrackKeys
        return blocked.isNotEmpty() && desktopContentTrackKeys(track).any(blocked::contains)
    }

    fun userLabel(track: Track): AiTrackLabel? =
        rulesState.value.classifier.labelFor(desktopContentTrackKeys(track))?.label?.takeIf { it.isUserVerdict }

    fun toggleBlock(track: Track) {
        val keys = desktopContentTrackKeys(track)
        val key = keys.firstOrNull() ?: return
        mutate { data ->
            if (data.blockedTracks.any { it.trackKey in keys }) {
                data.copy(blockedTracks = data.blockedTracks.filterNot { it.trackKey in keys })
            } else {
                val entry = StoredBlockedTrack(key, track.title.trim(), track.artist.trim(), track.artworkUrl.trim(), nowMillis())
                data.copy(blockedTracks = listOf(entry) + data.blockedTracks)
            }
        }
    }

    fun unblock(trackKey: String) = mutate { data ->
        data.copy(blockedTracks = data.blockedTracks.filterNot { it.trackKey == trackKey })
    }

    fun setUserLabel(track: Track, label: AiTrackLabel?) {
        val keys = desktopContentTrackKeys(track)
        val key = keys.firstOrNull() ?: return
        if (label == null) {
            mutate { data -> data.copy(aiLabels = data.aiLabels.filterNot { it.trackKey in keys && isUserLabel(it.label) }) }
            return
        }
        setRecordLabel(StoredAiLabel(key, label.storageValue, "", track.title.trim(), track.artist.trim()), label)
    }

    fun setRecordLabel(record: AiTrackRecord, label: AiTrackLabel?) {
        if (label == null) {
            mutate { data -> data.copy(aiLabels = data.aiLabels.filterNot { it.trackKey == record.trackKey }) }
            return
        }
        setRecordLabel(
            StoredAiLabel(record.trackKey, label.storageValue, record.primaryArtistId, record.title, record.artist),
            label
        )
    }

    fun recordPlatformDisclosure(track: Track, sourceVideoId: String, onAudioTrack: Boolean) {
        val key = youtubeContentTrackKey(sourceVideoId)
        if (key.isEmpty()) return
        val label = AiTrackLabel.platformDisclosure(onAudioTrack)
        mutate { data ->
            val existing = data.aiLabels.firstOrNull { it.trackKey == key }
            val existingLabel = existing?.let { AiTrackLabel.fromStorage(it.label) }
            val keep = existingLabel != null && (
                existingLabel.isUserVerdict ||
                    existingLabel == label ||
                    (existingLabel == AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE && label == AiTrackLabel.PLATFORM_VIDEO_DISCLOSURE)
                )
            if (keep) return@mutate data
            val entry = StoredAiLabel(key, label.storageValue, "", track.title.trim(), track.artist.trim(), nowMillis())
            val others = data.aiLabels.filterNot { it.trackKey == key }
            val platform = others.filterNot { isUserLabel(it.label) }
            val trimmed = if (platform.size < MAX_PLATFORM_LABELS) {
                others
            } else {
                val drop = platform.sortedBy(StoredAiLabel::updatedAt)
                    .take(platform.size - MAX_PLATFORM_LABELS + 1)
                    .mapTo(HashSet(), StoredAiLabel::trackKey)
                others.filterNot { it.trackKey in drop }
            }
            data.copy(aiLabels = listOf(entry) + trimmed)
        }
    }

    private fun setRecordLabel(entry: StoredAiLabel, label: AiTrackLabel) {
        if (!label.isUserVerdict || entry.trackKey.isBlank()) return
        mutate { data ->
            data.copy(aiLabels = listOf(entry.copy(updatedAt = nowMillis())) + data.aiLabels.filterNot { it.trackKey == entry.trackKey })
        }
    }

    @Synchronized
    private fun mutate(transform: (ContentFilterData) -> ContentFilterData) {
        val updated = transform(state.value)
        if (updated == state.value) return
        store.write(updated)
        rulesState.value = updated.rules()
        state.value = updated
    }

    companion object {
        const val MAX_PLATFORM_LABELS = 2_000

        private fun isUserLabel(value: String): Boolean = AiTrackLabel.fromStorage(value)?.isUserVerdict == true

        fun create(paths: AppPaths): ContentFilterStore = ContentFilterStore(
            JsonFileStore(
                file = paths.contentFilterFile,
                serializer = ContentFilterData.serializer(),
                defaultValue = { ContentFilterData() }
            )
        )
    }
}

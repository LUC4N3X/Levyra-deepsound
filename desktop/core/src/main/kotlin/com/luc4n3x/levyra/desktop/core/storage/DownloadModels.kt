package com.luc4n3x.levyra.desktop.core.storage

import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.sponsorblock.SponsorSegment
import kotlinx.serialization.Serializable

@Serializable
enum class DownloadStatus {
    QUEUED,
    RESOLVING,
    DOWNLOADING,
    COMPLETED,
    FAILED,
    CANCELLED
}

const val MP3_DOWNLOAD_LABEL = "MP3 · 256 kbps"
const val PROVIDER_IDENTITY_PREFIX = "provider:"

val Track.isYoutubeDownload: Boolean
    get() = offlineMediaLabel == MP3_DOWNLOAD_LABEL || "itag " in offlineMediaLabel

fun downloadId(track: Track): String = track.id.ifBlank {
    "${track.title.trim().lowercase()}|${track.artist.trim().lowercase()}"
}

@Serializable
data class DownloadRecord(
    val id: String,
    val track: Track,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val filePath: String = "",
    val temporaryPath: String = "",
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val mediaLabel: String = "",
    val streamIdentity: String = "",
    val error: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val sponsorSegments: List<SponsorSegment> = emptyList(),
    val chosenVideoId: String = ""
) {
    val progress: Float
        get() = if (totalBytes > 0L) {
            (bytesDownloaded.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

    val isActive: Boolean
        get() = status == DownloadStatus.QUEUED ||
            status == DownloadStatus.RESOLVING ||
            status == DownloadStatus.DOWNLOADING

    val isPlayable: Boolean
        get() = status == DownloadStatus.COMPLETED && filePath.isNotBlank()

    private val playableLabel: String
        get() = if (mediaLabel == MP3_DOWNLOAD_LABEL && streamIdentity.startsWith(PROVIDER_IDENTITY_PREFIX)) {
            "${streamIdentity.removePrefix(PROVIDER_IDENTITY_PREFIX).substringBefore(':')} · $mediaLabel"
        } else {
            mediaLabel
        }

    fun playableTrack(): Track = track.copy(
        offlinePath = filePath,
        offlineMediaLabel = playableLabel,
        offlineSponsorSegments = sponsorSegments,
        offlineVideoId = chosenVideoId
    )
}

@Serializable
data class DownloadData(
    val records: List<DownloadRecord> = emptyList()
)

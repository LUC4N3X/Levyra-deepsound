package com.luc4n3x.levyra.player.offline

import com.luc4n3x.levyra.data.hqaudio.RetiredAudioProviders
import com.luc4n3x.levyra.data.hqaudio.jiosaavn.JIOSAAVN_PROVIDER_ID
import com.luc4n3x.levyra.data.hqaudio.lossless.KuwoAudioProvider
import com.luc4n3x.levyra.data.hqaudio.lossless.cyan.CyanAudioProvider
import com.luc4n3x.levyra.data.hqaudio.lossless.cyan.CyanStreamSpec
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoAudioProvider
import com.luc4n3x.levyra.data.hqaudio.lossless.jumo.JumoStreamSpec
import com.luc4n3x.levyra.data.hqaudio.tidal.TidalAudioProvider
import com.luc4n3x.levyra.domain.PlaybackDeliveryMethod
import com.luc4n3x.levyra.domain.Track
import java.util.Locale

internal fun Track.hasVerifiedLosslessSource(): Boolean =
    hasVerifiedProgressiveFlacSource() || hasVerifiedTidalDashSource() || hasVerifiedJumoSource() || hasVerifiedCyanSource()

internal fun Track.hasVerifiedProgressiveFlacSource(): Boolean {
    val manifest = playbackManifest ?: return false
    if (manifest.alternativeSource?.providerId !in setOf("monochrome", "arcod", KuwoAudioProvider.KUWO_PROVIDER_ID)) return false
    return manifest.streams.any {
        it.selected && it.url == streamUrl && it.url == manifest.selectedAudioUrl &&
            it.codec == "flac" && it.mimeType == "audio/flac" && it.container == "flac"
    }
}

internal fun Track.hasVerifiedTidalDashSource(): Boolean {
    val manifest = playbackManifest ?: return false
    if (manifest.alternativeSource?.providerId != TidalAudioProvider.PROVIDER_ID) return false
    return RetiredAudioProviders.isTidalManifestUri(streamUrl) && manifest.streams.any {
        it.selected && it.url == streamUrl && it.url == manifest.selectedAudioUrl && it.codec == "flac" &&
            it.mimeType == TidalAudioProvider.MIME_TYPE && it.deliveryMethod == PlaybackDeliveryMethod.DASH
    }
}

internal fun Track.hasVerifiedJumoSource(): Boolean {
    val manifest = playbackManifest ?: return false
    if (manifest.alternativeSource?.providerId != JumoAudioProvider.JUMO_PROVIDER_ID) return false
    return JumoStreamSpec.isJumoUri(streamUrl) && manifest.streams.any {
        it.selected && it.url == streamUrl && it.url == manifest.selectedAudioUrl &&
            it.codec == "flac" && it.mimeType == "audio/flac" && it.container == "flac"
    }
}

internal fun Track.hasVerifiedCyanSource(): Boolean {
    val manifest = playbackManifest ?: return false
    if (manifest.alternativeSource?.providerId != CyanAudioProvider.CYAN_PROVIDER_ID) return false
    return CyanStreamSpec.isCyanUri(streamUrl) && manifest.streams.any {
        it.selected && it.url == streamUrl && it.url == manifest.selectedAudioUrl &&
            it.codec == "flac" && it.mimeType == "audio/flac" && it.container == "flac"
    }
}

internal fun Track.hasVerifiedHighBitrateSource(): Boolean {
    val manifest = playbackManifest ?: return false
    if (manifest.alternativeSource?.providerId != JIOSAAVN_PROVIDER_ID) return false
    return manifest.streams.any {
        it.selected && it.url == streamUrl && it.url == manifest.selectedAudioUrl &&
            it.codec == "mp4a" && it.mimeType == "audio/mp4" && it.container == "mp4"
    }
}

internal fun allowsVerifiedFlacDownload(track: Track, contentType: String): Boolean {
    if (!track.hasVerifiedProgressiveFlacSource()) return false
    return contentType.substringBefore(';').trim().lowercase(Locale.ROOT) in
        setOf("audio/flac", "audio/x-flac", "application/octet-stream", "binary/octet-stream")
}

internal fun Track.hasFreshVerifiedLosslessSource(nowMs: Long = System.currentTimeMillis()): Boolean =
    hasVerifiedLosslessSource() && playbackManifest!!.streams.any {
        it.selected && it.url == streamUrl && it.expiresAtMs > 0L && it.isFresh(nowMs)
    }

internal fun isAllowedOfflineExportSource(track: Track): Boolean =
    track.hasVerifiedLosslessSource() || track.hasVerifiedHighBitrateSource() || isAllowedOfflineYoutubeSource(
        track.source, track.playbackManifest?.provider.orEmpty(), track.streamUrl
    )

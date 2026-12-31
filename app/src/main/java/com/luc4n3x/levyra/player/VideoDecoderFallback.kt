package com.luc4n3x.levyra.player

import android.media.MediaCodec
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlaybackException
import androidx.media3.exoplayer.mediacodec.MediaCodecDecoderException
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer

@UnstableApi
internal class VideoDecoderFallback(
    private val availableDecoders: (String) -> List<String>
) {
    private val lock = Any()
    private val failedDecoders = mutableSetOf<String>()
    private var unexpectedFailureRetried = false
    private var pendingErrorCode = 0
    private var pendingErrorTimestampMs = 0L

    fun selector(base: MediaCodecSelector): MediaCodecSelector =
        MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val decoders = base.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
            if (!MimeTypes.isVideo(mimeType)) return@MediaCodecSelector decoders
            val failed = synchronized(lock) { failedDecoders.toSet() }
            decoders.filterNot { it.name in failed }.ifEmpty { decoders }
        }

    fun redirect(error: PlaybackException): Boolean {
        val playbackError = error as? ExoPlaybackException ?: return false
        return when (playbackError.type) {
            ExoPlaybackException.TYPE_RENDERER -> {
                val codec = (playbackError.cause as? MediaCodecDecoderException)?.codecInfo ?: return false
                redirect(codec.name, codec.mimeType, error.errorCode, error.timestampMs)
            }
            ExoPlaybackException.TYPE_UNEXPECTED -> retryUnexpected(playbackError.cause, error.errorCode, error.timestampMs)
            else -> false
        }
    }

    fun consumeRecoveredControllerError(error: PlaybackException): Boolean =
        consumeRecoveredControllerError(error.errorCode, error.timestampMs)

    internal fun redirect(decoderName: String, mimeType: String, errorCode: Int, timestampMs: Long): Boolean {
        if (decoderName.isBlank() || !MimeTypes.isVideo(mimeType)) return false
        synchronized(lock) {
            if (decoderName in failedDecoders) return false
            val alternatives = availableDecoders(mimeType).filterNot { it == decoderName || it in failedDecoders }
            if (alternatives.isEmpty()) return false
            failedDecoders += decoderName
            pendingErrorCode = errorCode
            pendingErrorTimestampMs = timestampMs
            return true
        }
    }

    private fun retryUnexpected(cause: Throwable?, errorCode: Int, timestampMs: Long): Boolean {
        val frames = cause?.stackTrace ?: return false
        if (frames.firstOrNull()?.className != MediaCodec::class.java.name) return false
        if (frames.none { it.className == MediaCodecVideoRenderer::class.java.name }) return false
        synchronized(lock) {
            if (unexpectedFailureRetried) return false
            unexpectedFailureRetried = true
            pendingErrorCode = errorCode
            pendingErrorTimestampMs = timestampMs
            return true
        }
    }

    fun reset() {
        synchronized(lock) {
            failedDecoders.clear()
            unexpectedFailureRetried = false
        }
    }

    internal fun consumeRecoveredControllerError(errorCode: Int, timestampMs: Long): Boolean = synchronized(lock) {
        val matches = pendingErrorCode != 0 &&
            pendingErrorCode == errorCode &&
            pendingErrorTimestampMs == timestampMs
        if (matches) pendingErrorCode = 0
        matches
    }

    companion object {
        val Shared = VideoDecoderFallback { mimeType ->
            runCatching {
                MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, false, false).map { it.name }
            }.getOrDefault(emptyList())
        }
    }
}

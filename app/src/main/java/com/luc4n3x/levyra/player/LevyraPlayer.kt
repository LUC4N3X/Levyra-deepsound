package com.luc4n3x.levyra.player

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.luc4n3x.levyra.data.classifyPlaybackFailureReason
import com.luc4n3x.levyra.data.collections.CollectionAccessDeniedException
import com.luc4n3x.levyra.data.collections.isPersonalCollectionTrack
import com.luc4n3x.levyra.data.isTerminalPlaybackFailure
import com.luc4n3x.levyra.domain.LevyraAudioSettings
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.domain.VideoStallKind
import com.luc4n3x.levyra.domain.classifyVideoStall
import com.luc4n3x.levyra.domain.hasVideoPlaybackPayload
import com.luc4n3x.levyra.feature.radio.isLiveRadio
import com.luc4n3x.levyra.player.queue.PersistentQueueEngine
import com.luc4n3x.levyra.player.queue.offlineQueueFileUri
import com.luc4n3x.levyra.player.queue.playbackQueueIdentity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber

private const val MODE_HANDOFF_BACKWARD_SEEK_TOLERANCE_MS = 1_500L
private const val VIDEO_FIRST_FRAME_TIMEOUT_MS = 5_500L
internal const val LIVE_RADIO_STALL_TIMEOUT_MS = 20_000L
private const val LIVE_RADIO_STALL_MESSAGE = "Live radio stream stalled while buffering"

internal fun replacementStartPosition(
    sameTrack: Boolean,
    requestedPositionMs: Long,
    activePositionMs: Long,
    durationMs: Long,
    allowBackwardActivePosition: Boolean = false
): Long {
    val requested = requestedPositionMs.coerceAtLeast(0L)
    val active = activePositionMs.coerceAtLeast(0L)
    val ceiling = if (durationMs > 0L) (durationMs - 250L).coerceAtLeast(0L) else Long.MAX_VALUE
    val position = when {
        !sameTrack -> requested
        active >= ceiling -> requested
        allowBackwardActivePosition && active + MODE_HANDOFF_BACKWARD_SEEK_TOLERANCE_MS < requested -> active
        else -> maxOf(requested, active)
    }
    return position.coerceAtMost(ceiling)
}

internal const val INVALID_VIDEO_TRACK_ERROR = "Sorgente video priva di una traccia video"
internal const val VIDEO_WITHOUT_FRAMES_ERROR = "Decoder video senza fotogrammi renderizzati"

internal fun isVideoContentFailure(errorMessage: String): Boolean =
    errorMessage == INVALID_VIDEO_TRACK_ERROR || errorMessage == VIDEO_WITHOUT_FRAMES_ERROR

internal fun playbackStartPositionRequest(
    sameTrack: Boolean,
    resumePositionMs: Long,
    activePositionMs: Long
): Long = if (sameTrack) activePositionMs.coerceAtLeast(0L) else resumePositionMs.coerceAtLeast(0L)

internal fun reportedPlaybackPositionMs(
    currentPositionMs: Long,
    awaitedStartPositionMs: Long?,
    mediaItemCount: Int
): Long {
    val current = currentPositionMs.coerceAtLeast(0L)
    if (current > 0L || awaitedStartPositionMs == null || mediaItemCount == 0) return current
    return awaitedStartPositionMs.coerceAtLeast(0L)
}

internal fun isRecoverablePlaybackErrorCode(errorCode: Int): Boolean =
    errorCode == PlaybackException.ERROR_CODE_REMOTE_ERROR ||
        errorCode == PlaybackException.ERROR_CODE_TIMEOUT ||
        errorCode in 2000..2008 ||
        errorCode in 3001..3004 ||
        errorCode in 4001..4005

internal fun isAudioFallbackErrorCode(errorCode: Int): Boolean =
    errorCode == PlaybackException.ERROR_CODE_FAILED_RUNTIME_CHECK ||
        errorCode in PlaybackException.ERROR_CODE_DECODER_INIT_FAILED..PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED

internal fun serviceRecoveryAllowsVideo(errorCode: Int, screenVideoMode: Boolean?): Boolean =
    screenVideoMode ?: !isAudioFallbackErrorCode(errorCode)

internal fun videoModeAfterHandoff(
    screenVideoMode: Boolean,
    serviceRecovering: Boolean,
    playerFailed: Boolean,
    loadedVideoMode: Boolean
): Boolean = if (serviceRecovering || playerFailed) screenVideoMode else loadedVideoMode

internal fun playIntentAtRecoveryStart(
    recoveryInFlight: Boolean,
    savedIntent: Boolean,
    playWhenReady: Boolean
): Boolean = if (recoveryInFlight) savedIntent else playWhenReady

internal fun isRecoverableLiveRadioErrorCode(errorCode: Int): Boolean =
    errorCode != PlaybackException.ERROR_CODE_FAILED_RUNTIME_CHECK && errorCode !in 6000..7999

internal fun shouldRunDelayedVideoRecovery(
    expectedGeneration: Long,
    currentGeneration: Long,
    recoveryInFlight: Boolean,
    recoveryAttempts: Int
): Boolean =
    expectedGeneration == currentGeneration && !recoveryInFlight && recoveryAttempts < 3

internal fun shouldRunVideoFrameWatchdog(
    videoMode: Boolean,
    hasVideoPayload: Boolean,
    renderedVideoFrame: Boolean,
    surfaceAttached: Boolean,
    playbackReady: Boolean,
    playWhenReady: Boolean
): Boolean =
    videoMode &&
        hasVideoPayload &&
        !renderedVideoFrame &&
        surfaceAttached &&
        playbackReady &&
        playWhenReady

@UnstableApi
class LevyraPlayer(context: Context) {
    var onCompletion: (() -> Unit)? = null
    var onError: ((String) -> Unit)? = null
    var onRecoverableStreamError: ((Track, Long, Boolean, Boolean, String) -> Unit)? = null
    var onUnavailableRemoteTrack: ((Track) -> Unit)? = null
    var onPersonalCollectionError: ((Throwable?) -> Unit)? = null
    var onVideoStall: (() -> Unit)? = null

    var controller: MediaController? = null
    private val controllerFuture = MediaController.Builder(
        context,
        SessionToken(context, ComponentName(context, PlaybackService::class.java))
    ).buildAsync()
    private val queueEngine = PersistentQueueEngine.get(context.applicationContext)

    private var loadedTrack: Track? = null
    private var loadedStreamIdentity: String? = null
    private var loadedVideoMode = false
    var recoveryPlayIntent = false
        private set
    private var pendingPlayback: PendingPlayback? = null
    private var pendingStartPositionMs: Long? = null
    private var ignoreEndedFromManualStop = false
    private var completionClaimed = false
    private var recoveryInFlight = false
    private var recoveringLiveRadioId: String? = null
    private var recoveryAttempts = 0
    private var invalidVideoRecoveryJob: Job? = null
    private var videoFrameWatchdogJob: Job? = null
    private var liveRadioStallJob: Job? = null
    private var playbackGeneration = 0L
    private var observedServicePlayer: Player? = null
    private var videoSurfaceAttached = false
    private var renderedVideoFrame = false
    private var audioSettings = LevyraAudioSettings()
    private var audioNormalization: Boolean? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var sponsorJob: Job? = null
    private val sponsorSkipTracker = SponsorBlockSkipOnceTracker()
    private var lastSeekAtMs: Long? = null
    private var lastQualitySwitchAtMs: Long? = null
    private val itemReadyState = MutableStateFlow(false)
    val itemReady: StateFlow<Boolean> = itemReadyState.asStateFlow()
    private var itemReachedReady: Boolean
        get() = itemReadyState.value
        set(value) {
            itemReadyState.value = value
        }
    private var lastPlaybackState = Player.STATE_IDLE

    private val videoRenderListener = object : Player.Listener {
        override fun onRenderedFirstFrame() {
            renderedVideoFrame = true
            videoFrameWatchdogJob?.cancel()
            videoFrameWatchdogJob = null
        }

        override fun onSurfaceSizeChanged(width: Int, height: Int) {
            videoSurfaceAttached = width > 0 && height > 0
            if (videoSurfaceAttached) {
                scheduleVideoFrameWatchdog()
            } else {
                videoFrameWatchdogJob?.cancel()
                videoFrameWatchdogJob = null
            }
        }
    }

    init {
        scope.launch {
            PlaybackService.activePlayerFlow.collect { servicePlayer ->
                if (observedServicePlayer === servicePlayer) return@collect
                observedServicePlayer?.removeListener(videoRenderListener)
                observedServicePlayer = servicePlayer
                renderedVideoFrame = false
                videoSurfaceAttached = servicePlayer?.surfaceSize?.let { size ->
                    size.width > 0 && size.height > 0
                } == true
                servicePlayer?.addListener(videoRenderListener)
                if (videoSurfaceAttached) scheduleVideoFrameWatchdog()
            }
        }

        controllerFuture.addListener({
            val connected = runCatching { controllerFuture.get() }.getOrElse { error ->
                onError?.invoke(error.message?.takeIf { it.isNotBlank() } ?: "Servizio di riproduzione non disponibile")
                return@addListener
            }
            controller = connected
            PlaybackService.setUiRecoveryAvailable(true)
            connected.addListener(object : Player.Listener {
                override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                    val queueTrack = queueEngine.state.value.currentTrack ?: return
                    if (mediaItem?.mediaId != LevyraMediaItemFactory.metadataOnly(queueTrack).mediaId) return
                    val playingUri = mediaItem.localConfiguration?.uri?.toString().orEmpty()
                    val queuedFileUri = queueTrack.offlineQueueFileUri()
                    if (queuedFileUri != null && playingUri.isNotBlank() && playingUri != queuedFileUri) return
                    loadedVideoMode = mediaItem.mediaMetadata.extras
                        ?.getBoolean(PlaybackService.EXTRA_VIDEO_MODE, false) == true
                    loadedTrack = queueTrack.withPlayingUrls(
                        playingUri = playingUri,
                        videoMode = loadedVideoMode,
                        splitVideoUrl = mediaItem.mediaMetadata.extras
                            ?.getString(PlaybackService.EXTRA_VIDEO_URL)
                            .orEmpty()
                    )
                    val previousStreamIdentity = loadedStreamIdentity
                    loadedStreamIdentity = streamIdentity(mediaItem, loadedVideoMode)
                    if (previousStreamIdentity != loadedStreamIdentity) {
                        cancelLiveRadioStallWatchdog()
                        updateLiveRadioStallWatchdog(connected)
                    }
                    renderedVideoFrame = false
                    itemReachedReady = false
                    refreshVideoSurfaceState()
                    videoFrameWatchdogJob?.cancel()
                    videoFrameWatchdogJob = null
                    startSponsorBlockMonitor(queueTrack)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    val previousState = lastPlaybackState
                    lastPlaybackState = playbackState
                    if (playbackState == Player.STATE_READY) {
                        completionClaimed = false
                        itemReachedReady = true
                        scheduleVideoFrameWatchdog()
                    }
                    if (
                        loadedVideoMode &&
                        playbackState == Player.STATE_BUFFERING &&
                        previousState != Player.STATE_BUFFERING
                    ) {
                        val stallKind = classifyVideoStall(
                            nowMs = System.currentTimeMillis(),
                            reachedReady = itemReachedReady,
                            lastSeekAtMs = lastSeekAtMs,
                            lastQualitySwitchAtMs = lastQualitySwitchAtMs
                        )
                        if (stallKind == VideoStallKind.MID_PLAY) onVideoStall?.invoke()
                    }
                    updateLiveRadioStallWatchdog(connected)
                    if (playbackState != Player.STATE_ENDED) return
                    sponsorJob?.cancel()
                    sponsorJob = null
                    if (ignoreEndedFromManualStop || loadedTrack == null || loadedStreamIdentity == null || connected.mediaItemCount == 0) {
                        ignoreEndedFromManualStop = false
                        return
                    }
                    if (claimCompletion()) onCompletion?.invoke()
                }

                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    recoveryPlayIntent = playWhenReady
                    updateLiveRadioStallWatchdog(connected)
                    if (!playWhenReady) {
                        videoFrameWatchdogJob?.cancel()
                        videoFrameWatchdogJob = null
                        return
                    }
                    if (connected.playbackState == Player.STATE_READY) scheduleVideoFrameWatchdog()
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (NativeAudioIntegration.consumeRecoveredControllerError(error)) return
                    if (VideoDecoderFallback.Shared.consumeRecoveredControllerError(error)) return
                    if (ignoreEndedFromManualStop || connected.mediaItemCount == 0) return
                    if (PlaybackService.gentleWakeRuntimeStateFlow.value.active) return
                    val track = loadedTrack?.takeUnless { recoveryInFlight && it.id == recoveringLiveRadioId } ?: return
                    val message = cleanError(error)
                    if (isLocalPlayback(track) || track.isPersonalCollectionTrack()) {
                        failUnrecoverableSource(connected, track, error, message)
                        return
                    }
                    if (!recoverFailedStream(connected, track, error, message)) failLoadedStream(connected, message)
                }
            })
            pendingPlayback?.let { pending ->
                replaceSource(
                    track = pending.track,
                    positionMs = pending.positionMs,
                    videoMode = pending.videoMode,
                    playWhenReady = pending.playWhenReady
                )
            }
            pendingPlayback = null
        }, ContextCompat.getMainExecutor(context))
    }

    val isPlaying: Boolean
        get() = controller?.let { it.isPlaying || it.playWhenReady && it.playbackState == Player.STATE_BUFFERING }
            ?: pendingPlayback?.playWhenReady
            ?: false

    val isRendering: Boolean
        get() = controller?.isPlaying == true

    val playWhenReady: Boolean
        get() = controller?.playWhenReady ?: pendingPlayback?.playWhenReady ?: false

    val hasMediaItem: Boolean
        get() = (controller?.mediaItemCount ?: 0) > 0 || pendingPlayback != null

    private fun isRecoverablePlaybackFailure(track: Track, error: PlaybackException, message: String): Boolean {
        val cachedCopy = isPlaybackCacheOnlyUri(track.streamUrl)
        val terminalFailure = !cachedCopy && isTerminalPlaybackFailure(classifyPlaybackFailureReason(message))
        return if (track.isLiveRadio()) {
            isRecoverableLiveRadioErrorCode(error.errorCode) || isRecoverable(error)
        } else {
            !terminalFailure && (cachedCopy || isRecoverable(error))
        }
    }

    private fun startStreamRecovery(
        active: Player,
        track: Track,
        message: String,
        asAudio: Boolean = false
    ): Boolean {
        if (!asAudio && (recoveryInFlight || recoveryAttempts >= 3)) return false
        val callback = onRecoverableStreamError ?: return false
        if (asAudio) {
            loadedVideoMode = false
            recoveryAttempts = 0
        }
        recoveryPlayIntent = playIntentAtRecoveryStart(recoveryInFlight, recoveryPlayIntent, active.playWhenReady)
        recoveryInFlight = true
        recoveringLiveRadioId = track.id.takeIf { track.isLiveRadio() }
        recoveryAttempts++
        sponsorJob?.cancel()
        sponsorJob = null
        videoFrameWatchdogJob?.cancel()
        videoFrameWatchdogJob = null
        cancelLiveRadioStallWatchdog()
        Timber.i(
            "stream recovery start attempt=%d asAudio=%s playWhenReady=%s positionMs=%d",
            recoveryAttempts,
            asAudio,
            recoveryPlayIntent,
            active.currentPosition
        )
        callback(
            track,
            if (track.isLiveRadio()) 0L else active.currentPosition.coerceAtLeast(0L),
            loadedVideoMode,
            recoveryPlayIntent,
            message
        )
        return true
    }

    private fun recoverFailedStream(
        active: Player,
        track: Track,
        error: PlaybackException,
        message: String
    ): Boolean {
        if (isRecoverablePlaybackFailure(track, error, message) && startStreamRecovery(active, track, message)) return true
        return loadedVideoMode &&
            isAudioFallbackErrorCode(error.errorCode) &&
            startStreamRecovery(active, track, message, asAudio = true)
    }

    private fun failUnrecoverableSource(
        active: Player,
        track: Track,
        error: PlaybackException,
        message: String
    ) {
        recoveryInFlight = false
        recoveryAttempts = 0
        failLoadedStream(active, message)
        if (!track.isPersonalCollectionTrack()) return
        onPersonalCollectionError?.invoke(collectionDenial(error))
        if (isUnavailableRemoteResource(error)) onUnavailableRemoteTrack?.invoke(track)
    }

    private fun failLoadedStream(active: Player, message: String) {
        sponsorJob?.cancel()
        sponsorJob = null
        clearLoadedState()
        active.pause()
        onError?.invoke(message)
    }

    private fun updateLiveRadioStallWatchdog(active: Player) {
        val stalled = loadedTrack?.isLiveRadio() == true &&
            !PlaybackService.gentleWakeRuntimeStateFlow.value.active &&
            active.playWhenReady &&
            active.playbackState == Player.STATE_BUFFERING
        if (!stalled) {
            cancelLiveRadioStallWatchdog()
            return
        }
        if (liveRadioStallJob?.isActive == true) return
        val generation = playbackGeneration
        val identity = loadedStreamIdentity
        liveRadioStallJob = scope.launch {
            delay(LIVE_RADIO_STALL_TIMEOUT_MS)
            val current = controller ?: return@launch
            if (generation != playbackGeneration || identity != loadedStreamIdentity) return@launch
            if (recoveryInFlight || !current.playWhenReady || current.playbackState != Player.STATE_BUFFERING) return@launch
            if (PlaybackService.gentleWakeRuntimeStateFlow.value.active) return@launch
            val track = loadedTrack?.takeIf { it.isLiveRadio() } ?: return@launch
            liveRadioStallJob = null
            Timber.w("live radio stalled while buffering for %d ms", LIVE_RADIO_STALL_TIMEOUT_MS)
            if (!startStreamRecovery(current, track, LIVE_RADIO_STALL_MESSAGE)) {
                failLoadedStream(current, LIVE_RADIO_STALL_MESSAGE)
            }
        }
    }

    private fun cancelLiveRadioStallWatchdog() {
        liveRadioStallJob?.cancel()
        liveRadioStallJob = null
    }

    fun markRecoverySucceeded() {
        if (!recoveryInFlight) recoveryAttempts = 0
    }

    val positionMs: Long
        get() {
            val active = controller ?: return pendingPlayback?.positionMs ?: 0L
            return reportedPlaybackPositionMs(
                currentPositionMs = active.currentPosition,
                awaitedStartPositionMs = pendingStartPositionMs,
                mediaItemCount = active.mediaItemCount
            )
        }

    fun positionForTrack(track: Track): Long? = loadedTrack
        ?.takeIf { playbackQueueIdentity(it) == playbackQueueIdentity(track) }
        ?.let { positionMs }

    val bufferedPositionMs: Long
        get() = controller?.bufferedPosition?.coerceAtLeast(0L) ?: 0L

    val durationMs: Long
        get() {
            if (loadedTrack?.isLiveRadio() == true) return 0L
            val duration = controller?.duration ?: return 0L
            return if (duration == C.TIME_UNSET) 0L else duration.coerceAtLeast(0L)
        }

    fun play(track: Track, videoMode: Boolean = false, startPositionMs: Long = 0L) {
        require(track.streamUrl.isNotBlank()) { "Stream URL assente per ${track.title}" }
        recoveryPlayIntent = true
        invalidateDelayedVideoRecovery()
        val safeStartPositionMs = startPositionMs.coerceAtLeast(0L)
        val identity = streamIdentity(track, videoMode)
        val active = controller
        if (active == null) {
            pendingPlayback = PendingPlayback(track, safeStartPositionMs, videoMode, true)
            return
        }
        val sameTrack = isLoadedTrack(track)
        if (sameTrack && completionClaimed) seekTo(0L)
        ignoreEndedFromManualStop = false
        completionClaimed = false
        recoveryInFlight = false
        recoveryAttempts = 0
        applyPlaybackParameters(active)
        if (!sameTrack || loadedStreamIdentity != identity || loadedVideoMode != videoMode) {
            replaceSource(
                track = track,
                positionMs = playbackStartPositionRequest(
                    sameTrack = sameTrack,
                    resumePositionMs = safeStartPositionMs,
                    activePositionMs = active.currentPosition
                ),
                videoMode = videoMode,
                playWhenReady = true
            )
            return
        }
        active.playWhenReady = true
        active.play()
        startSponsorBlockMonitor(track)
        scheduleVideoFrameWatchdog()
    }

    fun selectVideoSubtitle(subtitleId: String?) {
        val active = controller ?: return
        val args = Bundle().apply {
            putString(PlaybackService.KEY_VIDEO_SUBTITLE_ID, subtitleId?.trim().orEmpty())
        }
        active.sendCustomCommand(
            SessionCommand(PlaybackService.ACTION_SET_VIDEO_SUBTITLE, Bundle.EMPTY),
            args
        )
    }

    private fun qualitySwitchTimestamp(
        sameTrack: Boolean,
        previousVideoMode: Boolean,
        videoMode: Boolean,
        recoveryReplacement: Boolean
    ): Long? {
        if (!sameTrack) return null
        if (!previousVideoMode) return null
        if (!videoMode) return null
        if (recoveryReplacement) return null
        return System.currentTimeMillis()
    }

    fun replaceSource(
        track: Track,
        positionMs: Long,
        videoMode: Boolean,
        playWhenReady: Boolean
    ) {
        require(track.streamUrl.isNotBlank()) { "Stream URL assente per ${track.title}" }
        invalidateDelayedVideoRecovery()
        val active = controller
        if (active == null) {
            pendingPlayback = PendingPlayback(track, positionMs.coerceAtLeast(0L), videoMode, playWhenReady)
            return
        }
        if (videoMode && !track.hasVideoPlaybackPayload()) {
            scheduleInvalidVideoRecovery(track, positionMs, playWhenReady)
            return
        }

        ignoreEndedFromManualStop = false
        completionClaimed = false
        val recoveryReplacement = recoveryInFlight
        recoveryInFlight = false
        if (!recoveryReplacement) recoveryAttempts = 0
        val sameTrack = isLoadedTrack(track)
        lastQualitySwitchAtMs = qualitySwitchTimestamp(
            sameTrack = sameTrack,
            previousVideoMode = loadedVideoMode,
            videoMode = videoMode,
            recoveryReplacement = recoveryReplacement
        )
        val startPositionMs = if (track.isLiveRadio()) {
            0L
        } else {
            replacementStartPosition(
                sameTrack = sameTrack,
                requestedPositionMs = positionMs,
                activePositionMs = if (active.mediaItemCount > 0) active.currentPosition else 0L,
                durationMs = track.durationMs,
                allowBackwardActivePosition = sameTrack && !recoveryReplacement
            )
        }
        val effectivePlayWhenReady = if (sameTrack && !recoveryReplacement && active.mediaItemCount > 0) {
            active.playWhenReady
        } else {
            playWhenReady
        }
        loadedTrack = track
        loadedStreamIdentity = streamIdentity(track, videoMode)
        loadedVideoMode = videoMode
        renderedVideoFrame = false
        itemReachedReady = false
        refreshVideoSurfaceState()
        videoFrameWatchdogJob?.cancel()
        videoFrameWatchdogJob = null
        PlaybackService.consumePreparedQueueNext(track.id)
        pendingStartPositionMs = startPositionMs.takeIf { it > 0L }
        applyPlaybackParameters(active)
        active.playWhenReady = effectivePlayWhenReady
        active.setMediaItem(LevyraMediaItemFactory.build(track, videoMode), startPositionMs)
        active.prepare()
        if (effectivePlayWhenReady) active.play() else active.pause()
        startSponsorBlockMonitor(track)
        scheduleVideoFrameWatchdog()
    }

    fun failRecovery(message: String) {
        invalidateDelayedVideoRecovery()
        recoveryInFlight = false
        recoveryAttempts = 0
        sponsorJob?.cancel()
        sponsorJob = null
        clearLoadedState()
        controller?.pause()
        onError?.invoke(message)
    }

    fun deferRecoveryToService(screenVideoMode: Boolean): Boolean {
        recoveryInFlight = false
        loadedVideoMode = PlaybackService.recoveryVideoMode(screenVideoMode)
        controller?.takeIf { recoveryPlayIntent && !it.playWhenReady }?.play()
        Timber.i(
            "stream recovery deferred to service playWhenReady=%s",
            controller?.playWhenReady
        )
        return loadedVideoMode
    }

    fun claimCompletion(): Boolean {
        if (completionClaimed) return false
        completionClaimed = true
        return true
    }

    fun pause() {
        recoveryPlayIntent = false
        videoFrameWatchdogJob?.cancel()
        videoFrameWatchdogJob = null
        val active = controller
        if (active != null) {
            active.pause()
        } else {
            pendingPlayback = pendingPlayback?.copy(playWhenReady = false)
        }
    }

    fun stop() {
        invalidateDelayedVideoRecovery()
        ignoreEndedFromManualStop = true
        recoveryInFlight = false
        recoveryAttempts = 0
        sponsorJob?.cancel()
        sponsorJob = null
        clearLoadedState()
        pendingPlayback = null
        controller?.let {
            it.pause()
            it.clearMediaItems()
        }
    }

    fun seekTo(positionMs: Long) {
        if (loadedTrack?.isLiveRadio() == true) return
        val safePositionMs = positionMs.coerceAtLeast(0L)
        pendingStartPositionMs = null
        lastSeekAtMs = System.currentTimeMillis()
        completionClaimed = false
        val active = controller
        if (active != null) {
            active.seekTo(safePositionMs)
        } else {
            pendingPlayback = pendingPlayback?.copy(positionMs = safePositionMs)
        }
    }

    fun setSpeed(speed: Float) {
        setPlayback(speed, audioSettings.pitch)
    }

    fun setPlayback(speed: Float, pitch: Float) {
        audioSettings = audioSettings.copy(
            playbackSpeed = speed.coerceIn(0.5f, 2f),
            pitch = pitch.coerceIn(0.5f, 2f)
        ).normalized()
        controller?.let { applyPlaybackParameters(it) }
        audioNormalization?.let { normalization ->
            PlaybackService.applyPremiumAudioSettings(audioSettings, normalization)
        }
    }

    fun setPremiumAudioSettings(
        settings: LevyraAudioSettings,
        audioNormalization: Boolean
    ) {
        this.audioNormalization = audioNormalization
        audioSettings = settings.normalized()
        controller?.let { applyPlaybackParameters(it) }
        PlaybackService.applyPremiumAudioSettings(audioSettings, audioNormalization)
    }

    fun setVolume(volume: Float) {
        val safeVolume = volume.coerceIn(0f, 1f)
        controller?.let { active ->
            runCatching {
                active.javaClass.getMethod("setVolume", Float::class.javaPrimitiveType).invoke(active, safeVolume)
            }
        }
        PlaybackService.activePlayer?.let { active ->
            runCatching {
                active.javaClass.getMethod("setVolume", Float::class.javaPrimitiveType).invoke(active, safeVolume)
            }
        }
    }

    fun setSkipSilence(enabled: Boolean) {
        PlaybackService.activePlayer?.let { active ->
            runCatching {
                active.javaClass.getMethod("setSkipSilenceEnabled", Boolean::class.javaPrimitiveType).invoke(active, enabled)
            }
        }
    }

    fun release() {
        PlaybackService.setUiRecoveryAvailable(false)
        invalidateDelayedVideoRecovery()
        observedServicePlayer?.removeListener(videoRenderListener)
        observedServicePlayer = null
        sponsorJob?.cancel()
        sponsorJob = null
        scope.cancel()
        controller?.release()
        controller = null
        MediaController.releaseFuture(controllerFuture)
    }

    private fun scheduleInvalidVideoRecovery(track: Track, positionMs: Long, playWhenReady: Boolean) {
        if (recoveryInFlight || recoveryAttempts >= 3) {
            onError?.invoke("Sorgente video non valida")
            return
        }
        val callback = onRecoverableStreamError ?: run {
            onError?.invoke("Sorgente video non valida")
            return
        }
        val generation = playbackGeneration
        recoveryPlayIntent = playWhenReady
        invalidVideoRecoveryJob?.cancel()
        invalidVideoRecoveryJob = scope.launch {
            delay(1L)
            if (!shouldRunDelayedVideoRecovery(generation, playbackGeneration, recoveryInFlight, recoveryAttempts)) {
                return@launch
            }
            recoveryInFlight = true
            recoveryAttempts++
            callback(
                track,
                positionMs.coerceAtLeast(0L),
                true,
                recoveryPlayIntent,
                INVALID_VIDEO_TRACK_ERROR
            )
        }
    }

    private fun scheduleVideoFrameWatchdog() {
        videoFrameWatchdogJob?.cancel()
        val active = controller ?: return
        val track = loadedTrack ?: return
        val identity = loadedStreamIdentity ?: return
        val generation = playbackGeneration
        val surfaceAttached = refreshVideoSurfaceState()
        if (
            !shouldRunVideoFrameWatchdog(
                videoMode = loadedVideoMode,
                hasVideoPayload = track.hasVideoPlaybackPayload(),
                renderedVideoFrame = renderedVideoFrame,
                surfaceAttached = surfaceAttached,
                playbackReady = active.playbackState == Player.STATE_READY,
                playWhenReady = active.playWhenReady
            )
        ) {
            return
        }

        videoFrameWatchdogJob = scope.launch {
            delay(VIDEO_FIRST_FRAME_TIMEOUT_MS)
            val current = controller ?: return@launch
            if (generation != playbackGeneration) return@launch
            if (!loadedVideoMode || loadedStreamIdentity != identity || loadedTrack?.id != track.id) return@launch
            if (
                !shouldRunVideoFrameWatchdog(
                    videoMode = loadedVideoMode,
                    hasVideoPayload = track.hasVideoPlaybackPayload(),
                    renderedVideoFrame = renderedVideoFrame,
                    surfaceAttached = refreshVideoSurfaceState(),
                    playbackReady = current.playbackState == Player.STATE_READY,
                    playWhenReady = current.playWhenReady
                )
            ) {
                return@launch
            }
            if (recoveryInFlight || recoveryAttempts >= 3) return@launch
            val callback = onRecoverableStreamError ?: return@launch

            recoveryInFlight = true
            recoveryAttempts++
            val playWhenReadyBeforeRecovery = current.playWhenReady
            sponsorJob?.cancel()
            sponsorJob = null
            current.pause()
            recoveryPlayIntent = playWhenReadyBeforeRecovery
            callback(
                track,
                current.currentPosition.coerceAtLeast(0L),
                true,
                playWhenReadyBeforeRecovery,
                VIDEO_WITHOUT_FRAMES_ERROR
            )
        }
    }

    private fun invalidateDelayedVideoRecovery() {
        playbackGeneration++
        invalidVideoRecoveryJob?.cancel()
        invalidVideoRecoveryJob = null
        videoFrameWatchdogJob?.cancel()
        videoFrameWatchdogJob = null
        cancelLiveRadioStallWatchdog()
    }

    private fun refreshVideoSurfaceState(): Boolean {
        val size = observedServicePlayer?.surfaceSize
        if (size != null && size.width > 0 && size.height > 0) {
            videoSurfaceAttached = true
        }
        return videoSurfaceAttached
    }

    private fun startSponsorBlockMonitor(track: Track) {
        sponsorJob?.cancel()
        sponsorJob = null
        val segments = track.sponsorSegments
        if (segments.isEmpty()) {
            sponsorSkipTracker.reset()
            return
        }
        val mediaKey = track.id
        sponsorSkipTracker.bind(mediaKey)
        sponsorJob = scope.launch {
            while (isActive) {
                if (isPlaying) {
                    sponsorSkipTracker.planSkip(mediaKey, positionMs, segments)?.let(::seekTo)
                }
                delay(500L)
            }
        }
    }

    private fun applyPlaybackParameters(active: Player) {
        active.setPlaybackParameters(PlaybackParameters(audioSettings.playbackSpeed, audioSettings.pitch))
    }

    private fun clearLoadedState() {
        sponsorSkipTracker.reset()
        pendingStartPositionMs = null
        loadedTrack = null
        loadedStreamIdentity = null
        loadedVideoMode = false
        renderedVideoFrame = false
        videoSurfaceAttached = false
        invalidVideoRecoveryJob?.cancel()
        invalidVideoRecoveryJob = null
        videoFrameWatchdogJob?.cancel()
        videoFrameWatchdogJob = null
        cancelLiveRadioStallWatchdog()
    }

    private fun isLoadedTrack(track: Track): Boolean = loadedTrack?.let {
        it.id == track.id && it.offlineQueueFileUri() == track.offlineQueueFileUri()
    } == true

    private fun streamIdentity(track: Track, videoMode: Boolean): String {
        return buildString {
            append(track.streamUrl)
            append('|')
            append(if (videoMode) track.videoStreamUrl else "")
            append('|')
            append(videoMode)
        }
    }

    private fun streamIdentity(mediaItem: androidx.media3.common.MediaItem, videoMode: Boolean): String {
        return buildString {
            append(mediaItem.localConfiguration?.uri?.toString().orEmpty())
            append('|')
            append(
                if (videoMode) {
                    mediaItem.mediaMetadata.extras?.getString(PlaybackService.EXTRA_VIDEO_URL).orEmpty()
                } else {
                    ""
                }
            )
            append('|')
            append(videoMode)
        }
    }

    private fun isLocalPlayback(track: Track): Boolean {
        val stream = track.streamUrl.trim()
        return track.source.equals("Offline", ignoreCase = true) ||
            stream.startsWith("content://", ignoreCase = true) ||
            stream.startsWith("file://", ignoreCase = true)
    }

    private fun isUnavailableRemoteResource(error: PlaybackException): Boolean =
        error.findCause<HttpDataSource.InvalidResponseCodeException> { it.responseCode in UNAVAILABLE_REMOTE_CODES } != null

    private fun collectionDenial(error: PlaybackException): Throwable? =
        error.findCause<CollectionAccessDeniedException>()

    private fun isRecoverable(error: PlaybackException): Boolean {
        var current: Throwable? = error
        while (current != null) {
            if (current is HttpDataSource.InvalidResponseCodeException && current.responseCode in setOf(403, 404, 410, 416, 429, 500, 502, 503, 504)) {
                return true
            }
            val next = current.cause
            if (next === current) break
            current = next
        }
        return isRecoverablePlaybackErrorCode(error.errorCode)
    }

    private fun cleanError(error: PlaybackException): String {
        var current: Throwable? = error
        var root: Throwable = error
        while (current != null) {
            root = current
            val next = current.cause
            if (next === current) break
            current = next
        }
        return root.message?.takeIf { it.isNotBlank() } ?: error.message ?: "Riproduzione non riuscita"
    }

    private data class PendingPlayback(
        val track: Track,
        val positionMs: Long,
        val videoMode: Boolean,
        val playWhenReady: Boolean
    )
}

internal fun Track.withPlayingUrls(playingUri: String, videoMode: Boolean, splitVideoUrl: String): Track = when {
    playingUri.isBlank() -> this
    videoMode -> copy(streamUrl = playingUri, videoStreamUrl = splitVideoUrl.ifBlank { playingUri })
    else -> copy(streamUrl = playingUri)
}

private const val MAX_ERROR_CAUSE_DEPTH = 8
private val UNAVAILABLE_REMOTE_CODES = setOf(401, 403, 404, 410)

private inline fun <reified T : Throwable> Throwable.findCause(predicate: (T) -> Boolean = { true }): T? {
    var current: Throwable? = this
    var depth = 0
    while (current != null && depth < MAX_ERROR_CAUSE_DEPTH) {
        if (current is T && predicate(current)) return current
        val next = current.cause
        if (next === current) break
        current = next
        depth++
    }
    return null
}

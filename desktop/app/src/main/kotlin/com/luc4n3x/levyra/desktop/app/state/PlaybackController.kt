package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.core.storage.AudioVersionStore
import com.luc4n3x.levyra.desktop.core.storage.ContentFilterStore
import com.luc4n3x.levyra.desktop.core.storage.reasonFor
import com.luc4n3x.levyra.domain.AudioQualityTier
import com.luc4n3x.levyra.domain.ContentFilterRules
import com.luc4n3x.levyra.domain.HighQualityAudioMode
import com.luc4n3x.levyra.domain.audioQualityTier
import com.luc4n3x.levyra.domain.expectedStreamTier
import com.luc4n3x.levyra.domain.savedCopyTier
import com.luc4n3x.levyra.ui.i18n.aiMusicFilterCopy
import com.luc4n3x.levyra.desktop.app.DesktopDiagnostics
import com.luc4n3x.levyra.desktop.core.catalog.CatalogRepository
import com.luc4n3x.levyra.desktop.core.extractor.ExtractorRateLimitException
import com.luc4n3x.levyra.desktop.core.localmusic.LocalMediaSource
import com.luc4n3x.levyra.desktop.core.localmusic.resolveLocalFile
import com.luc4n3x.levyra.desktop.core.model.DesktopSettings
import com.luc4n3x.levyra.desktop.core.model.AudioQuality
import com.luc4n3x.levyra.desktop.core.model.SleepTimerMode
import com.luc4n3x.levyra.desktop.core.model.SleepTimerState
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.sponsorblock.SponsorBlockRepository
import com.luc4n3x.levyra.desktop.core.sponsorblock.SponsorSegment
import com.luc4n3x.levyra.desktop.core.sponsorblock.SponsorSkipTracker
import com.luc4n3x.levyra.desktop.core.storage.LibraryStore
import com.luc4n3x.levyra.desktop.core.storage.ListeningEventRecord
import com.luc4n3x.levyra.desktop.core.storage.SessionData
import com.luc4n3x.levyra.desktop.core.storage.SessionStore
import com.luc4n3x.levyra.desktop.core.storage.SettingsStore
import com.luc4n3x.levyra.desktop.core.storage.isYoutubeDownload
import com.luc4n3x.levyra.desktop.core.stream.ResolvedAudio
import com.luc4n3x.levyra.desktop.core.stream.StreamResolver
import com.luc4n3x.levyra.desktop.player.AudioOutputDevice
import com.luc4n3x.levyra.desktop.player.AudioPlayer
import com.luc4n3x.levyra.desktop.player.AudioPlayerUnavailableException
import com.luc4n3x.levyra.desktop.player.CrossfadePlanner
import com.luc4n3x.levyra.desktop.player.PlaybackStatus
import com.luc4n3x.levyra.desktop.player.PlayerEvent
import com.luc4n3x.levyra.desktop.player.PlayerQueue
import com.luc4n3x.levyra.desktop.player.PrefetchPlanner
import com.luc4n3x.levyra.desktop.player.RepeatMode
import com.luc4n3x.levyra.desktop.player.playbackQueueKey
import com.luc4n3x.levyra.feature.relay.RelayCommand
import com.luc4n3x.levyra.feature.relay.RelayPlayerState
import com.luc4n3x.levyra.feature.relay.RelayRepeat
import com.luc4n3x.levyra.feature.relay.fittingIn
import com.luc4n3x.levyra.feature.relay.holdsMostOf
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class PlaybackUiState(
    val queue: PlayerQueue = PlayerQueue(),
    val status: PlaybackStatus = PlaybackStatus.IDLE,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Int = 80,
    val muted: Boolean = false,
    val speed: Float = DesktopSettings.DEFAULT_SPEED,
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val sleepRemainingMs: Long = 0L,
    val streamLabel: String = "",
    val preparingTrackId: String = "",
    val unavailableReason: String = ""
) {
    val current: Track? get() = queue.current
    val isPlaying: Boolean get() = status == PlaybackStatus.PLAYING
    val isBusy: Boolean get() = preparingTrackId.isNotEmpty() || status == PlaybackStatus.BUFFERING
    val playbackRequested: Boolean
        get() = status == PlaybackStatus.PLAYING || status == PlaybackStatus.BUFFERING || status == PlaybackStatus.OPENING
}

enum class QueueStart { PLAY, SHUFFLE, ENQUEUE }

class PlaybackController(
    private val scope: CoroutineScope,
    private val resolver: StreamResolver,
    private val catalog: CatalogRepository,
    private val settingsStore: SettingsStore,
    private val libraryStore: LibraryStore,
    private val sessionStore: SessionStore,
    private val sponsorBlock: SponsorBlockRepository,
    private val playerFactory: () -> AudioPlayer,
    private val findLibraryFile: suspend (Track) -> LocalMediaSource? = { null },
    private val findDownload: suspend (Track) -> LocalMediaSource? = { null },
    private val contentFilter: ContentFilterStore? = null,
    private val audioVersions: AudioVersionStore? = null,
    elapsedMillis: () -> Long = { System.nanoTime() / 1_000_000L }
) {
    private val internalState = MutableStateFlow(
        PlaybackUiState(
            volume = settingsStore.current.volume,
            speed = DesktopSettings.normalizeSpeed(settingsStore.current.playbackSpeed),
            queue = PlayerQueue(repeat = RepeatMode.OFF)
        )
    )
    private val messageFlow = MutableSharedFlow<String>(extraBufferCapacity = 16)
    private val seekFlow = MutableSharedFlow<Long>(extraBufferCapacity = 16,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST)
    val seekEvents = seekFlow.asSharedFlow()
    private val outputDevicesState = MutableStateFlow<List<AudioOutputDevice>>(emptyList())
    private val outputDeviceMissingState = MutableStateFlow(false)

    private val playerScope = CoroutineScope(scope.coroutineContext + SupervisorJob())
    private val queueExtensions = SupervisorJob(scope.coroutineContext[Job])
    private val transitionLock = Any()
    private val sponsorSkipTracker = SponsorSkipTracker()
    private val listenTracker = ListenTracker(elapsedMillis)
    private val unsavedListens = UnsavedListens(libraryStore::updateListenedTime)
    private val sponsorSegments = AtomicReference<List<SponsorSegment>>(emptyList())

    private var player: AudioPlayer? = null
    private val playerLock = Any()
    private val shutdownRequested = AtomicBoolean(false)
    private var companionPlayer: AudioPlayer? = null
    private var transitionJob: Job? = null
    private var transitionEventJob: Job? = null
    private var prepareJob: Job? = null
    private var preparedTrackId: String = ""
    private var preparedTransitionMs: Long = 0L
    private var preparedStreamLabel: String = ""
    private var preparedCopy: LocalMediaSource? = null
    private var preparedFromProvider = false
    private var preparedVersionId = ""
    @Volatile private var playingLibraryTrackId = ""
    @Volatile private var playingCopy: LocalMediaSource? = null
    @Volatile private var playingFromProvider = false
    @Volatile private var playingVersionId = ""
    @Volatile private var rejectedLibraryTrackId = ""
    @Volatile private var rejectedCopyUrl = ""
    @Volatile private var failedStreamTrackId = ""
    @Volatile private var silentPositionMs = 0L
    @Volatile private var streamHeard = false
    @Volatile private var rejectedHandoffTrackId = ""
    @Volatile private var rejectedHandoffCopyUrl = ""
    private var handoffAttemptedTrackId: String = ""
    private var transitionActive: Boolean = false
    private var outgoingFinishedDuringTransition = false
    private var playbackJob: Job? = null
    private var eventJob: Job? = null
    private var sponsorJob: Job? = null
    private var persistJob: Job? = null
    private var prefetchJob: Job? = null
    private var sleepJob: Job? = null
    private var outputDeviceJob: Job? = null
    private var prefetchedTrackId: String = ""
    private var retriedTrackId: String = ""
    private val playbackGeneration = AtomicLong()
    private var recoveryPending: Boolean = false
    private var consecutiveFailures: Int = 0
    private var pendingResumeMs: Long = 0L
    private var lastAudibleVolume: Int = settingsStore.current.volume.takeIf { it > 0 } ?: DEFAULT_VOLUME

    @Volatile var relayRouter: RelayRouter? = null
    private val manualPicks = LinkedHashSet<String>()
    @Volatile private var lastFilterNoticeAtMs = Long.MIN_VALUE
    private val skipFiltered: (Track) -> Boolean = { track -> isContentFiltered(track) }
    private val routingBypassed = ThreadLocal<Boolean>()

    val state: StateFlow<PlaybackUiState> = internalState.asStateFlow()
    val messages: SharedFlow<String> = messageFlow.asSharedFlow()
    val audioOutputDevices: StateFlow<List<AudioOutputDevice>> = outputDevicesState.asStateFlow()
    val audioOutputDeviceMissing: StateFlow<Boolean> = outputDeviceMissingState.asStateFlow()

    init {
        contentFilter?.let { store ->
            playerScope.launch {
                var previous: ContentFilterRules? = null
                store.rules.collect { rules ->
                    val before = previous
                    previous = rules
                    if (before != null) {
                        skipCurrentIfNewlyFiltered(before, rules)
                        dropFilteredHandoff()
                    }
                }
            }
        }
        playerScope.launch {
            settingsStore.settings
                .map { it.equalizer }
                .distinctUntilChanged()
                .collect { equalizer ->
                    player?.applyEqualizer(equalizer.enabled, equalizer.preamp, equalizer.amps)
                    companionPlayer?.applyEqualizer(equalizer.enabled, equalizer.preamp, equalizer.amps)
                }
        }
        playerScope.launch {
            settingsStore.settings
                .map { DesktopSettings.normalizeSpeed(it.playbackSpeed) }
                .distinctUntilChanged()
                .collect { speed ->
                    applySpeed(speed)
                    companionPlayer?.setSpeed(speed)
                }
        }
        playerScope.launch {
            settingsStore.settings
                .map { it.audioOutputDeviceId }
                .distinctUntilChanged()
                .collect { deviceId ->
                    cancelTransition()
                    outputDeviceMissingState.value = false
                    player?.applyOutputDevice(deviceId)
                    companionPlayer?.applyOutputDevice(deviceId)
                }
        }
        playerScope.launch {
            settingsStore.settings
                .map { it.headphoneSpatializationEnabled }
                .distinctUntilChanged()
                .collect { enabled ->
                    cancelTransition()
                    player?.applyHeadphoneSpatialization(enabled)
                    companionPlayer?.applyHeadphoneSpatialization(enabled)
                    outputDevicesState.value = emptyList()
                    outputDeviceMissingState.value = false
                    refreshAudioOutputDevices()
                }
        }
        playerScope.launch {
            settingsStore.settings
                .map { Triple(it.preferLocalAudio, it.preferOnlineAudio, it.highestQualityAudio) }
                .distinctUntilChanged()
                .collect { cancelTransition(onlyIfIdle = true) }
        }
        playerScope.launch {
            settingsStore.settings
                .map { it.sponsorBlock }
                .distinctUntilChanged()
                .collect { enabled ->
                    if (enabled) {
                        internalState.value.queue.current?.let(::startSponsorBlockWatch)
                    } else {
                        clearSponsorBlockWatch()
                    }
                }
        }
    }

    fun refreshAudioOutputDevices(createEngine: Boolean = false) {
        playerScope.launch {
            val active = if (createEngine) ensurePlayer() else player
            if (active == null) return@launch
            val devices = runCatching { active.outputDevices() }.getOrDefault(emptyList())
            if (devices.isNotEmpty() || settingsStore.current.headphoneSpatializationEnabled) {
                outputDevicesState.value = devices
                outputDeviceMissingState.value = isSelectedOutputDeviceMissing(devices)
            }
        }
    }

    fun restoreSession() {
        val session = sessionStore.read()
        if (session.queue.isEmpty()) return
        val queue = PlayerQueue(
            items = session.queue,
            original = session.queue,
            index = session.index.coerceIn(0, session.queue.lastIndex),
            shuffle = session.shuffle,
            repeat = RepeatMode.fromName(session.repeat)
        )
        pendingResumeMs = session.positionMs.coerceAtLeast(0L)
        internalState.update { state ->
            state.copy(
                queue = queue,
                positionMs = pendingResumeMs,
                durationMs = queue.current?.durationMs ?: 0L
            )
        }
        val restored = queue.current ?: return
        prefetchedTrackId = restored.id
        prefetchJob = playerScope.launch {
            ensurePlayer()
            if (!restored.isLocalFile) prewarm(restored)
        }
    }

    fun <T> local(block: () -> T): T {
        val previous = routingBypassed.get()
        routingBypassed.set(true)
        try {
            return block()
        } finally {
            routingBypassed.set(previous)
        }
    }

    private fun routeRemote(command: (RelayPlayerState) -> RelayCommand): Boolean =
        routingBypassed.get() != true && relayRouter?.route(command) == true

    private fun routeRemotePlay(tracks: List<Track>, index: Int): Boolean =
        routingBypassed.get() != true && relayRouter?.routePlay(tracks, index) == true

    private fun routeRemoteEnqueue(tracks: List<Track>, next: Boolean): Boolean =
        tracks.none { it.isLocalFile } &&
            routeRemote { RelayCommand.Enqueue(tracks.take(RelayPlayerState.MAX_QUEUE).map(::relayTrackOf), next) }

    fun adoptSession(tracks: List<Track>, index: Int, positionMs: Long, shuffle: Boolean, repeat: RepeatMode, play: Boolean) {
        val unique = tracks.distinctBy { it.playbackQueueKey }
        if (unique.isEmpty()) return
        val currentKey = tracks.getOrNull(index)?.playbackQueueKey
        val queue = PlayerQueue(
            items = unique,
            original = unique,
            index = unique.indexOfFirst { it.playbackQueueKey == currentKey }.coerceAtLeast(0),
            shuffle = shuffle,
            repeat = repeat
        )
        val start = positionMs.coerceAtLeast(0L)
        resetManualPicks()
        internalState.update { state -> state.copy(queue = queue) }
        if (play) {
            startCurrent(start)
            return
        }
        playbackGeneration.incrementAndGet()
        cancelTransition()
        playbackJob?.cancel()
        player?.stop()
        saveListenedTime(listenTracker.finish())
        pendingResumeMs = start
        internalState.update { state ->
            state.copy(status = PlaybackStatus.IDLE, positionMs = start, durationMs = queue.current?.durationMs ?: 0L, preparingTrackId = "")
        }
        persistSession()
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        abandonQueueExtensions()
        if (routeRemotePlay(tracks, startIndex)) return
        resetManualPicks()
        markManualPick(tracks.getOrNull(startIndex.coerceIn(0, tracks.lastIndex)))
        val queue = internalState.value.queue.replace(tracks, startIndex)
        internalState.update { state -> state.copy(queue = queue) }
        startSelected()
    }

    fun playTrack(track: Track) = playTracks(listOf(track))

    fun playShuffled(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        abandonQueueExtensions()
        if (routeRemotePlay(tracks.shuffled(), 0)) return
        resetManualPicks()
        val shuffled = internalState.value.queue.copy(shuffle = true).replace(tracks, startIndex)
        internalState.update { state -> state.copy(queue = shuffled) }
        startSelected()
    }

    fun enqueueNext(tracks: List<Track>) {
        if (routeRemoteEnqueue(tracks, next = true)) return
        if (tracks.size == 1) markManualPick(tracks.first())
        cancelTransition()
        val queue = internalState.value.queue
        val wasEmpty = queue.isEmpty
        internalState.update { state -> state.copy(queue = queue.enqueueNext(tracks)) }
        if (wasEmpty) startSelected() else persistSession()
    }

    fun enqueueLast(tracks: List<Track>) {
        if (routeRemoteEnqueue(tracks, next = false)) return
        if (tracks.size == 1) markManualPick(tracks.first())
        cancelTransition()
        val queue = internalState.value.queue
        val wasEmpty = queue.isEmpty
        internalState.update { state -> state.copy(queue = queue.enqueueLast(tracks)) }
        if (wasEmpty) startSelected() else persistSession()
    }

    fun startQueue(tracks: List<Track>, start: QueueStart, index: Int, remaining: suspend () -> List<Track>) {
        val device = relayRouter?.controlledDeviceId
        if (device == null || relayRouter?.remoteState?.checksContinuations == true) {
            begin(tracks, start, index)
            extendQueue(tracks, start, remaining)
            return
        }
        if (start != QueueStart.ENQUEUE) abandonQueueExtensions()
        scope.launch(queueExtensions) {
            val whole = tracks + withTimeoutOrNull(WHOLE_QUEUE_WAIT_MS) { remaining() }.orEmpty()
            if (relayRouter?.controlledDeviceId == device) begin(whole, start, index)
        }
    }

    private fun begin(tracks: List<Track>, start: QueueStart, index: Int) {
        when (start) {
            QueueStart.PLAY -> playTracks(tracks, index)
            QueueStart.SHUFFLE -> {
                playShuffled(tracks, index)
                routeRemote { RelayCommand.Shuffle(true) }
            }
            QueueStart.ENQUEUE -> enqueueLast(tracks)
        }
    }

    fun extendQueue(started: List<Track>, start: QueueStart, remaining: suspend () -> List<Track>) {
        val startedOn = relayRouter?.controlledDeviceId
        scope.launch(queueExtensions) {
            val added = remaining()
            if (added.isEmpty() || continueRemoteQueue(started, added, start, startedOn)) return@launch
            continueLocalQueue(started, added, mix = start != QueueStart.ENQUEUE)
        }
    }

    private suspend fun continueRemoteQueue(started: List<Track>, added: List<Track>, start: QueueStart, startedOn: String?): Boolean {
        val router = relayRouter ?: return false
        val startedIds = started.mapTo(hashSetOf()) { relayTrackOf(it).id }
        val songs = added.map(::relayTrackOf)
        repeat(REMOTE_QUEUE_ATTEMPTS) {
            var remote = RelayPlayerState()
            if (!router.awaitRemote { remote = it; it.checksContinuations && it.queue.holdsMostOf(startedIds) }) return false
            if (startedOn != null && router.controlledDeviceId != startedOn) return false
            val tracks = songs.fittingIn(remote.queue, remote.maxQueue).ifEmpty { return true }
            routeRemote {
                RelayCommand.Enqueue(
                    tracks = if (start == QueueStart.SHUFFLE) tracks.shuffled() else tracks,
                    next = false,
                    continues = startedIds.toList(),
                    mix = start != QueueStart.ENQUEUE
                )
            }
            val sentIds = tracks.mapTo(hashSetOf()) { it.id }
            val settled = withTimeoutOrNull(REMOTE_QUEUE_CONFIRM_MS) {
                router.awaitRemote { state -> state.queue.any { it.id in sentIds } || !state.queue.holdsMostOf(startedIds) }
            }
            if (settled == true) return true
        }
        return true
    }

    private fun abandonQueueExtensions() {
        if (routingBypassed.get() != true) queueExtensions.cancelChildren()
    }

    fun continueLocalQueue(started: List<Track>, added: List<Track>, mix: Boolean) {
        val current = internalState.value.queue
        if (current.continueFrom(started, added, mix) === current) return
        cancelTransition()
        internalState.update { state -> state.copy(queue = state.queue.continueFrom(started, added, mix)) }
        persistSession()
    }

    fun jumpTo(position: Int) {
        if (routeRemote { RelayCommand.Jump(position) }) return
        val queue = internalState.value.queue.jumpTo(position)
        if (queue == internalState.value.queue && internalState.value.status != PlaybackStatus.IDLE) return
        markManualPick(queue.current)
        internalState.update { state -> state.copy(queue = queue) }
        startSelected()
    }

    fun removeFromQueue(position: Int) {
        if (routeRemote { RelayCommand.Remove(position) }) return
        cancelTransition()
        val previous = internalState.value.queue
        val playingRemoved = position == previous.index
        val queue = previous.removeAt(position)
        internalState.update { state -> state.copy(queue = queue) }
        when {
            queue.isEmpty -> stop()
            playingRemoved -> startCurrent(0L)
            else -> persistSession()
        }
    }

    fun clearQueue() {
        abandonQueueExtensions()
        if (routeRemote { RelayCommand.ClearQueue }) return
        cancelTransition()
        internalState.update { state -> state.copy(queue = state.queue.clear()) }
        stop()
    }

    fun togglePlayPause() {
        if (routeRemote { remote -> if (remote.playing) RelayCommand.Pause else RelayCommand.Play }) return
        val current = internalState.value
        if (current.queue.isEmpty) return
        when (current.status) {
            PlaybackStatus.PLAYING, PlaybackStatus.BUFFERING, PlaybackStatus.OPENING -> pauseLocalPlayback()

            PlaybackStatus.PAUSED -> {
                if (current.queue.current?.let(skipFiltered) == true) {
                    startSelected()
                } else if (recoveryPending || current.preparingTrackId.isNotEmpty()) {
                    startCurrent(
                        current.positionMs,
                        recovering = rejectedLibraryTrackId == current.current?.id,
                        samePlay = true
                    )
                } else {
                    player?.resume()
                    internalState.update { state -> state.copy(status = PlaybackStatus.PLAYING) }
                }
            }

            PlaybackStatus.IDLE, PlaybackStatus.ENDED, PlaybackStatus.FAILED -> {
                if (current.queue.current?.let(skipFiltered) == true) startSelected() else startCurrent(pendingResumeMs)
            }
        }
    }

    fun play() {
        if (routeRemote { RelayCommand.Play }) return
        if (!internalState.value.playbackRequested) togglePlayPause()
    }

    fun pause() {
        if (!routeRemote { RelayCommand.Pause }) pauseLocalPlayback()
    }

    fun stopFromSystem() {
        if (!routeRemote { RelayCommand.Pause }) stop()
    }

    fun pauseLocalPlayback() {
        if (!internalState.value.playbackRequested) return
        cancelTransition()
        playbackGeneration.incrementAndGet()
        playbackJob?.cancel()
        player?.pause()
        saveListenedTime(listenTracker.pause())
        internalState.update { state -> state.copy(status = PlaybackStatus.PAUSED) }
        persistSession()
    }

    fun next(automatic: Boolean = false) {
        if (!automatic && routeRemote { RelayCommand.Next }) return
        val current = internalState.value
        if (current.queue.isEmpty) return
        val advanced = current.queue.advance(automatic, skipFiltered)
        if (advanced != null && advanced.index != current.queue.advance(automatic)?.index) noteFilterSkip()
        if (advanced == null) {
            if (automatic && settingsStore.current.autoplayRadio) {
                extendWithRadio()
            } else {
                stop()
            }
            return
        }
        internalState.update { state -> state.copy(queue = advanced) }
        startCurrent(0L)
    }

    fun previous() {
        if (routeRemote { RelayCommand.Previous }) return
        val current = internalState.value
        if (current.queue.isEmpty) return
        if (current.positionMs > RESTART_THRESHOLD_MS) {
            seekTo(0L)
            return
        }
        val rewound = current.queue.rewind(skipFiltered) ?: run {
            seekTo(0L)
            return
        }
        internalState.update { state -> state.copy(queue = rewound) }
        startCurrent(0L)
    }

    fun seekTo(positionMs: Long) {
        if (routeRemote { RelayCommand.Seek(positionMs.coerceAtLeast(0L)) }) return
        cancelTransition()
        seekWithinTrack(positionMs)
    }

    private fun seekWithinTrack(positionMs: Long) {
        val safe = positionMs.coerceAtLeast(0L)
        pendingResumeMs = safe
        silentPositionMs = safe
        player?.seekTo(safe)
        internalState.update { state -> state.copy(positionMs = safe) }
        seekFlow.tryEmit(safe)
    }

    fun setVolume(volume: Int) {
        val safe = volume.coerceIn(0, 100)
        if (routeRemote { RelayCommand.Volume(safe) }) return
        val muted = safe == 0
        if (safe > 0) {
            lastAudibleVolume = safe
        }
        if (!transitionActive) {
            player?.setVolume(safe)
        }
        player?.setMuted(muted)
        companionPlayer?.setMuted(muted)
        internalState.update { state -> state.copy(volume = safe, muted = muted) }
        settingsStore.update { it.copy(volume = safe) }
    }

    fun toggleMuted() {
        if (routeRemote { remote -> RelayCommand.Volume(if (remote.volume > 0) 0 else REMOTE_UNMUTE_VOLUME) }) return
        val current = internalState.value
        val muted = !current.muted
        if (!muted && current.volume == 0) {
            setVolume(lastAudibleVolume)
            return
        }
        player?.setMuted(muted)
        companionPlayer?.setMuted(muted)
        internalState.update { state -> state.copy(muted = muted) }
    }

    fun setSpeed(speed: Float) {
        val safe = DesktopSettings.normalizeSpeed(speed)
        if (safe == internalState.value.speed) return
        settingsStore.update { it.copy(playbackSpeed = safe) }
    }

    fun startSleepTimer(minutes: Int) {
        val timer = SleepTimerState.forMinutes(minutes, System.currentTimeMillis())
        internalState.update { state ->
            state.copy(sleepTimer = timer, sleepRemainingMs = timer.remainingMs(System.currentTimeMillis()))
        }
        restartSleepLoop()
    }

    fun sleepAtEndOfTrack() {
        cancelTransition()
        sleepJob?.cancel()
        internalState.update { state ->
            state.copy(sleepTimer = SleepTimerState.endOfTrack(), sleepRemainingMs = 0L)
        }
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        internalState.update { state ->
            state.copy(sleepTimer = SleepTimerState(), sleepRemainingMs = 0L)
        }
    }

    fun toggleShuffle() {
        if (routeRemote { remote -> RelayCommand.Shuffle(!remote.shuffle) }) return
        cancelTransition()
        val queue = internalState.value.queue
        internalState.update { state -> state.copy(queue = queue.withShuffle(!queue.shuffle)) }
        persistSession()
    }

    fun cycleRepeat() {
        if (routeRemote { remote -> RelayCommand.Repeat(RelayRepeat.entries[(remote.repeat.ordinal + 1) % RelayRepeat.entries.size]) }) return
        cancelTransition()
        val queue = internalState.value.queue
        internalState.update { state -> state.copy(queue = queue.withRepeat(queue.repeat.next())) }
        persistSession()
    }

    fun stop() {
        playbackGeneration.incrementAndGet()
        recoveryPending = false
        cancelTransition()
        rejectedHandoffTrackId = ""
        clearSponsorBlockWatch()
        playbackJob?.cancel()
        player?.stop()
        saveListenedTime(listenTracker.finish())
        internalState.update { state ->
            state.copy(
                status = PlaybackStatus.IDLE,
                positionMs = 0L,
                preparingTrackId = ""
            )
        }
        pendingResumeMs = 0L
        persistSession()
    }

    fun shutdown() {
        if (!shutdownRequested.compareAndSet(false, true)) return
        playbackGeneration.incrementAndGet()
        clearSponsorBlockWatch()
        transitionJob?.cancel()
        transitionEventJob?.cancel()
        prepareJob?.cancel()
        persistJob?.cancel()
        playbackJob?.cancel()
        prefetchJob?.cancel()
        sleepJob?.cancel()
        outputDeviceJob?.cancel()
        eventJob?.cancel()
        writeListenedTime(listenTracker.finish())
        saveSessionNow()
        runCatching { companionPlayer?.stop() }
        runCatching { companionPlayer?.close() }
        companionPlayer = null
        synchronized(playerLock) {
            runCatching { player?.stop() }
            runCatching { player?.close() }
            player = null
        }
        playerScope.cancel()
    }

    fun restartCurrent(track: Track, versionChanged: Boolean = true) {
        val current = internalState.value
        val playsAnotherVersion = if (playingLibraryTrackId == track.id) {
            playingCopy?.onlyAsFallback == true
        } else {
            playingVersionId != audioVersions?.choiceFor(track)?.videoId.orEmpty()
        }
        if (current.current?.id != track.id || !versionChanged && !playsAnotherVersion) return
        if (current.playbackRequested) startCurrent(current.positionMs, samePlay = true) else recoveryPending = true
    }

    private fun startCurrent(startAtMs: Long, recovering: Boolean = false, samePlay: Boolean = recovering) {
        val track = internalState.value.queue.current ?: return
        val generation = playbackGeneration.incrementAndGet()
        saveListenedTime(if (samePlay) listenTracker.pause() else listenTracker.finish())
        playingLibraryTrackId = ""
        if (!recovering) {
            retriedTrackId = ""
            failedStreamTrackId = ""
            rejectedLibraryTrackId = rejectedHandoffTrackId.takeIf { it == track.id }.orEmpty()
            rejectedCopyUrl = if (rejectedLibraryTrackId.isEmpty()) "" else rejectedHandoffCopyUrl
            rejectedHandoffTrackId = ""
        }
        val skipLibraryFile = rejectedLibraryTrackId == track.id
        recoveryPending = false
        cancelTransition()
        clearSponsorBlockWatch()
        playbackJob?.cancel()
        if (track.id != prefetchedTrackId) {
            prefetchJob?.cancel()
        }
        prefetchedTrackId = ""
        pendingResumeMs = startAtMs
        internalState.update { state ->
            state.copy(
                preparingTrackId = track.id,
                status = PlaybackStatus.OPENING,
                positionMs = startAtMs,
                durationMs = track.durationMs,
                streamLabel = ""
            )
        }
        playbackJob = playerScope.launch { runPlayback(track, startAtMs, generation, skipLibraryFile) }
    }

    private suspend fun runPlayback(track: Track, startAtMs: Long, generation: Long, skipLibraryFile: Boolean) {
        val activePlayer = ensurePlayer()
        currentCoroutineContext().ensureActive()
        if (playbackGeneration.get() != generation) return
        if (activePlayer == null) {
            internalState.update { state ->
                state.copy(preparingTrackId = "", status = PlaybackStatus.FAILED)
            }
            return
        }
        activePlayer.stop()
        if (track.isLocalFile) {
            playLocalFile(activePlayer, track, startAtMs, generation)
            return
        }
        val settings = settingsStore.current
        val brokenCopyUrl = rejectedCopyUrl
        val savedCopy = if (skipLibraryFile && brokenCopyUrl.isEmpty()) null else findSavedCopy(track, settings, brokenCopyUrl)
        currentCoroutineContext().ensureActive()
        if (!isCurrentPlayback(track, generation)) return
        if (savedCopy != null && copyPlaysFirst(track, savedCopy, settings)) {
            playSavedCopy(activePlayer, track, savedCopy, startAtMs, generation)
            return
        }
        if (savedCopy != null) {
            val started = streamStartsWithinWait(activePlayer, track, savedCopy, startAtMs, generation)
            if (!started && isCurrentPlayback(track, generation)) restartAfterStreamFailure(track)
            return
        }
        val resolved = resolveOnline(track, hasSavedCopy = false) ?: return
        currentCoroutineContext().ensureActive()
        if (isCurrentPlayback(track, generation)) beginPlayback(activePlayer, track, resolved, startAtMs)
    }

    private fun isCurrentPlayback(track: Track, generation: Long): Boolean =
        playbackGeneration.get() == generation && internalState.value.current?.id == track.id

    private fun playLocalFile(activePlayer: AudioPlayer, track: Track, startAtMs: Long, generation: Long) {
        val localSource = resolveLocalSource(track)
        if (localSource == null) {
            internalState.update { state -> state.copy(preparingTrackId = "") }
            messageFlow.tryEmit("File locale non disponibile: ${track.title}")
            skipAfterFailure(track)
            return
        }
        beginLocalPlayback(activePlayer, track, localSource, startAtMs, generation)
    }

    private suspend fun findSavedCopy(track: Track, settings: DesktopSettings, brokenCopyUrl: String = ""): LocalMediaSource? {
        if (track.isOffline || track.live) return null
        val download = if (settings.highestQualityAudio || settings.preferOnlineAudio || audioVersions?.hasChanged(track) == true) {
            findDownload(track)?.takeIf { it.url != brokenCopyUrl }
        } else {
            null
        }
        if (download != null && !download.onlyAsFallback && !settings.highestQualityAudio) return download
        val libraryFile = findLibraryFile(track)?.takeIf { it.url != brokenCopyUrl }
        return listOfNotNull(download, libraryFile)
            .maxWithOrNull(compareBy({ !it.onlyAsFallback }, { copyTier(it, track.durationMs) }))
    }

    private fun copyPlaysFirst(track: Track, copy: LocalMediaSource, settings: DesktopSettings): Boolean = when {
        failedStreamTrackId == track.id -> true
        copy.onlyAsFallback -> false
        settings.highestQualityAudio -> copyTier(copy, track.durationMs) >= expectedStreamTier(
            dataSaver = settings.audioQuality == AudioQuality.LOW,
            mode = HighQualityAudioMode.fromStorage(settings.highQualityAudioMode)
        )
        else -> !settings.preferOnlineAudio
    }

    private fun copyMatchesStream(
        track: Track,
        copy: LocalMediaSource,
        resolved: ResolvedAudio,
        settings: DesktopSettings
    ): Boolean {
        if (!settings.highestQualityAudio || copy.onlyAsFallback) return false
        val streamTier = audioQualityTier(resolved.label) ?: return false
        val durationMs = if (track.durationMs > 0L) track.durationMs else resolved.durationMs
        return copyTier(copy, durationMs) >= streamTier
    }

    private fun copyTier(copy: LocalMediaSource, durationMs: Long): AudioQualityTier =
        savedCopyTier(copy.label, copy.sizeBytes, copy.durationMs.takeIf { it > 0L } ?: durationMs)

    private fun playSavedCopy(
        activePlayer: AudioPlayer,
        track: Track,
        copy: LocalMediaSource,
        startAtMs: Long,
        generation: Long
    ) {
        playingLibraryTrackId = track.id
        playingCopy = copy
        beginLocalPlayback(activePlayer, track, copy, startAtMs, generation)
    }

    private suspend fun resolveOnline(track: Track, hasSavedCopy: Boolean): ResolvedAudio? =
        resolvePlayable(track, hasSavedCopy)?.let { playable -> resolveStream(playable, track, hasSavedCopy) }

    private suspend fun streamStartsWithinWait(
        activePlayer: AudioPlayer,
        track: Track,
        savedCopy: LocalMediaSource,
        startAtMs: Long,
        generation: Long
    ): Boolean {
        val pending = playerScope.async { resolveOnline(track, hasSavedCopy = true) }
        return try {
            withTimeoutOrNull(STREAM_WAIT_MS) {
                val resolved = pending.await() ?: return@withTimeoutOrNull false
                if (!isCurrentPlayback(track, generation)) return@withTimeoutOrNull false
                if (copyMatchesStream(track, savedCopy, resolved, settingsStore.current)) {
                    playSavedCopy(activePlayer, track, savedCopy, startAtMs, generation)
                    return@withTimeoutOrNull true
                }
                silentPositionMs = startAtMs
                streamHeard = false
                beginPlayback(activePlayer, track, resolved, startAtMs)
                internalState.first { it.status == PlaybackStatus.PAUSED || streamHeard }
                true
            } ?: false
        } finally {
            pending.cancel()
        }
    }

    private fun restartAfterStreamFailure(track: Track) {
        failedStreamTrackId = track.id
        if (!track.isLocalFile) resolver.invalidate(track)
        startCurrent(internalState.value.positionMs, recovering = true)
    }

    private fun beginLocalPlayback(
        activePlayer: AudioPlayer,
        track: Track,
        source: LocalMediaSource,
        startAtMs: Long,
        generation: Long
    ) {
        if (playbackGeneration.get() != generation) return
        startSponsorBlockWatch(track)
        internalState.update { state ->
            if (playbackGeneration.get() != generation) return@update state
            state.copy(
                preparingTrackId = "",
                status = PlaybackStatus.BUFFERING,
                streamLabel = source.label,
                durationMs = if (track.durationMs > 0L) track.durationMs else state.durationMs
            )
        }
        if (playbackGeneration.get() != generation) return
        activePlayer.play(source.url, startAtMs)
        if (playbackGeneration.get() != generation) return
        val current = internalState.value
        activePlayer.setVolume(current.volume)
        activePlayer.setMuted(current.muted)
        applySpeed(settingsStore.current.playbackSpeed, activePlayer)
        trackListening(track)
        persistSession()
    }

    private suspend fun resolvePlayable(track: Track, hasSavedCopy: Boolean): Track? {
        if (track.offlinePath.isNotBlank() || track.videoUrl.isNotBlank()) return track
        val located = try {
            catalog.findPlayable(track)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            if (isRateLimited(error) && !hasSavedCopy) {
                reportRateLimit(error)
                return null
            }
            null
        }
        if (located == null) {
            if (hasSavedCopy) return null
            internalState.update { state -> state.copy(preparingTrackId = "") }
            messageFlow.tryEmit("Nessuna versione riproducibile trovata per ${track.title}")
            skipAfterFailure(track)
            return null
        }
        val merged = track.copy(
            videoUrl = located.videoUrl,
            durationMs = if (located.durationMs > 0L) located.durationMs else track.durationMs
        )
        updateTrackMetadata(merged)
        return merged
    }

    private suspend fun resolveStream(playable: Track, track: Track, hasSavedCopy: Boolean): ResolvedAudio? {
        val settings = settingsStore.current
        return try {
            resolver.resolve(playable, settings.audioQuality, settings.preferredCodec)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            if (hasSavedCopy) {
                DesktopDiagnostics.background("stream of ${track.title}", error)
                return null
            }
            if (isRateLimited(error)) {
                reportRateLimit(error)
                return null
            }
            internalState.update { state -> state.copy(preparingTrackId = "") }
            messageFlow.tryEmit(error.message ?: "Impossibile risolvere lo stream")
            skipAfterFailure(track)
            null
        }
    }

    private fun beginPlayback(
        activePlayer: AudioPlayer,
        track: Track,
        resolved: ResolvedAudio,
        startAtMs: Long
    ) {
        val enriched = track.copy(
            title = resolved.title.ifBlank { track.title },
            artist = resolved.artist.ifBlank { track.artist },
            artworkUrl = resolved.artworkUrl.ifBlank { track.artworkUrl },
            durationMs = if (resolved.durationMs > 0L) resolved.durationMs else track.durationMs
        )
        updateTrackMetadata(enriched)
        playingFromProvider = resolved.sourceIdentity.isNotBlank()
        playingVersionId = resolved.chosenVideoId
        startSponsorBlockWatch(enriched)
        activePlayer.play(resolved.url, startAtMs)
        val current = internalState.value
        activePlayer.setVolume(current.volume)
        activePlayer.setMuted(current.muted)
        applySpeed(settingsStore.current.playbackSpeed, activePlayer)
        internalState.update { state ->
            state.copy(
                preparingTrackId = "",
                status = PlaybackStatus.BUFFERING,
                streamLabel = resolved.label,
                durationMs = if (resolved.durationMs > 0L) resolved.durationMs else state.durationMs
            )
        }
        trackListening(enriched)
        persistSession()
    }

    private fun applySpeed(speed: Float, target: AudioPlayer? = player) {
        val safe = DesktopSettings.normalizeSpeed(speed)
        if (target == null || target.setSpeed(safe)) {
            internalState.update { state -> state.copy(speed = safe) }
        }
    }

    private fun updateTrackMetadata(track: Track) {
        val queue = internalState.value.queue
        val key = track.playbackQueueKey
        val position = queue.items.indexOfFirst { it.playbackQueueKey == key }
        if (position < 0) return
        val items = queue.items.toMutableList().apply { set(position, track) }
        val original = queue.original.map { if (it.playbackQueueKey == key) track else it }
        internalState.update { state -> state.copy(queue = queue.copy(items = items, original = original)) }
    }

    private fun isRateLimited(error: Throwable): Boolean {
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < MAX_CAUSE_DEPTH) {
            if (current is ExtractorRateLimitException) return true
            val next = current.cause
            if (next === current) return false
            current = next
            depth += 1
        }
        return false
    }

    private fun reportRateLimit(error: Throwable) {
        consecutiveFailures = 0
        internalState.update { state -> state.copy(preparingTrackId = "") }
        messageFlow.tryEmit(error.message ?: "Richieste temporaneamente limitate")
        stop()
    }

    private fun isContentFiltered(track: Track, rules: ContentFilterRules? = contentFilter?.rules?.value): Boolean {
        if (rules == null || rules.isInactive || rules.reasonFor(track) == null) return false
        if (!rules.exemptsManualPick()) return true
        return synchronized(manualPicks) { track.playbackQueueKey !in manualPicks }
    }

    private fun resetManualPicks() {
        synchronized(manualPicks) { manualPicks.clear() }
    }

    private fun markManualPick(track: Track?) {
        val key = track?.playbackQueueKey ?: return
        synchronized(manualPicks) {
            manualPicks.remove(key)
            manualPicks.add(key)
            while (manualPicks.size > MAX_MANUAL_PICKS) manualPicks.remove(manualPicks.first())
        }
    }

    fun forgetManualPick(track: Track) {
        synchronized(manualPicks) { manualPicks.remove(track.playbackQueueKey) }
        val state = internalState.value
        if (state.playbackRequested && state.queue.current?.playbackQueueKey == track.playbackQueueKey && isContentFiltered(track)) {
            skipFilteredCurrent(state)
        }
    }

    private fun dropFilteredHandoff() {
        val handoff = PrefetchPlanner.handoffTrack(internalState.value.queue) ?: return
        if (!isContentFiltered(handoff)) return
        if (cancelTransition()) next(automatic = true)
    }

    private fun noteFilterSkip() {
        val now = System.currentTimeMillis()
        val last = lastFilterNoticeAtMs
        if (last != Long.MIN_VALUE && now - last < FILTER_NOTICE_INTERVAL_MS) return
        lastFilterNoticeAtMs = now
        messageFlow.tryEmit(aiMusicFilterCopy(settingsStore.current.language.tag).skipped)
    }

    private fun startSelected() {
        val queue = internalState.value.queue
        val track = queue.current
        if (track == null || !isContentFiltered(track)) {
            startCurrent(0L)
            return
        }
        noteFilterSkip()
        val advanced = queue.advance(automatic = false, skip = skipFiltered)
        if (advanced == null || advanced.index == queue.index) {
            stop()
            return
        }
        internalState.update { state -> state.copy(queue = advanced) }
        startCurrent(0L)
    }

    private fun skipCurrentIfNewlyFiltered(before: ContentFilterRules, after: ContentFilterRules) {
        val state = internalState.value
        val track = state.queue.current ?: return
        if (!state.playbackRequested) return
        if (isContentFiltered(track, before) || !isContentFiltered(track, after)) return
        skipFilteredCurrent(state)
    }

    private fun skipFilteredCurrent(state: PlaybackUiState) {
        noteFilterSkip()
        val advanced = state.queue.advance(automatic = false, skip = skipFiltered)
        if (advanced == null || advanced.index == state.queue.index) {
            pauseLocalPlayback()
            return
        }
        var applied = false
        internalState.update { current ->
            applied = current.queue === state.queue && current.playbackRequested
            if (applied) current.copy(queue = advanced) else current
        }
        if (!applied) return
        cancelTransition()
        startCurrent(0L)
    }

    private fun skipAfterFailure(track: Track) {
        if (!track.isLocalFile) {
            resolver.invalidate(track)
        }
        val queue = internalState.value.queue
        consecutiveFailures += 1
        if (queue.items.size <= 1 || consecutiveFailures >= queue.items.size) {
            consecutiveFailures = 0
            stop()
            return
        }
        val advanced = queue.advance(automatic = false, skip = skipFiltered)
        if (advanced == null) {
            consecutiveFailures = 0
            stop()
            return
        }
        internalState.update { state -> state.copy(queue = advanced) }
        startCurrent(0L)
    }

    private fun startSponsorBlockWatch(track: Track) {
        clearSponsorBlockWatch()
        if (!settingsStore.current.sponsorBlock || track.isLocalFile) return
        val playsSavedCopy = playingLibraryTrackId == track.id
        val savedSegments = if (playsSavedCopy) playingCopy?.sponsorSegments.orEmpty() else track.offlineSponsorSegments
        if (playsSavedCopy || savedSegments.isNotEmpty()) {
            sponsorSkipTracker.bind(track.id)
            sponsorSegments.set(savedSegments)
            return
        }
        val videoId = sponsorVideoId(track)
        if (videoId.isBlank()) return
        sponsorSkipTracker.bind(track.id)
        sponsorJob = playerScope.launch {
            val segments = try {
                sponsorBlock.segmentsFor(videoId)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                DesktopDiagnostics.background("sponsor segments of ${track.title}", error)
                return@launch
            }
            if (segments.isNotEmpty() && internalState.value.queue.current?.playbackQueueKey == track.playbackQueueKey) {
                sponsorSegments.set(segments)
            }
        }
    }

    private fun sponsorVideoId(track: Track): String {
        val playsYoutubeAudio = if (track.isOffline) track.isYoutubeDownload else !playingFromProvider
        if (!playsYoutubeAudio) return ""
        val playedVersionId = if (track.isOffline) track.offlineVideoId else playingVersionId
        return playedVersionId.ifBlank { Track.videoIdOf(track.videoUrl) }
    }

    private fun clearSponsorBlockWatch() {
        sponsorJob?.cancel()
        sponsorJob = null
        sponsorSegments.set(emptyList())
        sponsorSkipTracker.reset()
    }

    private fun maybeSkipSponsorSegment(positionMs: Long) {
        if (transitionActive || !settingsStore.current.sponsorBlock) return
        val segments = sponsorSegments.get()
        if (segments.isEmpty()) return
        val trackId = internalState.value.queue.current?.id ?: return
        val target = sponsorSkipTracker.planSkip(trackId, positionMs, segments) ?: return
        seekWithinTrack(target)
    }

    private fun maybePrepareHandoff() {
        if (transitionActive) return
        if (!settingsStore.current.preloadNextTrack) return
        val current = internalState.value
        if (current.status != PlaybackStatus.PLAYING) return
        if (current.sleepTimer.mode == SleepTimerMode.END_OF_TRACK) return
        val playing = current.queue.current ?: return
        val next = PrefetchPlanner.handoffTrack(current.queue)?.takeUnless(skipFiltered) ?: return
        val nextKey = next.playbackQueueKey
        if (nextKey == preparedTrackId) {
            maybeStartCrossfade(current.positionMs, current.durationMs)
            return
        }
        val transitionMs = CrossfadePlanner.transitionDurationMs(
            requestedMs = settingsStore.current.crossfadeMs,
            smartCrossfade = settingsStore.current.smartCrossfade,
            current = playing,
            next = next,
            currentDurationMs = current.durationMs
        )
        if (current.positionMs < CrossfadePlanner.prepareThresholdMs(current.durationMs, transitionMs)) {
            return
        }
        val pending = synchronized(transitionLock) {
            if (transitionActive || nextKey == handoffAttemptedTrackId || next.id == rejectedHandoffTrackId || prepareJob != null) {
                null
            } else {
                playerScope.launch(start = CoroutineStart.LAZY) {
                    prepareCompanion(next, transitionMs)
                }.also { job ->
                    handoffAttemptedTrackId = nextKey
                    prepareJob = job
                }
            }
        } ?: return
        pending.start()
    }

    private suspend fun prepareCompanion(next: Track, transitionMs: Long) {
        val ownerJob = currentCoroutineContext()[Job]
        val nextKey = next.playbackQueueKey
        var published = false
        try {
            val companion = ensureCompanion() ?: return
            val settings = settingsStore.current
            val source = resolveCompanionSource(next, settings) ?: return
            currentCoroutineContext().ensureActive()
            if (!companion.prepare(source.url, 0L)) {
                if (source.savedCopy != null) synchronized(transitionLock) {
                    if (prepareJob === ownerJob) {
                        rejectedHandoffTrackId = next.id
                        rejectedHandoffCopyUrl = source.url
                    }
                }
                return
            }
            currentCoroutineContext().ensureActive()
            companion.setVolume(0)
            companion.setMuted(internalState.value.muted)
            val equalizer = settings.equalizer
            companion.applyEqualizer(equalizer.enabled, equalizer.preamp, equalizer.amps)
            companion.applyOutputDevice(effectiveOutputDeviceId(settings.audioOutputDeviceId))
            companion.setSpeed(DesktopSettings.normalizeSpeed(settings.playbackSpeed))
            published = synchronized(transitionLock) {
                if (
                    prepareJob !== ownerJob ||
                    transitionActive ||
                    PrefetchPlanner.handoffTrack(internalState.value.queue)?.playbackQueueKey != nextKey
                ) {
                    false
                } else {
                    preparedTrackId = nextKey
                    preparedTransitionMs = transitionMs
                    preparedStreamLabel = source.label
                    preparedCopy = source.savedCopy
                    preparedFromProvider = source.fromProvider
                    preparedVersionId = source.chosenVideoId
                    true
                }
            }
            if (!published) {
                runCatching { companion.stop() }
                return
            }
            updateTrackMetadata(source.track)
        } finally {
            synchronized(transitionLock) {
                if (prepareJob === ownerJob) {
                    prepareJob = null
                    if (!published && handoffAttemptedTrackId == nextKey) {
                        handoffAttemptedTrackId = ""
                    }
                }
            }
        }
    }

    private data class CompanionSource(
        val url: String,
        val label: String,
        val track: Track,
        val savedCopy: LocalMediaSource? = null,
        val fromProvider: Boolean = false,
        val chosenVideoId: String = ""
    )

    private suspend fun resolveCompanionSource(next: Track, settings: DesktopSettings): CompanionSource? {
        val savedCopy = findSavedCopy(next, settings)
        val savedSource = savedCopy?.let { CompanionSource(it.url, it.label, next, savedCopy = it) }
        if (savedCopy != null && copyPlaysFirst(next, savedCopy, settings)) return savedSource
        val playable = resolveHandoffTrack(next) ?: return null
        if (playable.isLocalFile) {
            val localSource = resolveLocalSource(playable) ?: return null
            return CompanionSource(localSource.url, localSource.label, playable)
        }
        val resolved = try {
            resolver.resolve(playable, settings.audioQuality, settings.preferredCodec)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            DesktopDiagnostics.background("handoff resolve of ${next.title}", error)
            return null
        }
        if (savedCopy != null && copyMatchesStream(next, savedCopy, resolved, settings)) return savedSource
        val enriched = playable.copy(
            title = resolved.title.ifBlank { playable.title },
            artist = resolved.artist.ifBlank { playable.artist },
            artworkUrl = resolved.artworkUrl.ifBlank { playable.artworkUrl },
            durationMs = if (resolved.durationMs > 0L) resolved.durationMs else playable.durationMs
        )
        return CompanionSource(
            resolved.url,
            resolved.label,
            enriched,
            fromProvider = resolved.sourceIdentity.isNotBlank(),
            chosenVideoId = resolved.chosenVideoId
        )
    }

    private suspend fun resolveHandoffTrack(next: Track): Track? {
        if (next.videoUrl.isNotBlank() || next.offlinePath.isNotBlank()) return next
        return try {
            catalog.findPlayable(next)?.let { located ->
                next.copy(
                    videoUrl = located.videoUrl,
                    durationMs = if (located.durationMs > 0L) located.durationMs else next.durationMs
                )
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            DesktopDiagnostics.background("handoff lookup of ${next.title}", error)
            null
        }
    }

    private fun ensureCompanion(): AudioPlayer? {
        companionPlayer?.let { return it }
        val created = runCatching { player?.createCompanion() }.getOrNull() ?: return null
        created.applyHeadphoneSpatialization(settingsStore.current.headphoneSpatializationEnabled)
        companionPlayer = created
        return created
    }

    private fun maybeStartCrossfade(positionMs: Long, durationMs: Long) {
        val transitionMs = preparedTransitionMs
        if (transitionMs <= 0L || durationMs <= 0L) return
        if (positionMs < durationMs - transitionMs) return
        startTransition(transitionMs)
    }

    private fun startPreparedHandoff(): Boolean = startTransition(0L)

    private fun startTransition(transitionMs: Long): Boolean {
        val started = synchronized(transitionLock) {
            if (transitionActive || preparedTrackId.isEmpty() || companionPlayer == null) {
                null
            } else {
                transitionActive = true
                outgoingFinishedDuringTransition = transitionMs <= 0L
                playerScope.launch(start = CoroutineStart.LAZY) {
                    runTransition(transitionMs)
                }.also { transitionJob = it }
            }
        } ?: return false
        started.start()
        return true
    }

    private suspend fun runTransition(transitionMs: Long) {
        val ownerJob = currentCoroutineContext()[Job] ?: return
        try {
            runOwnedTransition(transitionMs, ownerJob)
        } finally {
            clearTransitionOwnership(ownerJob)
        }
    }

    private suspend fun runOwnedTransition(transitionMs: Long, ownerJob: Job) {
        val incomingFailure = AtomicReference<String?>(null)
        val incomingFinished = AtomicBoolean(false)
        val players = synchronized(transitionLock) {
            if (transitionJob !== ownerJob || !transitionActive) return
            val companion = companionPlayer
            if (companion == null) {
                transitionActive = false
                return
            }
            val outgoing = player
            transitionEventJob?.cancel()
            transitionEventJob = playerScope.launch(start = CoroutineStart.UNDISPATCHED) {
                companion.events.collect { event ->
                    when (event) {
                        is PlayerEvent.Failed -> incomingFailure.compareAndSet(null, event.reason)
                        is PlayerEvent.Finished -> incomingFinished.set(true)
                        else -> Unit
                    }
                }
            }
            companion to outgoing
        }
        val (companion, outgoing) = players
        companion.setMuted(internalState.value.muted)
        companion.setVolume(if (transitionMs > 0L) 0 else internalState.value.volume)
        if (!companion.startPrepared()) {
            abortTransition(ownerJob)
            return
        }
        if (transitionMs > 0L) {
            val steps = (transitionMs / CrossfadePlanner.STEP_MS).toInt().coerceAtLeast(1)
            for (step in 1..steps) {
                val failureReason = incomingFailure.get()
                if (failureReason != null || incomingFinished.get()) {
                    abortTransition(ownerJob, failureReason ?: "Il brano successivo si è chiuso durante la transizione")
                    return
                }
                val fraction = step.toFloat() / steps.toFloat()
                val base = internalState.value.volume
                outgoing?.setVolume(
                    CrossfadePlanner.volumeFor(base, CrossfadePlanner.outgoingGain(fraction))
                )
                companion.setVolume(
                    CrossfadePlanner.volumeFor(base, CrossfadePlanner.incomingGain(fraction))
                )
                delay(CrossfadePlanner.STEP_MS)
            }
        }
        val failureReason = incomingFailure.get()
        if (failureReason != null || incomingFinished.get()) {
            abortTransition(ownerJob, failureReason ?: "Il brano successivo si è chiuso durante la transizione")
            return
        }
        completeTransition(ownerJob)
    }

    private fun abortTransition(ownerJob: Job, reason: String? = null) {
        val companion: AudioPlayer?
        val shouldAdvance = synchronized(transitionLock) {
            if (transitionJob !== ownerJob) return
            preparedCopy?.let { copy ->
                rejectedHandoffTrackId = preparedTrackId
                rejectedHandoffCopyUrl = copy.url
            }
            transitionActive = false
            preparedTrackId = ""
            preparedTransitionMs = 0L
            preparedStreamLabel = ""
            preparedCopy = null
            handoffAttemptedTrackId = ""
            companion = companionPlayer
            outgoingFinishedDuringTransition.also { outgoingFinishedDuringTransition = false }
        }
        runCatching { companion?.stop() }
        player?.setVolume(internalState.value.volume)
        if (shouldAdvance) next(automatic = true) else reason?.let { messageFlow.tryEmit(it) }
    }

    private fun completeTransition(ownerJob: Job) {
        val incoming: AudioPlayer
        val outgoing: AudioPlayer?
        val advanced: PlayerQueue
        val streamLabel: String
        synchronized(transitionLock) {
            if (transitionJob !== ownerJob || !transitionActive) return
            val candidateCompanion = companionPlayer
            if (candidateCompanion == null) {
                transitionActive = false
                return
            }
            val expected = preparedTrackId
            val candidate = internalState.value.queue.advance(automatic = true, skip = skipFiltered)
            if (candidate == null || candidate.current?.playbackQueueKey != expected) {
                transitionActive = false
                preparedTrackId = ""
                preparedTransitionMs = 0L
                preparedStreamLabel = ""
                preparedCopy = null
                handoffAttemptedTrackId = ""
                runCatching { candidateCompanion.stop() }
                player?.setVolume(internalState.value.volume)
                if (outgoingFinishedDuringTransition.also { outgoingFinishedDuringTransition = false }) {
                    playerScope.launch { next(automatic = true) }
                }
                return
            }
            incoming = candidateCompanion
            advanced = candidate
            outgoing = player
            streamLabel = preparedStreamLabel
            playingLibraryTrackId = if (preparedCopy != null) candidate.current?.id.orEmpty() else ""
            playingCopy = preparedCopy
            playingFromProvider = preparedFromProvider
            playingVersionId = preparedVersionId
            player = incoming
            companionPlayer = outgoing
            preparedTrackId = ""
            preparedTransitionMs = 0L
            preparedStreamLabel = ""
            preparedCopy = null
            handoffAttemptedTrackId = ""
            transitionActive = false
        }
        runCatching { outgoing?.stop() }
        outgoing?.setVolume(internalState.value.volume)
        observeEvents(incoming)
        incoming.setVolume(internalState.value.volume)
        incoming.setMuted(internalState.value.muted)
        applySpeed(settingsStore.current.playbackSpeed, incoming)
        retriedTrackId = ""
        failedStreamTrackId = ""
        rejectedLibraryTrackId = ""
        rejectedCopyUrl = ""
        rejectedHandoffTrackId = ""
        consecutiveFailures = 0
        pendingResumeMs = incoming.positionMs()
        val duration = incoming.durationMs()
        internalState.update { state ->
            state.copy(
                queue = advanced,
                status = PlaybackStatus.PLAYING,
                preparingTrackId = "",
                positionMs = pendingResumeMs,
                durationMs = if (duration > 0L) duration else advanced.current?.durationMs ?: 0L,
                streamLabel = streamLabel
            )
        }
        advanced.current?.let { track ->
            startSponsorBlockWatch(track)
            writeListenedTime(listenTracker.finish())
            listenTracker.begin(libraryStore.recordPlayback(track))
            listenTracker.tick()
        }
        persistSession()
    }

    private fun cancelTransition(onlyIfIdle: Boolean = false): Boolean {
        val companion: AudioPlayer?
        val pendingPrepare: Job?
        val activeTransition: Job?
        val eventCollector: Job?
        val wasActive: Boolean
        val outgoingFinished: Boolean
        synchronized(transitionLock) {
            if (onlyIfIdle && transitionActive) return false
            wasActive = transitionActive
            outgoingFinished = transitionActive && outgoingFinishedDuringTransition
            outgoingFinishedDuringTransition = false
            transitionActive = false
            preparedTrackId = ""
            preparedTransitionMs = 0L
            preparedStreamLabel = ""
            preparedCopy = null
            handoffAttemptedTrackId = ""
            companion = companionPlayer
            pendingPrepare = prepareJob
            prepareJob = null
            activeTransition = transitionJob
            transitionJob = null
            eventCollector = transitionEventJob
            transitionEventJob = null
        }
        activeTransition?.cancel()
        eventCollector?.cancel()
        pendingPrepare?.cancel()
        runCatching { companion?.stop() }
        if (wasActive) {
            player?.setVolume(internalState.value.volume)
        }
        return outgoingFinished
    }

    private fun clearTransitionOwnership(ownerJob: Job) {
        val eventCollector = synchronized(transitionLock) {
            if (transitionJob !== ownerJob) return
            transitionJob = null
            transitionEventJob.also { transitionEventJob = null }
        }
        eventCollector?.cancel()
    }

    private fun maybePrefetchNext() {
        if (!settingsStore.current.preloadNextTrack) return
        val current = internalState.value
        if (current.status != PlaybackStatus.PLAYING) return
        if (!PrefetchPlanner.withinLeadWindow(current.positionMs, current.durationMs)) return
        val next = PrefetchPlanner.nextTrack(current.queue)?.takeUnless(skipFiltered) ?: return
        if (next.id == prefetchedTrackId) return
        if (prefetchJob?.isActive == true) return
        prefetchedTrackId = next.id
        prefetchJob = playerScope.launch { prewarm(next) }
    }

    private suspend fun prewarm(track: Track) {
        val settings = settingsStore.current
        try {
            if (findSavedCopy(track, settings)?.let { copyPlaysFirst(track, it, settings) } == true) return
            val playable = if (track.videoUrl.isNotBlank()) {
                track
            } else {
                catalog.findPlayable(track)?.let { located ->
                    track.copy(
                        videoUrl = located.videoUrl,
                        durationMs = if (located.durationMs > 0L) located.durationMs else track.durationMs
                    )
                } ?: return
            }
            resolver.resolve(playable, settings.audioQuality, settings.preferredCodec)
            if (playable.videoUrl != track.videoUrl) {
                updateTrackMetadata(playable)
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            DesktopDiagnostics.background("prefetch of ${track.title}", error)
        }
    }

    private fun restartSleepLoop() {
        sleepJob?.cancel()
        sleepJob = playerScope.launch {
            while (isActive) {
                val timer = internalState.value.sleepTimer
                if (timer.mode != SleepTimerMode.DURATION) return@launch
                val now = System.currentTimeMillis()
                if (timer.expired(now)) {
                    pauseForSleepTimer()
                    return@launch
                }
                internalState.update { state -> state.copy(sleepRemainingMs = timer.remainingMs(now)) }
                delay(SLEEP_TICK_MS)
            }
        }
    }

    private fun pauseForSleepTimer() {
        cancelTransition()
        val settled = internalState.value.status in SETTLED_STATUSES
        if (settled) {
            player?.pause()
        } else {
            playbackJob?.cancel()
            prefetchJob?.cancel()
            runCatching { player?.stop() }
        }
        saveListenedTime(listenTracker.pause())
        internalState.update { state ->
            state.copy(
                status = if (settled) PlaybackStatus.PAUSED else PlaybackStatus.IDLE,
                preparingTrackId = if (settled) state.preparingTrackId else "",
                sleepTimer = SleepTimerState(),
                sleepRemainingMs = 0L
            )
        }
        saveSessionNow()
    }

    private fun extendWithRadio() {
        val seed = internalState.value.queue.items.lastOrNull() ?: return
        playerScope.launch {
            val tracks = try {
                catalog.radio(seed)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                emptyList()
            }
            val rules = contentFilter?.rules?.value
            val allowed = if (rules == null || rules.isInactive) tracks else tracks.filter { rules.reasonFor(it) == null }
            if (allowed.isEmpty()) {
                stop()
                return@launch
            }
            val queue = internalState.value.queue
                .trimPlayed(MAX_QUEUE_SIZE)
                .enqueueLast(allowed)
            val advanced = queue.advance(automatic = false, skip = skipFiltered)
            if (advanced == null) {
                stop()
                return@launch
            }
            internalState.update { state -> state.copy(queue = advanced) }
            startCurrent(0L)
        }
    }

    private fun ensurePlayer(): AudioPlayer? {
        return synchronized(playerLock) {
        if (shutdownRequested.get()) return@synchronized null
        player?.let { return@synchronized it }
        try {
            val created = playerFactory()
            player = created
            observeEvents(created)
            startPersistLoop()
            startOutputDeviceWatch()
            val equalizer = settingsStore.current.equalizer
            created.applyEqualizer(equalizer.enabled, equalizer.preamp, equalizer.amps)
            created.applyHeadphoneSpatialization(settingsStore.current.headphoneSpatializationEnabled)
            created.applyOutputDevice(settingsStore.current.audioOutputDeviceId)
            applySpeed(settingsStore.current.playbackSpeed, created)
            internalState.update { state -> state.copy(unavailableReason = "") }
            created
        } catch (error: AudioPlayerUnavailableException) {
            internalState.update { state -> state.copy(unavailableReason = error.message.orEmpty()) }
            messageFlow.tryEmit(error.message.orEmpty())
            null
        } catch (error: Throwable) {
            val reason = error.message ?: "Motore audio non disponibile"
            internalState.update { state -> state.copy(unavailableReason = reason) }
            messageFlow.tryEmit(reason)
            null
        }
        }
    }

    private fun observeEvents(target: AudioPlayer) {
        eventJob?.cancel()
        eventJob = playerScope.launch(start = CoroutineStart.UNDISPATCHED) {
            target.events.collect { event -> handleEvent(event) }
        }
    }

    private fun handleEvent(event: PlayerEvent) {
        when (event) {
            is PlayerEvent.Opening ->
                internalState.update { state -> state.copy(status = PlaybackStatus.OPENING) }

            is PlayerEvent.Buffering -> if (internalState.value.status !in SETTLED_STATUSES) {
                internalState.update { state -> state.copy(status = PlaybackStatus.BUFFERING) }
            }

            is PlayerEvent.Playing -> {
                consecutiveFailures = 0
                applySpeed(settingsStore.current.playbackSpeed)
                listenTracker.tick()
                internalState.update { state -> state.copy(status = PlaybackStatus.PLAYING) }
            }

            is PlayerEvent.Paused -> {
                saveListenedTime(listenTracker.pause())
                internalState.update { state -> state.copy(status = PlaybackStatus.PAUSED) }
            }

            is PlayerEvent.Stopped -> Unit

            is PlayerEvent.Finished -> when {
                markOutgoingFinishedDuringTransition() -> Unit

                internalState.value.sleepTimer.mode == SleepTimerMode.END_OF_TRACK -> {
                    cancelSleepTimer()
                    stop()
                }

                startPreparedHandoff() -> Unit

                else -> next(automatic = true)
            }

            is PlayerEvent.Failed -> handleFailure(event.reason)

            is PlayerEvent.TimeChanged -> handleTimeChanged(event.positionMs)

            is PlayerEvent.LengthChanged -> if (event.durationMs > 0L) {
                internalState.update { state -> state.copy(durationMs = event.durationMs) }
            }
        }
    }

    private fun handleTimeChanged(positionMs: Long) {
        pendingResumeMs = positionMs
        if (positionMs > silentPositionMs) streamHeard = true
        if (internalState.value.status == PlaybackStatus.PLAYING) listenTracker.tick()
        internalState.update { state -> state.copy(positionMs = positionMs) }
        maybeSkipSponsorSegment(positionMs)
        maybePrefetchNext()
        maybePrepareHandoff()
    }

    private fun markOutgoingFinishedDuringTransition(): Boolean = synchronized(transitionLock) {
        if (!transitionActive) return@synchronized false
        outgoingFinishedDuringTransition = true
        true
    }

    private fun handleFailure(reason: String) {
        val track = internalState.value.queue.current ?: return
        val libraryFileFailed = playingLibraryTrackId == track.id
        if (libraryFileFailed) {
            rejectedCopyUrl = if (rejectedLibraryTrackId == track.id) "" else playingCopy?.url.orEmpty()
            rejectedLibraryTrackId = track.id
        }
        if (internalState.value.status == PlaybackStatus.PAUSED) {
            if (!recoveryPending && !track.isLocalFile && !libraryFileFailed) resolver.invalidate(track)
            recoveryPending = true
            return
        }
        if (libraryFileFailed) {
            startCurrent(internalState.value.positionMs, recovering = true)
            return
        }
        if (retriedTrackId != track.id || leavesUnplayableVersion(track)) {
            retriedTrackId = track.id
            restartAfterStreamFailure(track)
            return
        }
        audioVersions?.clearUnavailable(track)
        messageFlow.tryEmit(reason)
        skipAfterFailure(track)
    }

    private fun leavesUnplayableVersion(track: Track): Boolean {
        if (audioVersions == null || track.isOffline || playingVersionId.isBlank()) return false
        audioVersions.markUnavailable(playingVersionId)
        return true
    }

    private fun startOutputDeviceWatch() {
        if (outputDeviceJob?.isActive == true) return
        outputDeviceJob = playerScope.launch {
            while (isActive) {
                val active = player
                if (active != null) {
                    val devices = runCatching { active.outputDevices() }.getOrDefault(emptyList())
                    if (devices.isNotEmpty() || settingsStore.current.headphoneSpatializationEnabled) {
                        outputDevicesState.value = devices
                        val wasMissing = outputDeviceMissingState.value
                        val missing = isSelectedOutputDeviceMissing(devices)
                        when {
                            missing && !wasMissing -> {
                                active.applyOutputDevice(AudioOutputDevice.SYSTEM_DEFAULT_ID)
                                companionPlayer?.applyOutputDevice(AudioOutputDevice.SYSTEM_DEFAULT_ID)
                            }

                            !missing && wasMissing -> {
                                val selected = settingsStore.current.audioOutputDeviceId
                                active.applyOutputDevice(selected)
                                companionPlayer?.applyOutputDevice(selected)
                            }
                        }
                        outputDeviceMissingState.value = missing
                    }
                }
                delay(OUTPUT_DEVICE_POLL_MS)
            }
        }
    }

    private fun effectiveOutputDeviceId(selected: String): String =
        if (outputDeviceMissingState.value) AudioOutputDevice.SYSTEM_DEFAULT_ID else selected

    private fun isSelectedOutputDeviceMissing(devices: List<AudioOutputDevice>): Boolean {
        val selected = settingsStore.current.audioOutputDeviceId
        if (selected.isEmpty()) return false
        return devices.none { it.id == selected }
    }

    private fun startPersistLoop() {
        if (persistJob?.isActive == true) return
        persistJob = playerScope.launch {
            while (isActive) {
                delay(PERSIST_INTERVAL_MS)
                if (internalState.value.status == PlaybackStatus.PLAYING) {
                    saveSessionNow()
                    writeListenedTime(listenTracker.takeUnsaved(LISTEN_SAVE_INTERVAL_MS))
                }
            }
        }
    }

    private fun trackListening(track: Track) {
        if (!listenTracker.isTracking(track.id)) listenTracker.begin(libraryStore.recordPlayback(track))
    }

    private fun saveListenedTime(event: ListeningEventRecord?) {
        if (event == null) return
        unsavedListens.add(event)
        playerScope.launch { unsavedListens.write() }
    }

    private fun writeListenedTime(event: ListeningEventRecord?) {
        if (event != null) unsavedListens.add(event)
        unsavedListens.write()
    }

    private fun persistSession() {
        playerScope.launch { saveSessionNow() }
    }

    private fun saveSessionNow() {
        val current = internalState.value
        runCatching {
            sessionStore.write(
                SessionData(
                    queue = current.queue.items,
                    index = current.queue.index.coerceAtLeast(0),
                    positionMs = current.positionMs,
                    shuffle = current.queue.shuffle,
                    repeat = current.queue.repeat.name
                )
            )
        }
    }

    private companion object {
        const val RESTART_THRESHOLD_MS = 4_000L
        const val PERSIST_INTERVAL_MS = 15_000L
        const val LISTEN_SAVE_INTERVAL_MS = 60_000L
        const val OUTPUT_DEVICE_POLL_MS = 8_000L
        const val SLEEP_TICK_MS = 1_000L
        val SETTLED_STATUSES = setOf(PlaybackStatus.PLAYING, PlaybackStatus.PAUSED)
        const val MAX_QUEUE_SIZE = 200
        const val MAX_MANUAL_PICKS = 64
        const val FILTER_NOTICE_INTERVAL_MS = 20_000L
        const val MAX_CAUSE_DEPTH = 8
        const val DEFAULT_VOLUME = 60
        const val REMOTE_UNMUTE_VOLUME = 50
        const val WHOLE_QUEUE_WAIT_MS = 5_000L
        const val STREAM_WAIT_MS = 12_000L
        const val REMOTE_QUEUE_CONFIRM_MS = 5_000L
        const val REMOTE_QUEUE_ATTEMPTS = 5
    }
}

internal fun resolveLocalSource(track: Track): LocalMediaSource? {
    val file = resolveLocalFile(track.offlinePath) ?: return null
    return LocalMediaSource(
        url = file.toUri().toASCIIString(),
        label = track.offlineMediaLabel.ifBlank { "Local" },
        sizeBytes = runCatching { java.nio.file.Files.size(file) }.getOrDefault(0L),
        durationMs = track.durationMs,
        sponsorSegments = track.offlineSponsorSegments
    )
}

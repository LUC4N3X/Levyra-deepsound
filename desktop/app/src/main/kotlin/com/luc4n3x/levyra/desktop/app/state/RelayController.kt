package com.luc4n3x.levyra.desktop.app.state

import com.luc4n3x.levyra.desktop.core.localHostName
import com.luc4n3x.levyra.desktop.core.localmusic.LocalLibraryStore
import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.desktop.core.model.videoId
import com.luc4n3x.levyra.desktop.core.relay.DesktopRelaySecureStore
import com.luc4n3x.levyra.desktop.core.relay.JmdnsRelayDiscovery
import com.luc4n3x.levyra.desktop.core.storage.AppPaths
import com.luc4n3x.levyra.desktop.core.storage.LibraryStore
import com.luc4n3x.levyra.desktop.core.storage.SettingsStore
import com.luc4n3x.levyra.desktop.player.PlaybackStatus
import com.luc4n3x.levyra.desktop.player.PlayerQueue
import com.luc4n3x.levyra.desktop.player.RepeatMode
import com.luc4n3x.levyra.feature.relay.RelayAdoptResult
import com.luc4n3x.levyra.feature.relay.RelayCommand
import com.luc4n3x.levyra.feature.relay.RelayEngine
import com.luc4n3x.levyra.feature.relay.RelayLibraryPage
import com.luc4n3x.levyra.feature.relay.RelayPlatform
import com.luc4n3x.levyra.feature.relay.RelayPlaybackPort
import com.luc4n3x.levyra.feature.relay.RelayPlayerState
import com.luc4n3x.levyra.feature.relay.RelayProtocol
import com.luc4n3x.levyra.feature.relay.RelayRemoteSnapshot
import com.luc4n3x.levyra.feature.relay.RelayRepeat
import com.luc4n3x.levyra.feature.relay.RelaySession
import com.luc4n3x.levyra.feature.relay.RelayState
import com.luc4n3x.levyra.feature.relay.RelayTrack
import com.luc4n3x.levyra.feature.relay.RelayTransferPolicy
import com.luc4n3x.levyra.feature.relay.RelayTrustStore
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

interface RelayRouter {
    val controlledDeviceId: String?

    val remoteState: RelayPlayerState?

    fun route(command: (RelayPlayerState) -> RelayCommand): Boolean

    fun routePlay(tracks: List<Track>, index: Int): Boolean

    suspend fun awaitRemote(ready: (RelayPlayerState) -> Boolean): Boolean
}

class RelayController(
    private val scope: CoroutineScope,
    paths: AppPaths,
    private val settingsStore: SettingsStore,
    private val playback: PlaybackController,
    private val localLibrary: LocalLibraryStore,
    private val library: LibraryStore
) : RelayRouter {
    private val port = DesktopRelayPort()
    private val playRequests = AtomicLong()
    @Volatile private var localSwitch: Job? = null
    private val engine = RelayEngine(
        scope = scope,
        trust = RelayTrustStore(DesktopRelaySecureStore(paths.root)),
        discovery = JmdnsRelayDiscovery(),
        port = port,
        portContext = Dispatchers.Default.limitedParallelism(1),
        platform = RelayPlatform.current(),
        initialName = settingsStore.current.relayDeviceName.ifBlank { defaultDeviceName() },
        initialVisible = settingsStore.current.relayVisible
    )

    val state: StateFlow<RelayState> = engine.state

    @OptIn(ExperimentalCoroutinesApi::class)
    val playerState: StateFlow<PlaybackUiState> = engine.state
        .map { relay -> relay.remote?.takeIf { relay.controllingRemote } }
        .distinctUntilChanged()
        .flatMapLatest { remote ->
            if (remote == null) {
                playback.state
            } else {
                val base = remote.toUiState()
                flow {
                    while (true) {
                        emit(base.copy(positionMs = remote.positionAt(System.currentTimeMillis())))
                        delay(REMOTE_TICK_MS)
                    }
                }
            }
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), playback.state.value)

    fun start() {
        playback.relayRouter = this
        if (settingsStore.current.relayActivated) engine.start()
    }

    fun activate() {
        if (!settingsStore.current.relayActivated) settingsStore.update { it.copy(relayActivated = true) }
        engine.start()
    }

    fun hasLocalQueue(): Boolean = !playback.state.value.queue.isEmpty

    fun shutdown() {
        playback.relayRouter = null
        engine.shutdown()
    }

    fun setBrowsing(browsing: Boolean) = engine.setBrowsing(browsing)

    fun connect(deviceId: String) = engine.connect(deviceId)

    fun disconnect() = engine.disconnect()

    fun transferTo(deviceId: String) = engine.transferTo(deviceId)

    fun takeHere() = engine.takeHere()

    fun command(command: RelayCommand) = engine.command(command)

    fun decidePairing(requestId: Long, approved: Boolean) = engine.decidePairing(requestId, approved)

    fun revoke(deviceId: String) = engine.revoke(deviceId)

    fun dismissNotice(id: Long) = engine.dismissNotice(id)

    suspend fun library(query: String, offset: Int, limit: Int): RelayLibraryPage? = engine.library(query, offset, limit)

    suspend fun artwork(trackId: String): ByteArray? = engine.artwork(trackId)

    fun setVisible(visible: Boolean) {
        settingsStore.update { it.copy(relayVisible = visible) }
        engine.setVisible(visible)
    }

    fun setDeviceName(name: String) {
        val clean = RelayProtocol.sanitizeName(name)
        settingsStore.update { it.copy(relayDeviceName = clean) }
        engine.setName(clean.ifBlank { defaultDeviceName() })
    }

    override fun route(command: (RelayPlayerState) -> RelayCommand): Boolean {
        val current = engine.state.value
        if (!current.controllingRemote) return false
        current.remote?.state?.let { engine.command(command(it)) }
        return true
    }

    override fun routePlay(tracks: List<Track>, index: Int): Boolean {
        val request = playRequests.incrementAndGet()
        localSwitch?.cancel()
        if (!engine.state.value.controllingRemote) return false
        if (tracks.any { it.isLocalFile }) {
            val connection = engine.connection
            localSwitch = scope.launch {
                if (engine.pauseRemoteAndDisconnect(connection) && playRequests.get() == request) {
                    playback.local { playback.playTracks(tracks, index) }
                }
            }
            return true
        }
        return engine.command(RelayCommand.PlayTracks(tracks.take(RelayPlayerState.MAX_QUEUE).map { it.toRelay() }, index))
    }

    override val controlledDeviceId: String?
        get() = engine.state.value.takeIf { it.controllingRemote }?.activeDeviceId

    override val remoteState: RelayPlayerState?
        get() = engine.state.value.remote?.state

    override suspend fun awaitRemote(ready: (RelayPlayerState) -> Boolean): Boolean = engine.awaitRemote(ready)

    private inner class DesktopRelayPort : RelayPlaybackPort {
        override fun state(): RelayPlayerState {
            val current = playback.state.value
            val queue = current.queue
            return RelayPlayerState(
                track = current.current?.toRelay(),
                playing = current.isPlaying,
                buffering = current.playbackRequested && current.isBusy,
                positionMs = current.positionMs,
                durationMs = current.durationMs,
                shuffle = queue.shuffle,
                repeat = queue.repeat.toRelay(),
                volume = if (current.muted) 0 else current.volume,
                queue = queue.items.take(RelayPlayerState.MAX_QUEUE).map { it.toRelay() },
                queueIndex = queue.index
            )
        }

        override suspend fun execute(command: RelayCommand) = playback.local {
            val current = playback.state.value
            when (command) {
                RelayCommand.Play -> if (!current.playbackRequested) playback.togglePlayPause()
                RelayCommand.Pause -> playback.pauseLocalPlayback()
                RelayCommand.Next -> playback.next()
                RelayCommand.Previous -> playback.previous()
                is RelayCommand.Seek -> playback.seekTo(command.positionMs)
                is RelayCommand.Volume -> playback.setVolume(command.percent)
                is RelayCommand.Shuffle -> if (current.queue.shuffle != command.enabled) playback.toggleShuffle()
                is RelayCommand.Repeat -> repeat(RepeatMode.entries.size) {
                    if (playback.state.value.queue.repeat.toRelay() != command.mode) playback.cycleRepeat()
                }
                is RelayCommand.Jump -> if (command.index in current.queue.items.indices) playback.jumpTo(command.index)
                is RelayCommand.Remove -> if (command.index in current.queue.items.indices) playback.removeFromQueue(command.index)
                RelayCommand.ClearQueue -> playback.clearQueue()
                is RelayCommand.PlayTracks -> playback.playTracks(command.tracks.map { it.toDesktop() }, command.index)
                is RelayCommand.Enqueue -> {
                    val queued = current.queue.items
                    val tracks = command.tracksFor(queued.map { it.toRelay() }).map { it.toDesktop() }
                    when {
                        command.continues.isNotEmpty() ->
                            playback.continueLocalQueue(queued.filter { it.toRelay().id in command.continues }, tracks, command.mix)
                        command.next -> playback.enqueueNext(tracks)
                        else -> playback.enqueueLast(tracks)
                    }
                }
                is RelayCommand.PlayLibrary -> {
                    val byId = libraryTracks().associateBy { it.id }
                    val tracks = command.trackIds.mapNotNull(byId::get)
                    val start = command.trackIds.getOrNull(command.index)?.let { id -> tracks.indexOfFirst { it.id == id } } ?: 0
                    if (tracks.isNotEmpty()) playback.playTracks(tracks, start.coerceAtLeast(0))
                }
            }
        }

        override suspend fun adopt(session: RelaySession): RelayAdoptResult {
            val locals = localLibrary.current.tracks.filter { it.available }
                .associateBy { RelayTransferPolicy.matchKey(it.title, it.artist) }
            val (portable, skipped) = RelayTransferPolicy.adoptable(session) { track ->
                locals[RelayTransferPolicy.matchKey(track.title, track.artist)]?.toTrack()?.toRelay()
            }
            if (portable.isEmpty) return RelayAdoptResult(false, skipped)
            val localById = locals.values.map { it.toTrack() }.associateBy { it.id }
            playback.local {
                playback.adoptSession(
                    tracks = portable.tracks.map { localById[it.id] ?: it.toDesktop() },
                    index = portable.index,
                    positionMs = portable.positionMs,
                    shuffle = portable.shuffle,
                    repeat = portable.repeat.toDesktop(),
                    play = portable.playing
                )
            }
            return RelayAdoptResult(true, skipped)
        }

        override suspend fun release(maxQueue: Int): RelaySession? {
            val current = playback.state.value
            val queue = current.queue
            if (queue.isEmpty || queue.current == null || queue.items.size > maxQueue) return null
            val session = RelaySession(
                tracks = queue.items.map { it.toRelay() },
                index = queue.index,
                positionMs = current.positionMs,
                playing = current.playbackRequested,
                shuffle = queue.shuffle,
                repeat = queue.repeat.toRelay()
            )
            if (session.playing) playback.pauseLocalPlayback()
            return session
        }

        override suspend fun resume() = playback.local {
            if (!playback.state.value.playbackRequested) playback.togglePlayPause()
        }

        override suspend fun library(query: String, offset: Int, limit: Int): RelayLibraryPage {
            val needle = query.trim()
            val matches = libraryTracks().filter { track ->
                needle.isEmpty() || track.title.contains(needle, true) || track.artist.contains(needle, true) ||
                    track.album.contains(needle, true)
            }
            val page = matches.drop(offset).take(limit.coerceIn(1, RelayLibraryPage.MAX_PAGE))
            return RelayLibraryPage(matches.size, offset, page.map { it.toRelay() })
        }

        override suspend fun artwork(trackId: String): ByteArray? = withContext(Dispatchers.IO) {
            val local = localLibrary.current.tracks.firstOrNull { it.toTrack().id == trackId } ?: return@withContext null
            val path = local.artworkPath.takeIf { it.isNotBlank() }?.let { runCatching { Path.of(it) }.getOrNull() }
                ?: return@withContext null
            runCatching {
                if (Files.isRegularFile(path) && Files.size(path) <= RelayProtocol.MAX_ARTWORK_BYTES) Files.readAllBytes(path) else null
            }.getOrNull()
        }
    }

    private fun libraryTracks(): List<Track> {
        val locals = localLibrary.current.tracks
            .filter { it.available }
            .sortedWith(compareBy({ it.effectiveAlbumArtist.lowercase() }, { it.album.lowercase() }, { it.discNumber }, { it.trackNumber }))
            .map { it.toTrack() }
        return (locals + library.current.favorites).distinctBy { it.id }
    }

    private companion object {
        const val REMOTE_TICK_MS = 500L
        val youtubeId = Regex("[A-Za-z0-9_-]{11}")

        fun defaultDeviceName(): String =
            System.getenv("COMPUTERNAME")?.takeIf { it.isNotBlank() }
                ?: localHostName()
                ?: System.getProperty("user.name").orEmpty().ifBlank { "Desktop" }

        fun Track.toRelay(): RelayTrack = relayTrackOf(this)

        fun RelayTrack.toDesktop(): Track = Track(
            id = id,
            title = title,
            artist = artist,
            album = album,
            videoUrl = if (youtubeId.matches(id)) Track.watchUrlOf(id) else "",
            artworkUrl = artworkUrl,
            durationMs = durationMs,
            explicit = explicit.takeIf { it },
            isrc = isrc
        )

        fun RepeatMode.toRelay(): RelayRepeat = when (this) {
            RepeatMode.OFF -> RelayRepeat.Off
            RepeatMode.ALL -> RelayRepeat.All
            RepeatMode.ONE -> RelayRepeat.One
        }

        fun RelayRemoteSnapshot.toUiState(): PlaybackUiState {
            val remote = state
            val items = remote.queue.map { it.toDesktop() }.ifEmpty { listOfNotNull(remote.track?.toDesktop()) }
            val index = if (remote.queue.isEmpty()) 0 else remote.queueIndex.coerceIn(0, items.lastIndex)
            return PlaybackUiState(
                queue = PlayerQueue(items = items, original = items, index = if (items.isEmpty()) -1 else index,
                    shuffle = remote.shuffle, repeat = remote.repeat.toDesktop()),
                status = when {
                    remote.track == null -> PlaybackStatus.IDLE
                    remote.buffering -> PlaybackStatus.BUFFERING
                    remote.playing -> PlaybackStatus.PLAYING
                    else -> PlaybackStatus.PAUSED
                },
                durationMs = remote.durationMs,
                volume = remote.volume
            )
        }

        fun RelayRepeat.toDesktop(): RepeatMode = when (this) {
            RelayRepeat.Off -> RepeatMode.OFF
            RelayRepeat.All -> RepeatMode.ALL
            RelayRepeat.One -> RepeatMode.ONE
        }
    }
}

internal fun relayTrackOf(track: Track): RelayTrack = RelayTrack(
    id = if (track.isLocalFile) track.id else track.videoId,
    title = track.title,
    artist = track.artist,
    album = track.album,
    durationMs = track.durationMs,
    artworkUrl = track.artworkUrl.takeIf(RelayProtocol::isSafeArtworkUrl).orEmpty(),
    isrc = track.isrc,
    explicit = track.explicit == true
)

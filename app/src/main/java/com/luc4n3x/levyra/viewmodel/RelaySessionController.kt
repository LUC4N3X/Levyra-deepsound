package com.luc4n3x.levyra.viewmodel

import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.luc4n3x.levyra.data.LevyraPreferences
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.relay.AndroidRelayDiscovery
import com.luc4n3x.levyra.feature.relay.AndroidRelaySecureStore
import com.luc4n3x.levyra.feature.relay.RelayAdoptResult
import com.luc4n3x.levyra.feature.relay.RelayCommand
import com.luc4n3x.levyra.feature.relay.RelayEngine
import com.luc4n3x.levyra.feature.relay.RelayLibraryPage
import com.luc4n3x.levyra.feature.relay.RelayPlatform
import com.luc4n3x.levyra.feature.relay.RelayPlaybackPort
import com.luc4n3x.levyra.feature.relay.RelayPlayerState
import com.luc4n3x.levyra.feature.relay.RelayProtocol
import com.luc4n3x.levyra.feature.relay.RelaySession
import com.luc4n3x.levyra.feature.relay.RelayState
import com.luc4n3x.levyra.feature.relay.RelayTrack
import com.luc4n3x.levyra.feature.relay.RelayTransferPolicy
import com.luc4n3x.levyra.feature.relay.RelayTrustStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

internal interface RelayPlayerBridge {
    fun snapshot(): RelayPlayerState

    fun execute(command: RelayCommand)

    fun adopt(tracks: List<Track>, session: RelaySession)

    fun release(maxQueue: Int): RelaySession?

    fun resume()

    fun libraryTracks(): List<Track>

    fun acceptsRemoteControl(): Boolean
}

internal class RelaySessionController(
    scope: CoroutineScope,
    context: Context,
    private val preferences: LevyraPreferences,
    private val bridge: RelayPlayerBridge
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private val engine = RelayEngine(
        scope = scope,
        trust = RelayTrustStore(AndroidRelaySecureStore(appContext)),
        discovery = AndroidRelayDiscovery(appContext),
        port = AndroidRelayPort(),
        portContext = Dispatchers.Main.immediate,
        platform = RelayPlatform.Android,
        initialName = preferences.relayDeviceName().ifBlank { defaultDeviceName(appContext) },
        initialVisible = preferences.relayVisible()
    )

    val state: StateFlow<RelayState> = engine.state

    fun startIfActivated() {
        if (preferences.relayActivated() && hasLocalNetworkAccess()) engine.start()
    }

    fun activate() {
        if (!hasLocalNetworkAccess()) return
        if (!preferences.relayActivated()) preferences.setRelayActivated()
        engine.start()
    }

    fun shutdown() = engine.shutdown()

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
        preferences.setRelayVisible(visible)
        engine.setVisible(visible)
    }

    fun setDeviceName(name: String) {
        val clean = RelayProtocol.sanitizeName(name)
        preferences.setRelayDeviceName(clean)
        engine.setName(clean.ifBlank { defaultDeviceName(appContext) })
    }

    private fun hasLocalNetworkAccess(): Boolean =
        Build.VERSION.SDK_INT < LOCAL_NETWORK_PERMISSION_SDK ||
            ContextCompat.checkSelfPermission(appContext, ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED

    private fun volumePercent(): Int {
        val manager = audioManager ?: return 0
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return manager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max
    }

    private fun setVolumePercent(percent: Int) {
        val manager = audioManager ?: return
        val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        runCatching {
            manager.setStreamVolume(AudioManager.STREAM_MUSIC, (percent.coerceIn(0, 100) * max + 50) / 100, 0)
        }
    }

    private inner class AndroidRelayPort : RelayPlaybackPort {
        override fun state(): RelayPlayerState = bridge.snapshot().copy(volume = volumePercent())

        override suspend fun execute(command: RelayCommand) {
            if (!bridge.acceptsRemoteControl()) return
            when (command) {
                is RelayCommand.Volume -> setVolumePercent(command.percent)
                is RelayCommand.PlayLibrary -> {
                    val byId = bridge.libraryTracks().associateBy(Track::id)
                    val tracks = command.trackIds.mapNotNull(byId::get)
                    if (tracks.isEmpty()) return
                    val selected = command.trackIds.getOrNull(command.index)?.let(byId::get)
                    val index = selected?.let(tracks::indexOf)?.takeIf { it >= 0 } ?: 0
                    bridge.adopt(tracks, freshSession(tracks.map(::relayTrackOf), index))
                }
                is RelayCommand.PlayTracks -> {
                    val tracks = command.tracks.map(::trackFromRelay)
                    if (tracks.isEmpty()) return
                    bridge.adopt(tracks, freshSession(command.tracks, command.index.coerceIn(0, tracks.lastIndex)))
                }
                else -> bridge.execute(command)
            }
        }

        private fun freshSession(tracks: List<RelayTrack>, index: Int): RelaySession {
            val current = bridge.snapshot()
            return RelaySession(tracks, index, 0L, playing = true, shuffle = current.shuffle, repeat = current.repeat)
        }

        override suspend fun adopt(session: RelaySession): RelayAdoptResult {
            if (!bridge.acceptsRemoteControl()) return RelayAdoptResult(accepted = false)
            val local = bridge.libraryTracks()
            val byKey = local.associateBy { RelayTransferPolicy.matchKey(it.title, it.artist) }
            val byId = local.associateBy(Track::id)
            val (portable, skipped) = RelayTransferPolicy.adoptable(session) { remote ->
                byKey[RelayTransferPolicy.matchKey(remote.title, remote.artist)]?.let(::relayTrackOf)
            }
            if (portable.isEmpty) return RelayAdoptResult(accepted = false, skipped = skipped)
            val tracks = portable.tracks.map { relay -> byId[relay.id] ?: trackFromRelay(relay) }
            bridge.adopt(tracks, portable)
            return RelayAdoptResult(accepted = true, skipped = skipped)
        }

        override suspend fun release(maxQueue: Int): RelaySession? = bridge.release(maxQueue)

        override suspend fun resume() = bridge.resume()

        override suspend fun library(query: String, offset: Int, limit: Int): RelayLibraryPage {
            val songs = bridge.libraryTracks()
            return withContext(Dispatchers.Default) {
                val needle = query.trim()
                val matches = if (needle.isEmpty()) songs else songs.filter {
                    it.title.contains(needle, ignoreCase = true) ||
                        it.artist.contains(needle, ignoreCase = true) ||
                        it.album.contains(needle, ignoreCase = true)
                }
                val start = offset.coerceIn(0, matches.size)
                val end = (start + limit.coerceIn(1, RelayLibraryPage.MAX_PAGE)).coerceAtMost(matches.size)
                RelayLibraryPage(matches.size, start, matches.subList(start, end).map(::relayTrackOf))
            }
        }

        override suspend fun artwork(trackId: String): ByteArray? {
            val track = bridge.libraryTracks().firstOrNull { it.id == trackId } ?: return null
            val uri = track.largeThumbnailUrl.ifBlank { track.thumbnailUrl }
            if (!uri.startsWith("content://") && !uri.startsWith("file://")) return null
            return withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.openInputStream(Uri.parse(uri))?.use { input ->
                        val bytes = input.readNBytesCompat(RelayProtocol.MAX_ARTWORK_BYTES + 1)
                        bytes.takeIf { it.isNotEmpty() && it.size <= RelayProtocol.MAX_ARTWORK_BYTES }
                    }
                }.getOrNull()
            }
        }
    }

    private companion object {
        const val ACCESS_LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
        const val LOCAL_NETWORK_PERMISSION_SDK = 37

        fun defaultDeviceName(context: Context): String =
            runCatching { Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME) }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: listOf(Build.MANUFACTURER, Build.MODEL).filter { it.isNotBlank() }.distinct().joinToString(" ").ifBlank { "Android" }
    }
}

private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    while (out.size() < limit) {
        val read = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (read < 0) break
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}

internal fun relayTrackOf(track: Track): RelayTrack = RelayTrack(
    id = track.id,
    title = track.title,
    artist = track.artist,
    album = track.album,
    durationMs = track.durationMs,
    artworkUrl = track.largeThumbnailUrl.ifBlank { track.thumbnailUrl }.takeIf(RelayProtocol::isSafeArtworkUrl).orEmpty(),
    isrc = track.isrc,
    explicit = track.explicit
)

internal fun trackFromRelay(track: RelayTrack): Track = Track(
    id = track.id,
    title = track.title,
    artist = track.artist,
    album = track.album,
    durationMs = track.durationMs,
    streamUrl = "",
    videoUrl = "",
    thumbnailUrl = track.artworkUrl,
    largeThumbnailUrl = track.artworkUrl,
    source = RELAY_TRACK_SOURCE,
    moodTags = emptySet(),
    energy = 0,
    vocal = 0,
    replayScore = 0,
    cacheScore = 0,
    accentStart = 0,
    accentEnd = 0,
    isrc = track.isrc,
    explicit = track.explicit
)

private const val RELAY_TRACK_SOURCE = "Relay"

package com.luc4n3x.levyra.feature.relay

import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

internal class MemorySecureStore : RelaySecureStore {
    val values = ConcurrentHashMap<String, String>()

    override fun read(name: String): String? = values[name]

    override fun write(name: String, value: String) {
        values[name] = value
    }

    override fun clear(name: String) {
        values.remove(name)
    }
}

internal fun relayTrack(id: String, title: String = "Song $id", artist: String = "Artist") =
    RelayTrack(id = id, title = title, artist = artist, durationMs = 180_000L, artworkUrl = "https://i.ytimg.com/$id.jpg")

internal class FakePlaybackPort(
    var current: RelayPlayerState = RelayPlayerState(),
    private val localLibrary: Map<String, RelayTrack> = emptyMap()
) : RelayPlaybackPort {
    val commands = CopyOnWriteArrayList<RelayCommand>()
    val adopted = CopyOnWriteArrayList<RelaySession>()
    var acceptAdopt = true
    var onAdopted: () -> Unit = {}
    var onState: () -> Unit = {}
    var resumed = 0

    override fun state(): RelayPlayerState {
        onState()
        return current
    }

    override suspend fun execute(command: RelayCommand) {
        commands += command
        when (command) {
            RelayCommand.Play -> current = current.copy(playing = true, revision = current.revision + 1)
            RelayCommand.Pause -> current = current.copy(playing = false, revision = current.revision + 1)
            is RelayCommand.Volume -> current = current.copy(volume = command.percent)
            else -> Unit
        }
    }

    override suspend fun adopt(session: RelaySession): RelayAdoptResult {
        if (!acceptAdopt) return RelayAdoptResult(false)
        val (portable, skipped) = RelayTransferPolicy.adoptable(session) { track ->
            localLibrary[RelayTransferPolicy.matchKey(track.title, track.artist)]
        }
        if (portable.isEmpty) return RelayAdoptResult(false, skipped)
        adopted += portable
        current = current.copy(
            track = portable.tracks[portable.index],
            queue = portable.tracks,
            queueIndex = portable.index,
            positionMs = portable.positionMs,
            playing = portable.playing,
            revision = current.revision + 1
        )
        onAdopted()
        return RelayAdoptResult(true, skipped)
    }

    override suspend fun release(maxQueue: Int): RelaySession? {
        val track = current.track ?: return null
        if (current.queue.size > maxQueue) return null
        val session = RelaySession(
            tracks = current.queue.ifEmpty { listOf(track) },
            index = current.queueIndex.coerceAtLeast(0),
            positionMs = current.positionMs,
            playing = current.playing,
            shuffle = current.shuffle,
            repeat = current.repeat
        )
        current = current.copy(playing = false, revision = current.revision + 1)
        return session
    }

    override suspend fun resume() {
        resumed++
        current = current.copy(playing = true)
    }

    override suspend fun library(query: String, offset: Int, limit: Int): RelayLibraryPage {
        val all = (1..250).map { relayTrack("local:$it", "Library $it") }.filter { it.title.contains(query, ignoreCase = true) }
        return RelayLibraryPage(all.size, offset, all.drop(offset).take(limit))
    }

    override suspend fun artwork(trackId: String): ByteArray? = if (trackId == "local:1") byteArrayOf(1, 2, 3) else null
}

internal class FakeDiscovery : RelayDiscovery {
    val found = MutableStateFlow<List<RelayEndpoint>>(emptyList())
    var advert: RelayAdvert? = null

    override fun advertise(advert: RelayAdvert) {
        this.advert = advert
    }

    override fun stopAdvertising() {
        advert = null
    }

    override fun browse(): Flow<List<RelayEndpoint>> = found
}

internal val loopback: InetAddress = InetAddress.getLoopbackAddress()

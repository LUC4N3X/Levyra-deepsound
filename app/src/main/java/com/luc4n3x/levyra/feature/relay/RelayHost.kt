package com.luc4n3x.levyra.feature.relay

import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class RelayPairingRequest(
    val requestId: Long,
    val peer: RelayPeer,
    val code: String
)

internal object RelayStateDiff {
    const val POSITION_JUMP_MS = 2_500L

    fun queueSignature(state: RelayPlayerState): Int = state.queue.fold(state.queue.size) { hash, track ->
        31 * hash + track.id.hashCode()
    }

    fun isMeaningfulChange(previous: RelayPlayerState?, next: RelayPlayerState, elapsedMs: Long): Boolean {
        previous ?: return true
        if (previous.track?.id != next.track?.id || previous.playing != next.playing ||
            previous.buffering != next.buffering || previous.shuffle != next.shuffle ||
            previous.repeat != next.repeat || previous.volume != next.volume ||
            previous.queueIndex != next.queueIndex || previous.durationMs != next.durationMs ||
            queueSignature(previous) != queueSignature(next)
        ) {
            return true
        }
        val expected = if (previous.playing) previous.positionMs + elapsedMs else previous.positionMs
        return kotlin.math.abs(next.positionMs - expected) > POSITION_JUMP_MS
    }
}

class RelayHost(
    private val scope: CoroutineScope,
    private val trust: RelayTrustStore,
    private val port: RelayPlaybackPort,
    private val portContext: CoroutineContext,
    private val selfName: () -> String,
    private val platform: RelayPlatform,
    private val bindAddress: InetAddress? = null,
    private val canAdopt: () -> Boolean = { true },
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val sessions = ConcurrentHashMap.newKeySet<RelayChannel>()
    private val clients = mutableSetOf<Socket>()
    private val pendingDecisions = ConcurrentHashMap<Long, CompletableDeferred<Boolean>>()
    private val stateLock = Mutex()
    private val _pairingRequest = MutableStateFlow<RelayPairingRequest?>(null)
    private val _controllers = MutableStateFlow<List<RelayPeer>>(emptyList())
    @Volatile private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var broadcastJob: Job? = null
    private var nextRequestId = 1L

    val pairingRequest: StateFlow<RelayPairingRequest?> = _pairingRequest.asStateFlow()
    val controllers: StateFlow<List<RelayPeer>> = _controllers.asStateFlow()
    val isRunning: Boolean get() = serverSocket?.isClosed == false

    suspend fun start(): Int? = withContext(Dispatchers.IO) {
        synchronized(this@RelayHost) {
            serverSocket?.takeIf { !it.isClosed }?.let { return@synchronized it.localPort }
            val socket = ServerSocket()
            try {
                socket.reuseAddress = true
                socket.bind(InetSocketAddress(bindAddress, 0), ACCEPT_BACKLOG)
            } catch (_: IOException) {
                runCatching { socket.close() }
                return@synchronized null
            }
            serverSocket = socket
            acceptJob = scope.launch(Dispatchers.IO) { acceptLoop(socket) }
            socket.localPort
        }
    }

    @Synchronized
    fun stop() {
        val server = serverSocket
        serverSocket = null
        acceptJob?.cancel()
        acceptJob = null
        broadcastJob?.cancel()
        broadcastJob = null
        runCatching { server?.close() }
        clients.forEach { runCatching { it.close() } }
        clients.clear()
        sessions.clear()
        pendingDecisions.values.forEach { it.complete(false) }
        pendingDecisions.clear()
        _pairingRequest.value = null
        refreshControllers()
    }

    fun decide(requestId: Long, approved: Boolean) {
        pendingDecisions.remove(requestId)?.complete(approved)
        _pairingRequest.update { current -> current?.takeIf { it.requestId != requestId } }
    }

    fun disconnect(deviceId: String) {
        sessions.filter { it.peer.deviceId == deviceId }.forEach { channel ->
            runCatching { channel.send(RelayMessage.Bye("revoked")) }
            channel.close()
        }
    }

    private suspend fun acceptLoop(server: ServerSocket) = coroutineScope {
        while (isActive && !server.isClosed) {
            val client = try {
                runInterruptible { server.accept() }
            } catch (error: CancellationException) {
                throw error
            } catch (_: IOException) {
                return@coroutineScope
            }
            val admitted = synchronized(this@RelayHost) {
                serverSocket === server && isLocalPeer(client.inetAddress) &&
                    clients.size < MAX_CONTROLLERS + MAX_HANDSHAKES && clients.add(client)
            }
            if (!admitted) {
                runCatching { client.close() }
                continue
            }
            launch { handle(server, client) }.invokeOnCompletion {
                synchronized(this@RelayHost) { clients.remove(client) }
                runCatching { client.close() }
            }
        }
    }

    private suspend fun handle(server: ServerSocket, socket: Socket) {
        val channel = runCatching { RelayChannel(socket) }.getOrElse {
            runCatching { socket.close() }
            return
        }
        try {
            runInterruptible { channel.acceptAsServer(trust.identity(), selfName(), platform) }
            val peer = channel.peer
            if (peer.deviceId == trust.identity().deviceId) {
                channel.close()
                return
            }
            val welcome = runInterruptible { channel.receive() } as? RelayMessage.Welcome ?: return
            if (welcome.trusted && trust.isTrusted(peer)) {
                trust.rename(peer)
                channel.send(RelayMessage.Welcome(trusted = true))
            } else if (!pair(server, channel, peer)) {
                return
            }
            channel.openSession()
            val attached = stateLock.withLock {
                deliver(channel, RelayMessage.State(portCall(RelayPlayerState()) { port.state() }, includesQueue = true))
                synchronized(this) {
                    if (serverSocket !== server || sessions.size >= MAX_CONTROLLERS) false else {
                        sessions.add(channel)
                        refreshControllers()
                        ensureBroadcasting()
                        true
                    }
                }
            }
            if (!attached) return
            serve(channel)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
        } finally {
            channel.close()
            sessions.remove(channel)
            refreshControllers()
        }
    }

    private suspend fun pair(server: ServerSocket, channel: RelayChannel, peer: RelayPeer): Boolean {
        val decision = CompletableDeferred<Boolean>()
        val requestId = synchronized(this) {
            if (serverSocket !== server) return false
            if (_pairingRequest.value != null) null else nextRequestId++.also { id ->
                pendingDecisions[id] = decision
                _pairingRequest.value = RelayPairingRequest(id, peer, channel.pairingCode)
            }
        }
        if (requestId == null) {
            channel.send(RelayMessage.Bye("busy"))
            return false
        }
        val approved = try {
            channel.send(RelayMessage.Welcome(trusted = false))
            withTimeoutOrNull(PAIRING_TIMEOUT_MS) { decision.await() } ?: false
        } finally {
            pendingDecisions.remove(requestId)
            _pairingRequest.update { current -> current?.takeIf { it.requestId != requestId } }
        }
        if (serverSocket !== server) return false
        if (approved) trust.trust(peer)
        channel.send(RelayMessage.Paired(approved))
        return approved
    }

    private suspend fun serve(channel: RelayChannel) {
        while (true) {
            val message = runInterruptible { channel.receive() }
            if (!trust.isTrusted(channel.peer)) return
            when (message) {
                is RelayMessage.Command -> portCall(Unit) { port.execute(message.command) }
                is RelayMessage.LibraryRequest -> {
                    val page = portCall(RelayLibraryPage.Empty) { port.library(message.query, message.offset, message.limit) }
                    channel.send(RelayMessage.LibraryResponse(message.requestId, page))
                }
                is RelayMessage.ArtworkRequest -> {
                    val data = portCall(null) { port.artwork(message.trackId) }
                    channel.send(RelayMessage.ArtworkResponse(message.requestId, data))
                }
                is RelayMessage.Adopt -> {
                    val result = if (!canAdopt()) {
                        RelayAdoptResult(false)
                    } else {
                        portCall(RelayAdoptResult(false)) { port.adopt(message.session) }
                    }
                    channel.send(RelayMessage.AdoptResponse(message.requestId, result))
                }
                is RelayMessage.Release -> {
                    val session = portCall(null) { port.release(message.maxQueue) }
                    channel.send(RelayMessage.ReleaseResponse(message.requestId, session))
                }
                RelayMessage.Ping -> channel.send(RelayMessage.Pong)
                is RelayMessage.Bye -> return
                else -> Unit
            }
        }
    }

    private suspend fun <T> portCall(fallback: T, block: suspend () -> T): T = try {
        withContext(portContext) { block() }
    } catch (error: CancellationException) {
        throw error
    } catch (_: RuntimeException) {
        fallback
    }

    private fun ensureBroadcasting() {
        if (broadcastJob?.isActive == true) return
        broadcastJob = scope.launch(Dispatchers.IO) {
            var previous: RelayPlayerState? = null
            var previousQueue = 0
            var lastSentAt = clock()
            while (isActive && sessions.isNotEmpty()) {
                delay(BROADCAST_INTERVAL_MS)
                stateLock.withLock {
                    val state = portCall<RelayPlayerState?>(null) { port.state() } ?: return@withLock
                    val now = clock()
                    val elapsed = now - lastSentAt
                    if (RelayStateDiff.isMeaningfulChange(previous, state, elapsed) || elapsed >= RESYNC_INTERVAL_MS) {
                        val queueSignature = RelayStateDiff.queueSignature(state)
                        val message = RelayMessage.State(state, includesQueue = queueSignature != previousQueue)
                        coroutineScope { sessions.forEach { channel -> launch { deliver(channel, message) } } }
                        previous = state
                        previousQueue = queueSignature
                        lastSentAt = now
                    }
                }
            }
        }
    }

    private suspend fun deliver(channel: RelayChannel, message: RelayMessage) = coroutineScope {
        val watchdog = launch {
            delay(WRITE_TIMEOUT_MS)
            channel.close()
        }
        try {
            withContext(Dispatchers.IO) { channel.send(message) }
        } catch (_: IOException) {
            channel.close()
        } finally {
            watchdog.cancel()
        }
    }

    private fun refreshControllers() {
        _controllers.value = sessions.map { it.peer }.distinctBy { it.deviceId }
    }

    private fun isLocalPeer(address: InetAddress?): Boolean {
        address ?: return false
        return address.isLoopbackAddress || address.isSiteLocalAddress || address.isLinkLocalAddress ||
            isUniqueLocalIpv6(address) || isCarrierGradeNat(address)
    }

    private fun isUniqueLocalIpv6(address: InetAddress): Boolean {
        val bytes = address.address
        return bytes.size == 16 && bytes[0].toInt() and 0xfe == 0xfc
    }

    private fun isCarrierGradeNat(address: InetAddress): Boolean {
        val bytes = address.address
        return bytes.size == 4 && bytes[0].toInt() and 0xff == 100 && bytes[1].toInt() and 0xc0 == 64
    }

    companion object {
        const val PAIRING_TIMEOUT_MS = 60_000L
        const val BROADCAST_INTERVAL_MS = 500L
        const val RESYNC_INTERVAL_MS = 5_000L
        const val WRITE_TIMEOUT_MS = 5_000L
        const val MAX_CONTROLLERS = 8
        private const val MAX_HANDSHAKES = 4
        private const val ACCEPT_BACKLOG = 8
    }
}

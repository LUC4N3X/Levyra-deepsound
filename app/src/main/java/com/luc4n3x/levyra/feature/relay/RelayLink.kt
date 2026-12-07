package com.luc4n3x.levyra.feature.relay

import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.security.GeneralSecurityException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

sealed interface RelayLinkStatus {
    data object Idle : RelayLinkStatus
    data object Connecting : RelayLinkStatus
    data class Pairing(val code: String) : RelayLinkStatus
    data object Connected : RelayLinkStatus
    data class Lost(val reason: RelayLinkFailure) : RelayLinkStatus
}

enum class RelayLinkFailure {
    Unreachable,
    Denied,
    Busy,
    IdentityChanged,
    Revoked,
    Closed,
    Protocol
}

data class RelayRemoteSnapshot(val state: RelayPlayerState, val receivedAtMs: Long) {
    fun positionAt(nowMs: Long): Long {
        if (!state.playing) return state.positionMs
        val predicted = state.positionMs + (nowMs - receivedAtMs).coerceIn(0L, MAX_PREDICTION_MS)
        return if (state.durationMs > 0L) predicted.coerceAtMost(state.durationMs) else predicted
    }

    private companion object {
        const val MAX_PREDICTION_MS = 30_000L
    }
}

class RelayLink(
    private val scope: CoroutineScope,
    private val trust: RelayTrustStore,
    private val selfName: () -> String,
    private val platform: RelayPlatform,
    val endpoint: RelayEndpoint,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val _status = MutableStateFlow<RelayLinkStatus>(RelayLinkStatus.Idle)
    private val _remote = MutableStateFlow<RelayRemoteSnapshot?>(null)
    private val pending = ConcurrentHashMap<Long, CompletableDeferred<RelayMessage>>()
    private val requestIds = AtomicLong(1L)
    private val outgoing = Channel<Outgoing>(capacity = 64)
    @Volatile private var channel: RelayChannel? = null
    private var readerJob: Job? = null
    private var writerJob: Job? = null
    private var pingJob: Job? = null

    val status: StateFlow<RelayLinkStatus> = _status.asStateFlow()
    val remote: StateFlow<RelayRemoteSnapshot?> = _remote.asStateFlow()
    val isConnected: Boolean get() = _status.value == RelayLinkStatus.Connected

    suspend fun connect(): RelayLinkStatus = withContext(Dispatchers.IO) {
        close(RelayLinkStatus.Idle)
        _status.value = RelayLinkStatus.Connecting
        val socket = Socket()
        val opened = try {
            socket.connect(InetSocketAddress(endpoint.host, endpoint.port), CONNECT_TIMEOUT_MS)
            RelayChannel(socket)
        } catch (error: CancellationException) {
            runCatching { socket.close() }
            throw error
        } catch (_: Exception) {
            runCatching { socket.close() }
            return@withContext lost(RelayLinkFailure.Unreachable)
        }
        channel = opened
        val outcome = try {
            runInterruptible { handshake(opened) }
        } catch (error: CancellationException) {
            opened.close()
            throw error
        } catch (_: RelayIdentityMismatchException) {
            RelayLinkFailure.IdentityChanged
        } catch (_: RelayProtocolException) {
            RelayLinkFailure.Protocol
        } catch (_: GeneralSecurityException) {
            RelayLinkFailure.Protocol
        } catch (_: IOException) {
            RelayLinkFailure.Unreachable
        }
        if (outcome != null) {
            opened.close()
            channel = null
            return@withContext lost(outcome)
        }
        opened.openSession()
        writerJob = scope.launch(Dispatchers.IO) {
            for (item in outgoing) {
                val delivered = sendQuietly(opened, item.message)
                item.sent?.complete(delivered)
                if (!delivered) break
            }
        }
        _status.value = RelayLinkStatus.Connected
        readerJob = scope.launch(Dispatchers.IO) { readLoop(opened) }
        pingJob = scope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(PING_INTERVAL_MS)
                outgoing.trySend(Outgoing(RelayMessage.Ping))
            }
        }
        RelayLinkStatus.Connected
    }

    fun send(command: RelayCommand): Boolean {
        if (!isConnected) return false
        return outgoing.trySend(Outgoing(RelayMessage.Command(command))).isSuccess
    }

    suspend fun deliver(command: RelayCommand): Boolean {
        if (!isConnected) return false
        val sent = CompletableDeferred<Boolean>()
        if (!outgoing.trySend(Outgoing(RelayMessage.Command(command), sent)).isSuccess) return false
        return withTimeoutOrNull(DEFAULT_TIMEOUT_MS) { sent.await() } ?: false
    }

    suspend fun library(query: String, offset: Int, limit: Int): RelayLibraryPage? =
        (request(DEFAULT_TIMEOUT_MS) { RelayMessage.LibraryRequest(it, query, offset, limit) } as? RelayMessage.LibraryResponse)?.page

    suspend fun artwork(trackId: String): ByteArray? =
        (request(DEFAULT_TIMEOUT_MS) { RelayMessage.ArtworkRequest(it, trackId) } as? RelayMessage.ArtworkResponse)?.data

    suspend fun adopt(session: RelaySession): RelayAdoptResult? =
        (request(TRANSFER_TIMEOUT_MS) { RelayMessage.Adopt(it, session) } as? RelayMessage.AdoptResponse)?.result

    suspend fun release(): RelayRequestResult<RelaySession?> {
        val response = request(TRANSFER_TIMEOUT_MS) { RelayMessage.Release(it) } as? RelayMessage.ReleaseResponse
            ?: return RelayRequestResult.Failed
        return RelayRequestResult.Done(response.session)
    }

    fun close() = close(RelayLinkStatus.Idle)

    private fun close(status: RelayLinkStatus) {
        readerJob?.cancel()
        readerJob = null
        writerJob?.cancel()
        writerJob = null
        pingJob?.cancel()
        pingJob = null
        channel?.close()
        channel = null
        failPending()
        _status.value = status
    }

    private fun handshake(active: RelayChannel): RelayLinkFailure? {
        active.connectAsClient(trust.identity(), selfName(), platform, endpoint.deviceId)
        val trusted = trust.isTrusted(active.peer)
        active.send(RelayMessage.Welcome(trusted))
        when (val welcome = active.receive()) {
            is RelayMessage.Welcome -> if (welcome.trusted) {
                if (!trusted) return RelayLinkFailure.Protocol
                trust.rename(active.peer)
                return null
            }
            is RelayMessage.Bye -> return if (welcome.reason == "busy") RelayLinkFailure.Busy else RelayLinkFailure.Closed
            else -> return RelayLinkFailure.Protocol
        }
        _status.value = RelayLinkStatus.Pairing(active.pairingCode)
        active.openSession(PAIRING_WAIT_MS)
        val paired = active.receive() as? RelayMessage.Paired ?: return RelayLinkFailure.Protocol
        if (!paired.approved) return RelayLinkFailure.Denied
        trust.trust(active.peer)
        return null
    }

    private suspend fun request(timeoutMs: Long, build: (Long) -> RelayMessage): RelayMessage? {
        if (!isConnected) return null
        val id = requestIds.getAndIncrement()
        val response = CompletableDeferred<RelayMessage>()
        pending[id] = response
        return try {
            if (!outgoing.trySend(Outgoing(build(id))).isSuccess) return null
            withTimeoutOrNull(timeoutMs) { response.await() }
        } catch (_: IOException) {
            null
        } finally {
            pending.remove(id)
        }
    }

    private suspend fun readLoop(active: RelayChannel) {
        var failure = RelayLinkFailure.Closed
        try {
            while (true) {
                when (val message = runInterruptible { active.receive() }) {
                    is RelayMessage.State -> {
                        val merged = if (message.includesQueue) {
                            message.state
                        } else {
                            message.state.copy(queue = _remote.value?.state?.queue.orEmpty())
                        }
                        _remote.value = RelayRemoteSnapshot(merged, clock())
                    }
                    is RelayMessage.LibraryResponse -> pending[message.requestId]?.complete(message)
                    is RelayMessage.ArtworkResponse -> pending[message.requestId]?.complete(message)
                    is RelayMessage.AdoptResponse -> pending[message.requestId]?.complete(message)
                    is RelayMessage.ReleaseResponse -> pending[message.requestId]?.complete(message)
                    is RelayMessage.Bye -> {
                        failure = if (message.reason == "revoked") RelayLinkFailure.Revoked else RelayLinkFailure.Closed
                        break
                    }
                    else -> Unit
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: RelayProtocolException) {
            failure = RelayLinkFailure.Protocol
        } catch (_: IOException) {
            failure = RelayLinkFailure.Unreachable
        }
        if (channel === active) {
            active.close()
            channel = null
            writerJob?.cancel()
            pingJob?.cancel()
            failPending()
            _status.value = RelayLinkStatus.Lost(failure)
        }
    }

    private fun sendQuietly(active: RelayChannel, message: RelayMessage): Boolean = try {
        active.send(message)
        true
    } catch (_: IOException) {
        active.close()
        false
    }

    private fun failPending() {
        pending.values.forEach { it.completeExceptionally(IOException("Relay link closed")) }
        pending.clear()
    }

    private fun lost(failure: RelayLinkFailure): RelayLinkStatus =
        RelayLinkStatus.Lost(failure).also { _status.value = it }

    companion object {
        const val CONNECT_TIMEOUT_MS = 5_000
        const val PING_INTERVAL_MS = 15_000L
        const val DEFAULT_TIMEOUT_MS = 10_000L
        const val TRANSFER_TIMEOUT_MS = 15_000L
        private const val PAIRING_WAIT_MS = 75_000
    }
}

private class Outgoing(val message: RelayMessage, val sent: CompletableDeferred<Boolean>? = null)

sealed interface RelayRequestResult<out T> {
    data class Done<T>(val value: T) : RelayRequestResult<T>
    data object Failed : RelayRequestResult<Nothing>
}

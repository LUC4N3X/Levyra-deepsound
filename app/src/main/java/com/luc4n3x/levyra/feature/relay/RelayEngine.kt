package com.luc4n3x.levyra.feature.relay

import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

interface RelayDiscovery {
    fun advertise(advert: RelayAdvert)

    fun stopAdvertising()

    fun browse(): Flow<List<RelayEndpoint>>
}

data class RelayDevice(
    val id: String,
    val name: String,
    val platform: RelayPlatform,
    val online: Boolean,
    val paired: Boolean
)

enum class RelayNoticeKind {
    TransferFailed,
    TracksSkipped,
    NothingToTransfer,
    PairingDenied,
    Busy,
    IdentityChanged,
    Revoked,
    ConnectionLost
}

data class RelayNotice(val id: Long, val kind: RelayNoticeKind, val deviceName: String, val count: Int = 0)

data class RelayState(
    val selfId: String = "",
    val selfName: String = "",
    val visible: Boolean = true,
    val hosting: Boolean = false,
    val devices: List<RelayDevice> = emptyList(),
    val activeDeviceId: String? = null,
    val link: RelayLinkStatus = RelayLinkStatus.Idle,
    val remote: RelayRemoteSnapshot? = null,
    val incomingPairing: RelayPairingRequest? = null,
    val controllers: List<RelayPeer> = emptyList(),
    val trusted: List<RelayTrustedDevice> = emptyList(),
    val transferring: Boolean = false,
    val notice: RelayNotice? = null
) {
    val activeDevice: RelayDevice? get() = activeDeviceId?.let { id -> devices.firstOrNull { it.id == id } }
    val controllingRemote: Boolean get() = activeDeviceId != null && link == RelayLinkStatus.Connected
}

class RelayEngine(
    private val scope: CoroutineScope,
    private val trust: RelayTrustStore,
    private val discovery: RelayDiscovery,
    private val port: RelayPlaybackPort,
    private val portContext: CoroutineContext,
    private val platform: RelayPlatform,
    initialName: String,
    initialVisible: Boolean,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val _state = MutableStateFlow(RelayState(selfName = initialName, visible = initialVisible))
    private val endpoints = MutableStateFlow<Map<String, RelayEndpoint>>(emptyMap())
    private val knownEndpoints = object : LinkedHashMap<String, RelayEndpoint>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, RelayEndpoint>?): Boolean =
            size > MAX_KNOWN_ENDPOINTS
    }
    private val host = RelayHost(
        scope,
        trust,
        port,
        portContext,
        { _state.value.selfName },
        platform,
        canAdopt = { !_state.value.controllingRemote },
        clock = clock
    )
    private val transferMutex = Mutex()
    private val hostingMutex = Mutex()
    private var browsingRequested = false
    private var browseJob: Job? = null
    private var linkJob: Job? = null
    private var linkStateJob: Job? = null
    @Volatile private var link: RelayLink? = null
    @Volatile var connection = 0L
        private set
    private var noticeIds = 0L
    @Volatile private var started = false

    val state: StateFlow<RelayState> = _state.asStateFlow()

    fun start() {
        if (started) return
        started = true
        scope.launch(Dispatchers.IO) {
            val identity = trust.identity()
            _state.update { it.copy(selfId = identity.deviceId, trusted = trust.trusted()) }
            refreshDevices()
            reconcileHosting(restart = false)
        }
        scope.launch {
            combine(host.pairingRequest, host.controllers) { request, controllers -> request to controllers }
                .collect { (request, controllers) ->
                    _state.update { it.copy(incomingPairing = request, controllers = controllers, trusted = trust.trusted()) }
                    refreshDevices()
                }
        }
        scope.launch { endpoints.collect { refreshDevices() } }
    }

    fun shutdown() {
        started = false
        disconnect()
        browseJob?.cancel()
        browseJob = null
        stopHosting()
        synchronized(knownEndpoints) { knownEndpoints.clear() }
    }

    fun setVisible(visible: Boolean) {
        if (_state.value.visible == visible) return
        _state.update { it.copy(visible = visible) }
        if (!started) return
        scope.launch(Dispatchers.IO) { reconcileHosting(restart = false) }
    }

    fun setName(name: String) {
        val clean = RelayProtocol.sanitizeName(name)
        if (clean.isBlank() || clean == _state.value.selfName) return
        _state.update { it.copy(selfName = clean) }
        if (_state.value.hosting) scope.launch(Dispatchers.IO) { reconcileHosting(restart = true) }
    }

    fun setBrowsing(browsing: Boolean) {
        browsingRequested = browsing
        updateBrowsing()
    }

    fun connect(deviceId: String) {
        if (_state.value.activeDeviceId == deviceId && linkJob?.isActive == true) return
        disconnect()
        val endpoint = endpointFor(deviceId) ?: return
        _state.update { it.copy(activeDeviceId = deviceId, link = RelayLinkStatus.Connecting, remote = null) }
        updateBrowsing()
        connection++
        linkJob = scope.launch { maintainLink(endpoint) }
    }

    fun disconnect() {
        linkJob?.cancel()
        linkJob = null
        linkStateJob?.cancel()
        linkStateJob = null
        link?.close()
        link = null
        _state.update { it.copy(activeDeviceId = null, link = RelayLinkStatus.Idle, remote = null) }
        updateBrowsing()
    }

    fun command(command: RelayCommand): Boolean {
        if (!_state.value.controllingRemote) return false
        return link?.send(command) == true
    }

    suspend fun pauseRemoteAndDisconnect(expected: Long): Boolean {
        if (connection != expected) return false
        if (_state.value.controllingRemote) link?.deliver(RelayCommand.Pause)
        if (connection != expected) return false
        disconnect()
        return true
    }

    suspend fun awaitRemote(ready: (RelayPlayerState) -> Boolean): Boolean {
        val device = _state.value.activeDeviceId ?: return false
        return _state.first { state ->
            state.activeDeviceId != device || state.controllingRemote && link?.remote?.value?.state?.let(ready) == true
        }.activeDeviceId == device
    }

    suspend fun library(query: String, offset: Int, limit: Int): RelayLibraryPage? = link?.library(query, offset, limit)

    suspend fun artwork(trackId: String): ByteArray? = link?.artwork(trackId)

    fun transferTo(deviceId: String) {
        scope.launch {
            transferMutex.withLock {
                _state.update { it.copy(transferring = true) }
                try {
                    transferToLocked(deviceId)
                } finally {
                    _state.update { it.copy(transferring = false) }
                }
            }
        }
    }

    fun takeHere() {
        scope.launch {
            transferMutex.withLock {
                _state.update { it.copy(transferring = true) }
                try {
                    takeHereLocked()
                } finally {
                    _state.update { it.copy(transferring = false) }
                }
            }
        }
    }

    fun decidePairing(requestId: Long, approved: Boolean) {
        host.decide(requestId, approved)
    }

    fun revoke(deviceId: String) {
        if (_state.value.activeDeviceId == deviceId) disconnect()
        scope.launch(Dispatchers.IO) {
            trust.revoke(deviceId)
            host.disconnect(deviceId)
            _state.update { it.copy(trusted = trust.trusted()) }
            refreshDevices()
        }
    }

    fun dismissNotice(id: Long) {
        _state.update { current -> current.copy(notice = current.notice?.takeIf { it.id != id }) }
    }

    private suspend fun transferToLocked(deviceId: String) {
        val active = awaitConnected(deviceId) ?: return
        val remote = withTimeoutOrNull(RelayLink.DEFAULT_TIMEOUT_MS) {
            _state.first { it.activeDeviceId != deviceId || it.remote != null }.takeIf { it.activeDeviceId == deviceId }?.remote
        }
        if (remote == null || link !== active || !active.isConnected) {
            notice(RelayNoticeKind.ConnectionLost, deviceName(deviceId))
            return
        }
        val session = withContext(portContext) { port.release(remote.state.maxQueue) }
        if (session == null || session.isEmpty) {
            notice(RelayNoticeKind.NothingToTransfer, deviceName(deviceId))
            return
        }
        val result = active.adopt(session)
        if (result == null) {
            notice(RelayNoticeKind.ConnectionLost, deviceName(deviceId))
            return
        }
        if (!result.accepted) {
            if (link === active) disconnect()
            if (session.playing) withContext(portContext) { port.resume() }
            notice(
                if (result.skipped > 0 && result.skipped >= session.tracks.size) RelayNoticeKind.TracksSkipped else RelayNoticeKind.TransferFailed,
                deviceName(deviceId),
                result.skipped
            )
            return
        }
        if (result.skipped > 0) notice(RelayNoticeKind.TracksSkipped, deviceName(deviceId), result.skipped)
    }

    private suspend fun takeHereLocked() {
        val active = link?.takeIf { it.isConnected } ?: return
        val deviceName = deviceName(active.endpoint.deviceId)
        when (val released = active.release()) {
            RelayRequestResult.Failed -> notice(RelayNoticeKind.TransferFailed, deviceName)
            is RelayRequestResult.Done -> {
                val session = released.value
                if (session == null || session.isEmpty) {
                    notice(RelayNoticeKind.NothingToTransfer, deviceName)
                    return
                }
                val result = withContext(portContext) { port.adopt(session) }
                if (!result.accepted) {
                    if (session.playing) active.send(RelayCommand.Play)
                    notice(RelayNoticeKind.TransferFailed, deviceName, result.skipped)
                    return
                }
                if (result.skipped > 0) notice(RelayNoticeKind.TracksSkipped, deviceName, result.skipped)
                disconnect()
            }
        }
    }

    private suspend fun awaitConnected(deviceId: String): RelayLink? {
        if (_state.value.activeDeviceId != deviceId || link?.isConnected != true) connect(deviceId)
        if (_state.value.activeDeviceId != deviceId) return null
        val status = withTimeoutOrNull(CONNECT_WAIT_MS) {
            _state.first { it.activeDeviceId != deviceId || it.link == RelayLinkStatus.Connected || it.link is RelayLinkStatus.Lost }
        }
        val current = link
        return if (status?.link == RelayLinkStatus.Connected && current?.isConnected == true) current else null
    }

    private suspend fun maintainLink(initial: RelayEndpoint) {
        var attempt = 0
        var endpoint = initial
        while (scope.isActive && _state.value.activeDeviceId == initial.deviceId) {
            val current = RelayLink(scope, trust, { _state.value.selfName }, platform, endpoint, clock)
            link = current
            linkStateJob?.cancel()
            linkStateJob = scope.launch {
                combine(current.status, current.remote) { status, remote -> status to remote }.collect { (status, remote) ->
                    if (link === current) _state.update { it.copy(link = status, remote = remote ?: it.remote) }
                }
            }
            val status = try {
                current.connect()
            } catch (error: CancellationException) {
                current.close()
                throw error
            }
            if (status == RelayLinkStatus.Connected) {
                attempt = 0
                _state.update { it.copy(trusted = trust.trusted()) }
                refreshDevices()
                val lost = current.status.first { it is RelayLinkStatus.Lost } as RelayLinkStatus.Lost
                if (isFinal(lost.reason)) return endLink(lost.reason)
            } else if (status is RelayLinkStatus.Lost && isFinal(status.reason)) {
                return endLink(status.reason)
            }
            attempt++
            if (attempt > MAX_RECONNECT_ATTEMPTS) return endLink(RelayLinkFailure.Unreachable)
            delay(backoffMs(attempt))
            endpoint = endpointFor(initial.deviceId) ?: endpoint
        }
    }

    private fun endLink(reason: RelayLinkFailure) {
        val deviceId = _state.value.activeDeviceId ?: return
        val kind = when (reason) {
            RelayLinkFailure.Denied -> RelayNoticeKind.PairingDenied
            RelayLinkFailure.Busy -> RelayNoticeKind.Busy
            RelayLinkFailure.IdentityChanged -> RelayNoticeKind.IdentityChanged
            RelayLinkFailure.Revoked -> RelayNoticeKind.Revoked
            else -> RelayNoticeKind.ConnectionLost
        }
        val name = deviceName(deviceId)
        linkStateJob?.cancel()
        linkStateJob = null
        link?.close()
        link = null
        linkJob = null
        _state.update {
            it.copy(
                activeDeviceId = null,
                link = RelayLinkStatus.Idle,
                remote = null,
                notice = RelayNotice(++noticeIds, kind, name)
            )
        }
        updateBrowsing()
    }

    private fun isFinal(reason: RelayLinkFailure): Boolean = when (reason) {
        RelayLinkFailure.Denied,
        RelayLinkFailure.Busy,
        RelayLinkFailure.IdentityChanged,
        RelayLinkFailure.Revoked -> true
        RelayLinkFailure.Unreachable,
        RelayLinkFailure.Closed,
        RelayLinkFailure.Protocol -> false
    }

    private suspend fun reconcileHosting(restart: Boolean) = hostingMutex.withLock {
        if (restart) stopHosting()
        if (started && _state.value.visible) startHosting() else stopHosting()
    }

    private suspend fun startHosting() {
        val boundPort = host.start() ?: return
        if (!started || !_state.value.visible) return stopHosting()
        val self = _state.value
        discovery.advertise(RelayAdvert(trust.identity().deviceId, self.selfName, platform, boundPort))
        _state.update { it.copy(hosting = true) }
    }

    private fun stopHosting() {
        discovery.stopAdvertising()
        host.stop()
        _state.update { it.copy(hosting = false) }
    }

    private fun updateBrowsing() {
        val wanted = browsingRequested || _state.value.activeDeviceId != null
        if (wanted && browseJob?.isActive != true) {
            browseJob = scope.launch {
                discovery.browse().collect { found ->
                    val selfId = _state.value.selfId
                    val filtered = found.filter { it.deviceId != selfId && it.deviceId.isNotBlank() }
                    synchronized(knownEndpoints) { filtered.forEach { knownEndpoints[it.deviceId] = it } }
                    endpoints.value = filtered.associateBy(RelayEndpoint::deviceId)
                }
            }
        } else if (!wanted) {
            browseJob?.cancel()
            browseJob = null
            endpoints.value = emptyMap()
        }
    }

    private fun endpointFor(deviceId: String): RelayEndpoint? =
        endpoints.value[deviceId] ?: synchronized(knownEndpoints) { knownEndpoints[deviceId] }

    private fun refreshDevices() {
        val online = endpoints.value
        val trusted = _state.value.trusted
        val trustedIds = trusted.map { it.deviceId }.toSet()
        val devices = online.values.map { endpoint ->
            RelayDevice(endpoint.deviceId, endpoint.name, endpoint.platform, online = true, paired = endpoint.deviceId in trustedIds)
        } + trusted.filter { it.deviceId !in online }.map { device ->
            RelayDevice(device.deviceId, device.name, device.platform, online = false, paired = true)
        }
        _state.update { it.copy(devices = devices.sortedWith(compareByDescending<RelayDevice> { it.online }.thenBy { it.name.lowercase() })) }
    }

    private fun deviceName(deviceId: String): String =
        _state.value.devices.firstOrNull { it.id == deviceId }?.name
            ?: endpointFor(deviceId)?.name
            ?: trust.trusted().firstOrNull { it.deviceId == deviceId }?.name
            ?: ""

    private fun notice(kind: RelayNoticeKind, deviceName: String, count: Int = 0) {
        _state.update { it.copy(notice = RelayNotice(++noticeIds, kind, deviceName, count)) }
    }

    companion object {
        const val CONNECT_WAIT_MS = 90_000L
        const val MAX_RECONNECT_ATTEMPTS = 8
        private const val MAX_BACKOFF_MS = 30_000L
        private const val MAX_KNOWN_ENDPOINTS = 32

        fun backoffMs(attempt: Int): Long = (1_000L shl (attempt - 1).coerceIn(0, 5)).coerceAtMost(MAX_BACKOFF_MS)
    }
}

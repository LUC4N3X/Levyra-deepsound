package com.luc4n3x.levyra.feature.relay

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

class AndroidRelayDiscovery(context: Context) : RelayDiscovery {
    private val nsd: NsdManager? = context.applicationContext.getSystemService(NsdManager::class.java)
    private val lock = Any()
    private var registration: NsdManager.RegistrationListener? = null

    override fun advertise(advert: RelayAdvert) {
        val manager = nsd ?: return
        synchronized(lock) {
            unregisterLocked(manager)
            val info = NsdServiceInfo().apply {
                serviceName = RelayServiceInfo.instanceName(advert)
                serviceType = RelayServiceInfo.SERVICE_TYPE
                port = advert.port
                RelayServiceInfo.txt(advert).forEach { (key, value) -> setAttribute(key, value) }
            }
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(serviceInfo: NsdServiceInfo) = Unit

                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    synchronized(lock) { if (registration === this) registration = null }
                }

                override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit

                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            }
            registration = listener
            runCatching { manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }
                .onFailure { registration = null }
        }
    }

    override fun stopAdvertising() {
        val manager = nsd ?: return
        synchronized(lock) { unregisterLocked(manager) }
    }

    private fun unregisterLocked(manager: NsdManager) {
        val current = registration ?: return
        registration = null
        runCatching { manager.unregisterService(current) }
    }

    override fun browse(): Flow<List<RelayEndpoint>> = callbackFlow {
        val manager = nsd
        if (manager == null) {
            trySend(emptyList())
            awaitClose()
            return@callbackFlow
        }
        val state = Any()
        val endpoints = LinkedHashMap<String, RelayEndpoint>()
        val pending = ArrayDeque<NsdServiceInfo>()
        var resolving = false
        var closed = false

        fun publish() {
            trySend(endpoints.values.toList())
        }

        lateinit var resolveNext: () -> Unit

        val resolveListener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                synchronized(state) { resolving = false }
                resolveNext()
            }

            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                synchronized(state) {
                    resolving = false
                    val endpoint = serviceInfo.toEndpoint()
                    if (endpoint != null && !closed) {
                        endpoints[serviceInfo.serviceName] = endpoint
                        publish()
                    }
                }
                resolveNext()
            }
        }

        resolveNext = {
            val next = synchronized(state) {
                if (resolving || closed) null else pending.removeFirstOrNull()?.also { resolving = true }
            }
            if (next != null) {
                @Suppress("DEPRECATION")
                val started = runCatching { manager.resolveService(next, resolveListener) }.isSuccess
                if (!started) {
                    synchronized(state) { resolving = false }
                }
            }
        }

        val discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit

            override fun onDiscoveryStopped(serviceType: String) = Unit

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                synchronized(state) { publish() }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                synchronized(state) {
                    if (closed || pending.any { it.serviceName == serviceInfo.serviceName }) return
                    if (pending.size >= MAX_PENDING) return
                    pending.addLast(serviceInfo)
                }
                resolveNext()
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                synchronized(state) {
                    pending.removeAll { it.serviceName == serviceInfo.serviceName }
                    if (endpoints.remove(serviceInfo.serviceName) != null) publish()
                }
            }
        }

        trySend(emptyList())
        val started = runCatching {
            manager.discoverServices(RelayServiceInfo.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
        }.isSuccess
        awaitClose {
            synchronized(state) {
                closed = true
                pending.clear()
            }
            if (started) runCatching { manager.stopServiceDiscovery(discoveryListener) }
        }
    }.conflate()

    private fun NsdServiceInfo.toEndpoint(): RelayEndpoint? {
        @Suppress("DEPRECATION")
        val address = host ?: return null
        return RelayServiceInfo.endpoint(textAttributes(), address.hostAddress.orEmpty(), port, serviceName)
    }

    private fun NsdServiceInfo.textAttributes(): Map<String, String> =
        RelayServiceInfo.TXT_KEYS.mapNotNull { key ->
            attributes[key]?.let { value -> key to value.toString(Charsets.UTF_8) }
        }.toMap()

    private companion object {
        const val MAX_PENDING = 32
    }
}

package com.luc4n3x.levyra.desktop.core.relay

import com.luc4n3x.levyra.feature.relay.RelayAdvert
import com.luc4n3x.levyra.feature.relay.RelayDiscovery
import com.luc4n3x.levyra.feature.relay.RelayEndpoint
import com.luc4n3x.levyra.feature.relay.RelayPlatform
import com.luc4n3x.levyra.feature.relay.RelayServiceInfo
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import javax.jmdns.JmDNS
import javax.jmdns.ServiceEvent
import javax.jmdns.ServiceInfo
import javax.jmdns.ServiceListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class JmdnsRelayDiscovery : RelayDiscovery {
    private val worker = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "relay-mdns").apply { isDaemon = true }
    }
    private val lock = Any()
    private var instances: List<JmDNS> = emptyList()
    private var users = 0
    private var advertised: RelayAdvert? = null

    override fun advertise(advert: RelayAdvert) {
        worker.execute {
            synchronized(lock) {
                if (advertised == null) acquireLocked()
                advertised = advert
                instances.forEach { instance ->
                    runCatching {
                        instance.unregisterAllServices()
                        instance.registerService(serviceInfo(advert))
                    }
                }
            }
        }
    }

    override fun stopAdvertising() {
        worker.execute {
            synchronized(lock) {
                if (advertised == null) return@synchronized
                advertised = null
                instances.forEach { runCatching { it.unregisterAllServices() } }
                releaseLocked()
            }
        }
    }

    override fun browse(): Flow<List<RelayEndpoint>> = callbackFlow {
        val found = ConcurrentHashMap<String, RelayEndpoint>()
        val listener = object : ServiceListener {
            override fun serviceAdded(event: ServiceEvent) {
                event.dns.requestServiceInfo(event.type, event.name, RESOLVE_TIMEOUT_MS)
            }

            override fun serviceRemoved(event: ServiceEvent) {
                if (found.remove(event.name) != null) trySend(found.values.toList())
            }

            override fun serviceResolved(event: ServiceEvent) {
                val endpoint = endpointOf(event.info) ?: return
                found[event.name] = endpoint
                trySend(found.values.toList())
            }
        }
        trySend(emptyList())
        worker.execute {
            synchronized(lock) {
                acquireLocked()
                instances.forEach { runCatching { it.addServiceListener(RelayServiceInfo.SERVICE_TYPE_FQDN, listener) } }
            }
        }
        awaitClose {
            worker.execute {
                synchronized(lock) {
                    instances.forEach { runCatching { it.removeServiceListener(RelayServiceInfo.SERVICE_TYPE_FQDN, listener) } }
                    releaseLocked()
                }
            }
        }
    }

    private fun acquireLocked() {
        if (users++ > 0 && instances.isNotEmpty()) return
        instances = localAddresses().mapNotNull { address ->
            try {
                JmDNS.create(address, address.hostAddress)
            } catch (_: IOException) {
                null
            }
        }
        advertised?.let { advert ->
            instances.forEach { instance -> runCatching { instance.registerService(serviceInfo(advert)) } }
        }
    }

    private fun releaseLocked() {
        users = (users - 1).coerceAtLeast(0)
        if (users > 0) return
        val closing = instances
        instances = emptyList()
        closing.forEach { runCatching { it.close() } }
    }

    private fun serviceInfo(advert: RelayAdvert): ServiceInfo = ServiceInfo.create(
        RelayServiceInfo.SERVICE_TYPE_FQDN,
        RelayServiceInfo.instanceName(advert),
        advert.port,
        0,
        0,
        RelayServiceInfo.txt(advert)
    )

    private fun endpointOf(info: ServiceInfo?): RelayEndpoint? {
        info ?: return null
        val attributes = RelayServiceInfo.TXT_KEYS.associateWith { key -> info.getPropertyString(key).orEmpty() }
        val host = info.inet4Addresses.firstOrNull()?.hostAddress
            ?: info.inetAddresses.firstOrNull()?.hostAddress
            ?: return null
        return RelayServiceInfo.endpoint(attributes, host, info.port, info.name)
    }

    private fun localAddresses(): List<InetAddress> = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual && it.supportsMulticast() }
            .flatMap { it.inetAddresses.toList() }
            .filter { it is Inet4Address && it.isSiteLocalAddress }
            .distinctBy { it.hostAddress }
            .take(MAX_INTERFACES)
    }.getOrDefault(emptyList())

    private companion object {
        const val RESOLVE_TIMEOUT_MS = 3_000L
        const val MAX_INTERFACES = 4
    }
}

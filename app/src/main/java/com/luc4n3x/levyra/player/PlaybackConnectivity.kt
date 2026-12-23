package com.luc4n3x.levyra.player

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

internal const val LIVE_RADIO_NETWORK_POLL_MS = 3_000L

internal fun hasUsableInternet(capabilities: NetworkCapabilities?): Boolean =
    capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

internal fun ConnectivityManager.hasInternetBeyondVpn(): Boolean =
    try {
        @Suppress("DEPRECATION")
        allNetworks.any { network ->
            val capabilities = getNetworkCapabilities(network)
            capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == false &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
    } catch (error: SecurityException) {
        Timber.w(error, "Network state unavailable")
        true
    }

internal suspend fun ConnectivityManager.awaitInternetReconnect(timeoutMs: Long, mutex: Mutex): Boolean? =
    try {
        if (hasUsableInternet(getNetworkCapabilities(activeNetwork))) {
            null
        } else {
            withTimeoutOrNull(timeoutMs) {
                mutex.withLock {
                    hasUsableInternet(getNetworkCapabilities(activeNetwork)) || awaitInternetNetwork(timeoutMs) == true
                }
            } == true
        }
    } catch (error: SecurityException) {
        Timber.w(error, "Network state unavailable")
        null
    }

internal suspend fun ConnectivityManager.awaitInternetNetwork(timeoutMs: Long): Boolean? {
    val available = CompletableDeferred<Unit>()
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            if (hasUsableInternet(networkCapabilities)) available.complete(Unit)
        }
    }
    try {
        registerDefaultNetworkCallback(callback)
    } catch (error: RuntimeException) {
        Timber.w(error, "Playback connectivity callback unavailable")
        return null
    }
    return try {
        withTimeoutOrNull(timeoutMs) { available.await() } != null
    } finally {
        runCatching { unregisterNetworkCallback(callback) }
    }
}

package com.luc4n3x.levyra.feature.relay

import java.util.Base64
import org.json.JSONArray
import org.json.JSONObject

interface RelaySecureStore {
    fun read(name: String): String?

    fun write(name: String, value: String)

    fun clear(name: String)
}

data class RelayTrustedDevice(
    val deviceId: String,
    val name: String,
    val platform: RelayPlatform,
    val identityKey: String,
    val pairedAtMs: Long
)

class RelayTrustStore(
    private val store: RelaySecureStore,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val lock = Any()
    private var identityCache: RelayIdentity? = null
    private var trustedCache: List<RelayTrustedDevice>? = null

    fun identity(): RelayIdentity = synchronized(lock) {
        identityCache ?: loadIdentity().also { identityCache = it }
    }

    fun trusted(): List<RelayTrustedDevice> = synchronized(lock) {
        trustedCache ?: loadTrusted().also { trustedCache = it }
    }

    fun isTrusted(peer: RelayPeer): Boolean {
        val encoded = Base64.getEncoder().encodeToString(peer.identityKey)
        return trusted().any { it.deviceId == peer.deviceId && it.identityKey == encoded }
    }

    fun isKnown(deviceId: String): Boolean = trusted().any { it.deviceId == deviceId }

    fun trust(peer: RelayPeer) = synchronized(lock) {
        val entry = RelayTrustedDevice(
            deviceId = peer.deviceId,
            name = peer.name,
            platform = peer.platform,
            identityKey = Base64.getEncoder().encodeToString(peer.identityKey),
            pairedAtMs = clock()
        )
        val updated = (trusted().filterNot { it.deviceId == peer.deviceId } + entry).takeLast(MAX_TRUSTED)
        persist(updated)
    }

    fun rename(peer: RelayPeer) = synchronized(lock) {
        val current = trusted()
        if (current.none { it.deviceId == peer.deviceId && it.name != peer.name }) return@synchronized
        persist(current.map { if (it.deviceId == peer.deviceId) it.copy(name = peer.name, platform = peer.platform) else it })
    }

    fun revoke(deviceId: String) = synchronized(lock) {
        persist(trusted().filterNot { it.deviceId == deviceId })
    }

    private fun persist(devices: List<RelayTrustedDevice>) {
        trustedCache = devices
        val array = JSONArray()
        devices.forEach { device ->
            array.put(
                JSONObject()
                    .put("id", device.deviceId)
                    .put("name", device.name)
                    .put("platform", device.platform.id)
                    .put("key", device.identityKey)
                    .put("at", device.pairedAtMs)
            )
        }
        if (devices.isEmpty()) store.clear(TRUSTED_KEY) else store.write(TRUSTED_KEY, array.toString())
    }

    private fun loadTrusted(): List<RelayTrustedDevice> {
        val raw = store.read(TRUSTED_KEY) ?: return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until minOf(array.length(), MAX_TRUSTED)).mapNotNull { index ->
            val json = array.optJSONObject(index) ?: return@mapNotNull null
            val key = json.optString("key")
            val keyBytes = runCatching { Base64.getDecoder().decode(key) }.getOrNull() ?: return@mapNotNull null
            val id = json.optString("id")
            if (id != RelayCrypto.fingerprint(keyBytes)) return@mapNotNull null
            RelayTrustedDevice(
                deviceId = id,
                name = RelayProtocol.sanitizeName(json.optString("name")),
                platform = RelayPlatform.fromId(json.optString("platform")),
                identityKey = key,
                pairedAtMs = json.optLong("at")
            )
        }
    }

    private fun loadIdentity(): RelayIdentity {
        val public = store.read(IDENTITY_PUBLIC_KEY)
        val private = store.read(IDENTITY_PRIVATE_KEY)
        if (public != null && private != null) {
            RelayIdentity.decode(public, private)?.let { return it }
        }
        val fresh = RelayIdentity.generate()
        store.write(IDENTITY_PUBLIC_KEY, Base64.getEncoder().encodeToString(fresh.publicKey))
        store.write(IDENTITY_PRIVATE_KEY, fresh.encodePrivate())
        return fresh
    }

    companion object {
        const val MAX_TRUSTED = 32
        private const val IDENTITY_PUBLIC_KEY = "relay.identity.public"
        private const val IDENTITY_PRIVATE_KEY = "relay.identity.private"
        private const val TRUSTED_KEY = "relay.trusted"
    }
}

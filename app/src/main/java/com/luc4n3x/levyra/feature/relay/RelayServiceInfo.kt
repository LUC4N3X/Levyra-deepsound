package com.luc4n3x.levyra.feature.relay

object RelayServiceInfo {
    const val SERVICE_TYPE = "_relaymusic._tcp"
    const val SERVICE_TYPE_FQDN = "$SERVICE_TYPE.local."
    const val KEY_ID = "id"
    const val KEY_NAME = "name"
    const val KEY_PLATFORM = "platform"
    const val KEY_VERSION = "v"
    val TXT_KEYS = listOf(KEY_ID, KEY_NAME, KEY_PLATFORM, KEY_VERSION)
    private const val MAX_INSTANCE_BYTES = 63
    private val deviceIdPattern = Regex("[0-9a-f]{32}")

    fun instanceName(advert: RelayAdvert): String {
        val base = RelayProtocol.sanitizeName(advert.name).ifBlank { advert.platform.id }
        var name = base
        while (name.toByteArray(Charsets.UTF_8).size > MAX_INSTANCE_BYTES) name = name.dropLast(1)
        return name
    }

    fun txt(advert: RelayAdvert): Map<String, String> = mapOf(
        KEY_ID to advert.deviceId,
        KEY_NAME to RelayProtocol.sanitizeName(advert.name),
        KEY_PLATFORM to advert.platform.id,
        KEY_VERSION to RelayProtocol.VERSION.toString()
    )

    fun endpoint(attributes: Map<String, String>, host: String, port: Int, serviceName: String): RelayEndpoint? {
        val id = attributes[KEY_ID].orEmpty().trim().lowercase()
        if (!deviceIdPattern.matches(id)) return null
        if (attributes[KEY_VERSION]?.trim()?.toIntOrNull() != RelayProtocol.VERSION) return null
        if (port !in 1..65_535 || host.isBlank()) return null
        val name = RelayProtocol.sanitizeName(attributes[KEY_NAME].orEmpty()).ifBlank { RelayProtocol.sanitizeName(serviceName) }
        return RelayEndpoint(
            deviceId = id,
            name = name,
            platform = RelayPlatform.fromId(attributes[KEY_PLATFORM]),
            host = host,
            port = port
        )
    }
}

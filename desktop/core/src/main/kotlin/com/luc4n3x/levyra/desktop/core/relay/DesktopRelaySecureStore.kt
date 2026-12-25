package com.luc4n3x.levyra.desktop.core.relay

import com.luc4n3x.levyra.desktop.core.account.SecretBox
import com.luc4n3x.levyra.desktop.core.account.SecretKeyUnavailable
import com.luc4n3x.levyra.desktop.core.account.moveAtomically
import com.luc4n3x.levyra.desktop.core.account.platformSecretBox
import com.luc4n3x.levyra.feature.relay.RelaySecureStore
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import org.json.JSONObject

class DesktopRelaySecureStore internal constructor(
    private val file: Path,
    private val box: SecretBox
) : RelaySecureStore {
    constructor(root: Path) : this(root.resolve(FILE_NAME), platformSecretBox(root))

    private val lock = Any()
    private var cache: MutableMap<String, String>? = null
    private var savedValuesLocked = false

    override fun read(name: String): String? = synchronized(lock) { values()[name] }

    override fun write(name: String, value: String) = synchronized(lock) {
        val values = values()
        if (values[name] == value) return@synchronized
        values[name] = value
        persist(values)
    }

    override fun clear(name: String) = synchronized(lock) {
        val values = values()
        if (values.remove(name) != null) persist(values)
    }

    private fun values(): MutableMap<String, String> = cache ?: load().also { cache = it }

    private fun load(): MutableMap<String, String> {
        if (!Files.isRegularFile(file)) return LinkedHashMap()
        return try {
            val json = JSONObject(String(box.open(Files.readAllBytes(file)), Charsets.UTF_8))
            json.keySet().associateWithTo(LinkedHashMap()) { json.optString(it) }
        } catch (_: SecretKeyUnavailable) {
            savedValuesLocked = true
            LinkedHashMap()
        } catch (_: Exception) {
            LinkedHashMap()
        }
    }

    private fun persist(values: Map<String, String>) {
        if (savedValuesLocked) return
        try {
            Files.createDirectories(file.parent)
            val sealed = box.seal(JSONObject(values).toString().toByteArray(Charsets.UTF_8))
            val temp = Files.createTempFile(file.parent, "relay", ".tmp")
            try {
                runCatching { Files.setPosixFilePermissions(temp, PosixFilePermissions.fromString("rw-------")) }
                Files.write(temp, sealed)
                moveAtomically(temp, file)
            } finally {
                Files.deleteIfExists(temp)
            }
        } catch (_: IOException) {
        }
    }

    private companion object {
        const val FILE_NAME = "relay.bin"
    }
}

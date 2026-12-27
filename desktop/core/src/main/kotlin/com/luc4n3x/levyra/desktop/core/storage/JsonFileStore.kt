package com.luc4n3x.levyra.desktop.core.storage

import java.io.IOException
import java.nio.charset.CharacterCodingException
import java.nio.charset.StandardCharsets
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

class JsonFileStore<T>(
    private val file: Path,
    private val serializer: KSerializer<T>,
    private val defaultValue: () -> T,
    private val json: Json = DEFAULT_JSON
) {

    @Volatile
    private var originalNeedsPreserving = false

    @Volatile
    var loaded = false
        private set

    private val preservedOriginal = file.resolveSibling("${file.fileName}.invalid")

    val hasPreservedOriginal: Boolean get() = !Files.notExists(preservedOriginal)

    fun read(): T {
        loaded = false
        val isFile = try {
            Files.readAttributes(file, BasicFileAttributes::class.java).isRegularFile
        } catch (missing: NoSuchFileException) {
            false
        } catch (error: IOException) {
            originalNeedsPreserving = true
            return defaultValue()
        }
        if (!isFile) return defaultValue()
        val raw = try {
            Files.readString(file, StandardCharsets.UTF_8)
        } catch (error: CharacterCodingException) {
            quarantine()
            return defaultValue()
        } catch (error: IOException) {
            originalNeedsPreserving = true
            return defaultValue()
        }
        originalNeedsPreserving = false
        if (raw.isBlank()) return defaultValue()
        return runCatching { json.decodeFromString(serializer, raw) }
            .onSuccess { loaded = true }
            .getOrElse {
                quarantine()
                defaultValue()
            }
    }

    @Synchronized
    fun write(value: T) {
        if (originalNeedsPreserving) {
            preserveOriginal()
            originalNeedsPreserving = false
        }
        val parent = file.parent
        if (parent != null) {
            Files.createDirectories(parent)
        }
        val payload = json.encodeToString(serializer, value)
        val temporary = file.resolveSibling("${file.fileName}.tmp")
        Files.writeString(temporary, payload, StandardCharsets.UTF_8)
        runCatching {
            Files.move(
                temporary,
                file,
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        }.onFailure {
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun quarantine() {
        if (runCatching { preserveOriginal() }.isFailure) originalNeedsPreserving = true
    }

    private fun preserveOriginal() {
        for (attempt in 0..99) {
            val target = if (attempt == 0) preservedOriginal else file.resolveSibling("${preservedOriginal.fileName}-$attempt")
            try {
                Files.move(file, target)
                return
            } catch (missing: NoSuchFileException) {
                return
            } catch (taken: FileAlreadyExistsException) {
                continue
            }
        }
        throw IOException("No free quarantine name for $file")
    }

    companion object {
        val DEFAULT_JSON: Json = Json {
            prettyPrint = true
            ignoreUnknownKeys = true
            encodeDefaults = true
            explicitNulls = false
        }
    }
}

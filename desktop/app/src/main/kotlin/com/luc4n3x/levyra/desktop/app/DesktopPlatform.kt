package com.luc4n3x.levyra.desktop.app

import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale

internal object DesktopPlatform {
    val isLinux: Boolean = System.getProperty("os.name").orEmpty().startsWith("Linux", true)
    val isWindows: Boolean = System.getProperty("os.name").orEmpty().startsWith("Windows", true)
    val isMac: Boolean = System.getProperty("os.name").orEmpty().startsWith("Mac", true)
    val isFlatpak: Boolean = isLinux && (Files.exists(Path.of("/.flatpak-info")) || !System.getenv("FLATPAK_ID").isNullOrBlank())
    val displayName: String = when {
        isLinux -> "Linux"
        isMac -> "macOS"
        else -> "Windows"
    }

    fun updateTarget(): DesktopUpdateTarget? {
        val os = System.getProperty("os.name").orEmpty()
        val arch = System.getProperty("os.arch").orEmpty()
        val distribution = if (isLinux) runCatching { Files.readString(Path.of("/etc/os-release")) }.getOrDefault("") else ""
        return DesktopUpdateTarget.detect(os, arch, distribution, sandboxed = isFlatpak)
    }
}

internal data class DesktopUpdateTarget(val tagPrefix: String, val platform: String, val extension: String, val arch: String = "x64") {
    fun assetName(version: String): String = "LEVYRA-$platform-$version-$arch.$extension"

    companion object {
        fun detect(os: String, arch: String, distribution: String = "", sandboxed: Boolean = false): DesktopUpdateTarget? {
            if (sandboxed) return null
            if (os.startsWith("Mac", true)) {
                return DesktopUpdateTarget("desktop-macos-v", "macOS", "dmg", if (arch == "aarch64") "arm64" else "x64")
            }
            if (arch.lowercase(Locale.ROOT) !in setOf("amd64", "x86_64")) return null
            if (os.startsWith("Windows", true)) return DesktopUpdateTarget("desktop-v", "Windows", "msi")
            if (!os.startsWith("Linux", true)) return null
            val ids = distribution.lineSequence().filter { it.startsWith("ID=") || it.startsWith("ID_LIKE=") }
                .flatMap { it.substringAfter('=').replace("\"", "").lowercase(Locale.ROOT).split(' ').asSequence() }.toSet()
            val extension = when {
                ids.any { it in setOf("debian", "ubuntu", "linuxmint", "pop") } -> "deb"
                ids.any { it in setOf("fedora", "rhel", "centos", "suse", "opensuse", "rocky", "almalinux") } -> "rpm"
                else -> return null
            }
            return DesktopUpdateTarget("desktop-linux-v", "Linux", extension)
        }
    }
}

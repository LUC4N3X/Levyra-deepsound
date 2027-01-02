package com.luc4n3x.levyra.desktop.app

import com.luc4n3x.levyra.domain.LevyraAppIcon
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import java.awt.Image
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import javax.swing.ImageIcon
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

internal object DesktopLauncherShortcuts {
    private const val MARKER = "launcher-icon"
    private const val LINUX_KEY = "X-Levyra-AppIcon"
    private const val SHCNE_ASSOCCHANGED = 0x08000000
    private const val SHCNF_IDLIST = 0
    private val SmallIconSizes = listOf(16, 20, 24, 32, 40, 48, 64, 128)
    private val logger = System.getLogger("Levyra.Desktop")

    private val windowsScript = listOf(
        "\$shell = New-Object -ComObject WScript.Shell",
        "\$failed = @()",
        "\$roots = @([Environment]::GetFolderPath('Programs'), [Environment]::GetFolderPath('Desktop'), " +
            "(Join-Path \$env:APPDATA 'Microsoft\\Internet Explorer\\Quick Launch\\User Pinned\\TaskBar'), " +
            "(Join-Path \$env:APPDATA 'Microsoft\\Internet Explorer\\Quick Launch\\User Pinned\\StartMenu'))",
        "foreach (\$root in \$roots) { if (-not \$root -or -not (Test-Path -LiteralPath \$root)) { continue }; " +
            "foreach (\$file in Get-ChildItem -LiteralPath \$root -Filter '*.lnk' -Recurse -ErrorAction SilentlyContinue) { " +
            "try { \$link = \$shell.CreateShortcut(\$file.FullName); " +
            "if (\$link.TargetPath -ieq \$env:LEVYRA_EXE -and \$link.IconLocation -ne \$env:LEVYRA_ICON) { " +
            "\$link.IconLocation = \$env:LEVYRA_ICON; \$link.Save() } } " +
            "catch { \$failed += \$file.FullName + ': ' + \$_.Exception.Message } } }",
        "if (\$failed.Count -gt 0) { [Console]::Out.WriteLine(\$failed -join [Environment]::NewLine); exit 1 }"
    ).joinToString("; ")

    @Synchronized
    fun apply(icon: LevyraAppIcon, png: ByteArray, root: Path) {
        val marker = root.resolve(MARKER)
        if (icon.isDefault && !Files.exists(marker)) return
        runCatching {
            if (!icon.isDefault) writeAtomically(marker, icon.id.toByteArray())
            val applied = when {
                DesktopPlatform.isLinux -> applyLinux(icon, png, root)
                DesktopPlatform.isWindows -> applyWindows(icon, png, root)
                DesktopPlatform.isMac -> {
                    MacDockIcon.apply(png)
                    true
                }
                else -> false
            }
            if (applied && icon.isDefault) Files.deleteIfExists(marker)
        }.onFailure { logger.log(System.Logger.Level.WARNING, "Launcher shortcut icon not applied", it) }
    }

    fun icoFromPng(png: ByteArray): ByteArray {
        val source = ImageIO.read(png.inputStream())
        val entries = SmallIconSizes.map { it to scaledPng(source, it) } + (source.width to png)
        val header = 6 + 16 * entries.size
        return ByteBuffer.allocate(header + entries.sumOf { it.second.size }).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(0)
            putShort(1)
            putShort(entries.size.toShort())
            var offset = header
            entries.forEach { (size, image) ->
                put(size.toByte())
                put(size.toByte())
                put(0)
                put(0)
                putShort(1)
                putShort(32)
                putInt(image.size)
                putInt(offset)
                offset += image.size
            }
            entries.forEach { put(it.second) }
        }.array()
    }

    private fun scaledPng(source: BufferedImage, size: Int): ByteArray {
        val scaled = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val graphics = scaled.createGraphics()
        ImageIcon(source.getScaledInstance(size, size, Image.SCALE_AREA_AVERAGING)).paintIcon(null, graphics, 0, 0)
        graphics.dispose()
        return ByteArrayOutputStream().also { ImageIO.write(scaled, "png", it) }.toByteArray()
    }

    fun linuxOverride(installed: String, iconPath: Path, icon: LevyraAppIcon): String {
        val path = iconPath.toAbsolutePath().toString()
        require(path.none { it == '\n' || it == '\r' })
        var replaced = false
        val lines = installed.lines().flatMap { line ->
            when {
                line.startsWith("$LINUX_KEY=") -> emptyList()
                line.startsWith("Icon=") && !replaced -> {
                    replaced = true
                    listOf("Icon=$path", "$LINUX_KEY=${icon.id}")
                }
                else -> listOf(line)
            }
        }
        require(replaced)
        return lines.joinToString("\n").trimEnd() + "\n"
    }

    private fun applyWindows(icon: LevyraAppIcon, png: ByteArray, root: Path): Boolean {
        val executable = DesktopProtocolRegistrar.resolveExecutable() ?: return false
        val location = if (icon.isDefault) {
            "$executable,0"
        } else {
            val file = Files.createDirectories(root.resolve("icons")).resolve("levyra_icon_${icon.id}.ico")
            writeAtomically(file, icoFromPng(png))
            "${file.toAbsolutePath()},0"
        }
        val output = Files.createTempFile(Files.createDirectories(root.resolve("icons")), ".shortcuts-", ".log")
        try {
            val builder = ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-Command", windowsScript)
                .redirectErrorStream(true)
                .redirectOutput(output.toFile())
            builder.environment()["LEVYRA_EXE"] = executable
            builder.environment()["LEVYRA_ICON"] = location
            val process = builder.start()
            check(process.waitFor(30, TimeUnit.SECONDS)) {
                process.destroyForcibly().waitFor(5, TimeUnit.SECONDS)
                "Shortcut update timed out"
            }
            check(process.exitValue() == 0) {
                "Shortcut update failed (${process.exitValue()}): ${String(Files.readAllBytes(output), Charset.defaultCharset()).trim()}"
            }
        } finally {
            Files.deleteIfExists(output)
        }
        runCatching { Native.load("shell32", ShellNotify::class.java).SHChangeNotify(SHCNE_ASSOCCHANGED, SHCNF_IDLIST, null, null) }
            .onFailure { logger.log(System.Logger.Level.DEBUG, "Shell icon refresh unavailable", it) }
        return true
    }

    private fun applyLinux(icon: LevyraAppIcon, png: ByteArray, root: Path): Boolean {
        val executable = LinuxDesktopIntegration.executable() ?: return false
        val lib = executable.parent?.parent?.resolve("lib") ?: return false
        val installed = runCatching { lib.listDirectoryEntries("*.desktop") }.getOrDefault(emptyList())
            .filter { it.isRegularFile() }
            .firstOrNull { entry ->
                Files.readString(entry).lineSequence().any { it.startsWith("Exec=") && it.contains(executable.toString()) }
            } ?: return false
        val applications = Files.createDirectories(LinuxDesktopIntegration.dataHome().resolve("applications"))
        val target = applications.resolve(installed.name)
        val ours = !Files.exists(target) || Files.readString(target).lineSequence().any { it.startsWith("$LINUX_KEY=") }
        if (!ours) return false
        if (icon.isDefault) {
            Files.deleteIfExists(target)
            return true
        }
        val iconFile = Files.createDirectories(root.resolve("icons")).resolve("levyra_icon_${icon.id}.png")
        writeAtomically(iconFile, png)
        writeAtomically(target, linuxOverride(Files.readString(installed), iconFile, icon).toByteArray())
        return true
    }

    private fun writeAtomically(target: Path, bytes: ByteArray) {
        if (Files.exists(target) && Files.readAllBytes(target).contentEquals(bytes)) return
        val temporary = Files.createTempFile(target.parent, ".levyra-", ".tmp")
        try {
            Files.write(temporary, bytes)
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    @Suppress("FunctionName")
    private interface ShellNotify : Library {
        fun SHChangeNotify(eventId: Int, flags: Int, item1: Pointer?, item2: Pointer?)
    }
}

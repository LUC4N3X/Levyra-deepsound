package com.luc4n3x.levyra.desktop.app

import java.awt.Toolkit
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.concurrent.TimeUnit

internal object LinuxDesktopIntegration {
    val launcherId: String get() = System.getenv("FLATPAK_ID")?.takeIf(String::isNotBlank) ?: "levyra-Levyra"

    fun linkWindowsToLauncher() {
        if (!DesktopPlatform.isLinux) return
        runCatching {
            val toolkit = Toolkit.getDefaultToolkit()
            toolkit.javaClass.getDeclaredField("awtAppClassName").apply { isAccessible = true }
                .set(toolkit, launcherId)
        }.onFailure { System.getLogger("Levyra.Desktop").log(System.Logger.Level.DEBUG, "Linux window class unavailable", it) }
    }

    fun executable(): Path? {
        if (DesktopPlatform.isFlatpak) return null
        val launcher = System.getProperty("jpackage.app-path").orEmpty().ifBlank {
            ProcessHandle.current().info().command().orElse("")
        }
        val executable = runCatching { Path.of(launcher) }.getOrNull() ?: return null
        return executable.takeIf { it.fileName.toString() == "Levyra" && Files.isExecutable(it) }
    }

    fun dataHome(): Path =
        System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }?.let(Path::of)?.takeIf { it.isAbsolute }
            ?: Path.of(System.getProperty("user.home")).resolve(".local/share")

    fun register() {
        val executable = executable() ?: return
        runCatching {
            val applications = Files.createDirectories(dataHome().resolve("applications"))
            val target = applications.resolve("levyra-url.desktop")
            val content = desktopEntry(executable)
            if (!Files.exists(target) || Files.readString(target) != content) {
                val temporary = Files.createTempFile(applications, ".levyra-", ".desktop")
                try {
                    Files.writeString(temporary, content)
                    Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
                } finally { Files.deleteIfExists(temporary) }
            }
            val process = ProcessBuilder("xdg-mime", "default", "levyra-url.desktop", "x-scheme-handler/levyra")
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start()
            check(process.waitFor(5, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                "Linux protocol association timed out"
            }
            check(process.exitValue() == 0) { "Linux protocol association failed" }
        }.onFailure { System.getLogger("Levyra.Desktop").log(System.Logger.Level.DEBUG, "Linux protocol registration unavailable", it) }
    }

    fun desktopEntry(executable: Path): String {
        val command = executable.toAbsolutePath().toString()
        require(command.none { it == '\n' || it == '\r' })
        val argument = buildString {
            for (character in command) {
                if (character == '%') append("%%") else {
                    if (character in setOf('"', '$', '`', '\\')) append('\\')
                    append(character)
                }
            }
        }
        val quoted = argument.replace("\\", "\\\\")
        return "[Desktop Entry]\nType=Application\nName=Levyra\nExec=\"$quoted\" %u\nTerminal=false\nNoDisplay=true\nMimeType=x-scheme-handler/levyra;\n"
    }
}

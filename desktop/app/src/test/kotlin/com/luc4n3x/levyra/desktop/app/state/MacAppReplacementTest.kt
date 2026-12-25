package com.luc4n3x.levyra.desktop.app.state

import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MacAppReplacementTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun onlyTheLevyraBundleCanBeReplaced() {
        assertTrue(isLevyraBundle(bundle("Levyra.app", "io.github.LUC4N3X.Levyra")))
        assertFalse(isLevyraBundle(bundle("Editor.app", "com.example.editor")))
        assertFalse(isLevyraBundle(bundle("Handler.app", "com.example.editor</string><key>CFBundleURLName</key><string>io.github.LUC4N3X.Levyra")))
        assertFalse(isLevyraBundle(temporary.newFolder("Empty.app").toPath()))
    }

    @Test
    fun aFailedReplacementRestoresTheInstalledAppDespiteAnOldBackup() {
        assumeTrue(Files.isExecutable(Path.of("/bin/sh")))
        val tools = temporary.newFolder("tools").toPath()
        mapOf(
            "lockf" to "shift 4\nexec \"\$@\"",
            "hdiutil" to "exit 0",
            "codesign" to "exit 0",
            "open" to "exit 0",
            "pgrep" to "echo \"\$2\" > \"$tools/pattern\"\nexit 1",
            "ditto" to "mkdir \"$2\" && echo new > \"$2/version\"",
            "mv" to "case \"$1\" in *.update) exit 1;; esac\nexec /bin/mv \"$@\""
        ).forEach { (name, body) ->
            tools.resolve(name).toFile().apply {
                writeText("#!/bin/sh\n$body\n")
                setExecutable(true)
            }
        }
        val app = temporary.newFolder("Applications", "Levyra (Intel).app").toPath()
        Files.writeString(app.resolve("version"), "installed")
        val backup = Files.createDirectory(app.resolveSibling("${app.fileName}.previous"))
        Files.writeString(backup.resolve("version"), "old")
        val finished = ProcessBuilder("true").start().apply { waitFor() }.pid()

        val updater = ProcessBuilder("/bin/sh", "src/main/resources/updates/install-macos-update.sh", "$finished", "update.dmg", "$app")
            .apply { environment().merge("PATH", "$tools:") { path, stubs -> stubs + path } }
            .redirectErrorStream(true)
            .redirectOutput(temporary.newFile("updater.log"))
            .start()

        assertTrue(updater.waitFor(30, TimeUnit.SECONDS))
        assertEquals(1, updater.exitValue())
        assertEquals("installed", Files.readString(app.resolve("version")))
        assertFalse(Files.exists(backup))
        assertTrue(Regex(Files.readString(tools.resolve("pattern")).trim()).containsMatchIn("$app/Contents/MacOS/Levyra"))
    }

    private fun bundle(name: String, identifier: String) = temporary.newFolder(name).toPath().also { app ->
        Files.createDirectories(app.resolve("Contents"))
        Files.writeString(app.resolve("Contents/Info.plist"), "<key>CFBundleIdentifier</key><string>$identifier</string>")
    }
}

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
        val app = installedApp()
        val backup = Files.createDirectory(app.resolveSibling("${app.fileName}.previous"))
        Files.writeString(backup.resolve("version"), "old")

        val status = update(app, "mv" to "case \"$1\" in *.update) exit 1;; esac\nexec /bin/mv \"$@\"")

        assertEquals(1, status)
        assertEquals("installed", Files.readString(app.resolve("version")))
        assertFalse(Files.exists(backup))
        val pattern = Files.readString(temporary.root.toPath().resolve("tools/pattern")).trim()
        assertTrue(Regex(pattern).containsMatchIn("$app/Contents/MacOS/Levyra"))
    }

    @Test
    fun anAppInstalledDuringTheUpdateIsKept() {
        val app = installedApp()

        val status = update(
            app,
            "codesign" to "/bin/mv \"$app\" \"$app.trash\" && mkdir \"$app\" && printf newer > \"$app/version\""
        )

        assertEquals(0, status)
        assertEquals("newer", Files.readString(app.resolve("version")))
        assertFalse(Files.exists(app.resolveSibling("${app.fileName}.update")))
    }

    @Test
    fun aSecondUpdateLeavesTheRunningOneAlone() {
        val app = installedApp()
        val staged = Files.createDirectory(app.resolveSibling("${app.fileName}.update"))

        assertEquals(75, update(app, "shlock" to "exit 1"))
        assertEquals("installed", Files.readString(app.resolve("version")))
        assertTrue(Files.exists(staged))
    }

    private fun installedApp(): Path {
        assumeTrue(Files.isExecutable(Path.of("/bin/sh")))
        val app = temporary.newFolder("Applications", "Levyra (Intel).app").toPath()
        Files.writeString(app.resolve("version"), "installed")
        return app
    }

    private fun update(app: Path, stub: Pair<String, String>): Int {
        val tools = temporary.newFolder("tools").toPath()
        val stubs = mapOf(
            "shlock" to "exit 0",
            "hdiutil" to "exit 0",
            "codesign" to "exit 0",
            "open" to "exit 0",
            "pgrep" to "echo \"\$2\" > \"$tools/pattern\"\nexit 1",
            "ditto" to "mkdir \"$2\" && echo new > \"$2/version\""
        ) + stub
        stubs.forEach { (name, body) ->
            tools.resolve(name).toFile().apply {
                writeText("#!/bin/sh\n$body\n")
                setExecutable(true)
            }
        }
        val finished = ProcessBuilder("true").start().apply { waitFor() }.pid()
        val updater = ProcessBuilder("/bin/sh", "src/main/resources/updates/install-macos-update.sh", "$finished", "update.dmg", "$app")
            .apply { environment().merge("PATH", "$tools:") { path, added -> added + path } }
            .redirectErrorStream(true)
            .redirectOutput(temporary.newFile("updater.log"))
            .start()
        assertTrue(updater.waitFor(30, TimeUnit.SECONDS))
        return updater.exitValue()
    }

    private fun bundle(name: String, identifier: String) = temporary.newFolder(name).toPath().also { app ->
        Files.createDirectories(app.resolve("Contents"))
        Files.writeString(app.resolve("Contents/Info.plist"), "<key>CFBundleIdentifier</key><string>$identifier</string>")
    }
}

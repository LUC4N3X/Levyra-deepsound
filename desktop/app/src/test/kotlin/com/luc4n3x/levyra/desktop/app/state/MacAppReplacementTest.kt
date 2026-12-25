package com.luc4n3x.levyra.desktop.app.state

import java.nio.file.Files
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MacAppReplacementTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun onlyTheLevyraBundleCanBeReplaced() {
        assertTrue(isLevyraBundle(bundle("Levyra.app", "io.github.LUC4N3X.Levyra")))
        assertFalse(isLevyraBundle(bundle("Editor.app", "com.example.editor")))
        assertFalse(isLevyraBundle(temporary.newFolder("Empty.app").toPath()))
    }

    private fun bundle(name: String, identifier: String) = temporary.newFolder(name).toPath().also { app ->
        Files.createDirectories(app.resolve("Contents"))
        Files.writeString(app.resolve("Contents/Info.plist"), "<key>CFBundleIdentifier</key><string>$identifier</string>")
    }
}

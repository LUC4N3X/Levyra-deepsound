package com.luc4n3x.levyra.desktop.core.storage

import java.nio.file.Paths
import org.junit.Assert.assertEquals
import org.junit.Test

class AppPathsLinuxRootTest {

    @Test
    fun nativeInstallFollowsXdgDataHome() {
        val environment = mapOf("XDG_DATA_HOME" to "/data")
        assertEquals(Paths.get("/data", "Levyra"), AppPaths.linuxRoot("/home/user", environment::get))
        assertEquals(Paths.get("/home/user", ".local", "share", "Levyra"), AppPaths.linuxRoot("/home/user", emptyMap<String, String>()::get))
    }

    @Test
    fun flatpakSharesTheNativeDataDirectory() {
        val sandbox = mapOf("FLATPAK_ID" to "io.github.LUC4N3X.Levyra", "XDG_DATA_HOME" to "/home/user/.var/app/io.github.LUC4N3X.Levyra/data")
        assertEquals(Paths.get("/home/user", ".local", "share", "Levyra"), AppPaths.linuxRoot("/home/user", sandbox::get))
        assertEquals(Paths.get("/host", "Levyra"), AppPaths.linuxRoot("/home/user", (sandbox + ("HOST_XDG_DATA_HOME" to "/host"))::get))
    }
}

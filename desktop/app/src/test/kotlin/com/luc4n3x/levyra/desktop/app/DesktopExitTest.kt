package com.luc4n3x.levyra.desktop.app

import com.sun.jna.NativeLibrary
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DesktopExitTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun aNativeExitHandlerThatNeverReturnsDoesNotKeepTheAppOpen() {
        assumeTrue(DesktopPlatform.isLinux)
        val leftover = temporary.newFile()
        val classpath = listOf(StuckExitHandler::class.java, DesktopPlatform::class.java, NativeLibrary::class.java, Unit::class.java)
            .map { File(it.protectionDomain.codeSource.location.toURI()).path }
            .distinct()
            .joinToString(File.pathSeparator)
        val java = File(System.getProperty("java.home"), "bin/java").path
        val process = ProcessBuilder(java, "-cp", classpath, StuckExitHandler::class.java.name, leftover.path)
            .inheritIO()
            .start()
        try {
            assertTrue(process.waitFor(30, TimeUnit.SECONDS))
            assertEquals(7, process.exitValue())
            assertFalse(leftover.exists())
        } finally {
            process.destroyForcibly()
        }
    }
}

internal object StuckExitHandler {
    @JvmStatic
    fun main(args: Array<String>) {
        File(args.single()).deleteOnExit()
        val process = NativeLibrary.getProcess()
        process.getFunction("on_exit").invokeInt(arrayOf(process.getFunction("pause"), null))
        exitDesktop(7)
    }
}

package com.luc4n3x.levyra.desktop.app

import com.sun.jna.NativeLibrary
import kotlin.system.exitProcess

internal fun exitDesktop(status: Int): Nothing {
    try {
        if (DesktopPlatform.isLinux) skipNativeExitHandlers()
    } finally {
        exitProcess(status)
    }
}

private fun skipNativeExitHandlers() {
    try {
        val process = NativeLibrary.getProcess()
        process.getFunction("on_exit").invokeInt(arrayOf(process.getFunction("_exit"), null))
    } catch (error: LinkageError) {
        System.getLogger("Levyra.Desktop").log(System.Logger.Level.DEBUG, "Native exit handlers stay active", error)
    }
}

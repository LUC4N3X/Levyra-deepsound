package com.luc4n3x.levyra.desktop.app

import java.awt.Desktop
import java.awt.desktop.AppReopenedListener

internal object MacDesktopIntegration {
    fun install(onReopen: () -> Unit, onQuit: () -> Unit) {
        if (!DesktopPlatform.isMac) return
        val desktop = Desktop.getDesktop()
        desktop.setQuitHandler { _, _ -> onQuit() }
        desktop.addAppEventListener(AppReopenedListener { onReopen() })
    }
}

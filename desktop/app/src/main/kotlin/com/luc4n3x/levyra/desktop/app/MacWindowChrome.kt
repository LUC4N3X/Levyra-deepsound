package com.luc4n3x.levyra.desktop.app

import androidx.compose.ui.awt.ComposeWindow
import com.luc4n3x.levyra.desktop.app.MacRuntime.classNamed
import com.luc4n3x.levyra.desktop.app.MacRuntime.send
import com.luc4n3x.levyra.desktop.app.MacRuntime.text
import com.sun.jna.Pointer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay

internal object MacWindowChrome {
    private const val COMPACT_TOOLBAR_STYLE = 4L
    private const val HANDLE_RETRY_MS = 16L

    fun extendContent(window: ComposeWindow) {
        if (!DesktopPlatform.isMac) return
        window.rootPane.putClientProperty("apple.awt.fullWindowContent", true)
        window.rootPane.putClientProperty("apple.awt.transparentTitleBar", true)
        window.rootPane.putClientProperty("apple.awt.windowTitleVisible", false)
    }

    suspend fun style(window: ComposeWindow, dark: Boolean, fullscreen: Boolean) {
        if (!DesktopPlatform.isMac) return
        while (!window.isShowing || window.windowHandle == 0L) delay(HANDLE_RETRY_MS)
        val handle = Pointer(window.windowHandle)
        while (!isOnScreen(handle)) delay(HANDLE_RETRY_MS)
        MacRuntime.onMainThread {
            val appearance = if (dark) "NSAppearanceNameDarkAqua" else "NSAppearanceNameAqua"
            send(handle, "setAppearance:", send(classNamed("NSAppearance"), "appearanceNamed:", text(appearance)))
            if (fullscreen) {
                send(handle, "setToolbar:", null)
            } else if (send(handle, "toolbar") == null) {
                val toolbar = send(send(classNamed("NSToolbar"), "alloc"), "initWithIdentifier:", text("LevyraTitleBar"))
                send(handle, "setToolbarStyle:", COMPACT_TOOLBAR_STYLE)
                send(handle, "setToolbar:", toolbar)
                send(toolbar, "release")
            }
        }
    }

    private suspend fun isOnScreen(handle: Pointer): Boolean {
        val visible = CompletableDeferred<Boolean>()
        MacRuntime.onMainThread { visible.complete(MacRuntime.sendForFlag(handle, "isVisible")) }
        return visible.await()
    }
}

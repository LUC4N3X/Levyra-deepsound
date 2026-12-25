package com.luc4n3x.levyra.desktop.app

import androidx.compose.ui.awt.ComposeWindow
import com.sun.jna.Callback
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import java.util.concurrent.ConcurrentLinkedQueue
import kotlinx.coroutines.delay

internal object MacWindowChrome {
    private const val COMPACT_TOOLBAR_STYLE = 4L
    private const val HANDLE_RETRY_MS = 16L
    private val logger = System.getLogger("Levyra.Desktop")
    private val runtime by lazy { NativeLibrary.getInstance("objc") }
    private val system by lazy { NativeLibrary.getInstance("System") }
    private val pending = ConcurrentLinkedQueue<() -> Unit>()
    private val runPending = object : MainThreadTask {
        override fun invoke(context: Pointer?) {
            val task = pending.poll() ?: return
            runCatching(task).onFailure { logger.log(System.Logger.Level.WARNING, "Window chrome not applied", it) }
        }
    }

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
        onMainThread {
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

    private fun onMainThread(task: () -> Unit) {
        pending += task
        system.getFunction("dispatch_async_f")
            .invokeVoid(arrayOf(system.getGlobalVariableAddress("_dispatch_main_q"), null, runPending))
    }

    private fun classNamed(name: String): Pointer = runtime.getFunction("objc_getClass").invokePointer(arrayOf(name))

    private fun text(value: String): Pointer? = send(classNamed("NSString"), "stringWithUTF8String:", value)

    private fun send(target: Pointer?, selector: String, vararg arguments: Any?): Pointer? {
        val name = runtime.getFunction("sel_registerName").invokePointer(arrayOf(selector))
        return runtime.getFunction("objc_msgSend").invokePointer(arrayOf(target, name, *arguments))
    }

    private interface MainThreadTask : Callback {
        fun invoke(context: Pointer?)
    }
}

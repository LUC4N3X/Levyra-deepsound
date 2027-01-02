package com.luc4n3x.levyra.desktop.app

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.sun.jna.CallbackReference
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinDef.LPARAM
import com.sun.jna.platform.win32.WinDef.LRESULT
import com.sun.jna.platform.win32.WinDef.POINT
import com.sun.jna.platform.win32.WinDef.WPARAM
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import java.awt.Window
import java.util.concurrent.ConcurrentHashMap

internal class WindowsCaption private constructor(private val handle: HWND) {
    @Volatile
    var captionHeight: Int = 0

    @Volatile
    private var frameInset: Int = 0

    private val controls = ConcurrentHashMap<String, Rect>()
    private val procedure = WinUser.WindowProc { hwnd, message, wParam, lParam ->
        runCatching { dispatch(hwnd, message, wParam, lParam) }
            .getOrElse { forward(hwnd, message, wParam, lParam) }
    }
    private val original: Pointer = currentProcedure(handle)
    private val children = mutableListOf<ChildSubclass>()

    init {
        install(handle, procedure)
        User32.INSTANCE.EnumChildWindows(handle, { child, _ ->
            children += ChildSubclass(child)
            true
        }, null)
        refreshFrame()
    }

    fun setControl(key: String, bounds: Rect?) {
        if (bounds == null) controls.remove(key) else controls[key] = bounds
    }

    private fun refreshFrame() {
        User32.INSTANCE.SetWindowPos(handle, null, 0, 0, 0, 0, FRAME_CHANGED_FLAGS)
    }

    private fun dispatch(hwnd: HWND, message: Int, wParam: WPARAM, lParam: LPARAM): LRESULT = when {
        message == WM_NCCALCSIZE && wParam.toLong() != 0L -> calculateClientArea(hwnd, message, wParam, lParam)
        message == WM_NCHITTEST -> hitTest(hwnd, message, wParam, lParam)
        message == WM_GETMINMAXINFO -> scaleMinimumSize(hwnd, message, wParam, lParam)
        else -> forward(hwnd, message, wParam, lParam)
    }

    private fun calculateClientArea(hwnd: HWND, message: Int, wParam: WPARAM, lParam: LPARAM): LRESULT {
        val proposed = Pointer(lParam.toLong())
        val left = proposed.getInt(0)
        val top = proposed.getInt(4)
        val result = forward(hwnd, message, wParam, lParam)
        val inset = (proposed.getInt(0) - left).coerceAtLeast(0)
        frameInset = inset
        proposed.setInt(4, if (Native32.INSTANCE.IsZoomed(hwnd)) top + inset else top)
        return result
    }

    private fun scaleMinimumSize(hwnd: HWND, message: Int, wParam: WPARAM, lParam: LPARAM): LRESULT {
        val result = forward(hwnd, message, wParam, lParam)
        val limits = Pointer(lParam.toLong())
        val dpi = Native32.INSTANCE.GetDpiForWindow(hwnd)
        for (offset in MIN_TRACK_SIZE_OFFSETS) {
            limits.setInt(offset, limits.getInt(offset) * dpi / UNSCALED_DPI)
        }
        return result
    }

    private fun hitTest(hwnd: HWND, message: Int, wParam: WPARAM, lParam: LPARAM): LRESULT {
        val native = forward(hwnd, message, wParam, lParam)
        if (native.toInt() in RESIZE_EDGES) return native
        return LRESULT((classify(lParam) ?: return native).toLong())
    }

    private fun classify(lParam: LPARAM): Int? {
        val raw = lParam.toLong().toInt()
        val point = POINT(raw.toShort().toInt(), (raw shr 16).toShort().toInt())
        Native32.INSTANCE.ScreenToClient(handle, point)
        if (point.y < 0) return null
        val position = Offset(point.x.toFloat(), point.y.toFloat())
        return when {
            !Native32.INSTANCE.IsZoomed(handle) && point.y < frameInset -> HTTOP
            point.y >= captionHeight -> HTCLIENT
            controls.values.any { it.contains(position) } -> HTCLIENT
            else -> HTCAPTION
        }
    }

    private fun forward(hwnd: HWND, message: Int, wParam: WPARAM, lParam: LPARAM): LRESULT =
        User32.INSTANCE.CallWindowProc(original, hwnd, message, wParam, lParam)

    fun release() {
        children.forEach(ChildSubclass::release)
        children.clear()
        User32.INSTANCE.SetWindowLongPtr(handle, GWLP_WNDPROC, original)
        refreshFrame()
    }

    private inner class ChildSubclass(private val child: HWND) {
        fun release() {
            User32.INSTANCE.SetWindowLongPtr(child, GWLP_WNDPROC, original)
        }

        private val procedure = WinUser.WindowProc { hwnd, message, wParam, lParam ->
            val area = if (message == WM_NCHITTEST) runCatching { classify(lParam) }.getOrNull() else null
            if (area != null && area != HTCLIENT) {
                LRESULT(HTTRANSPARENT.toLong())
            } else {
                User32.INSTANCE.CallWindowProc(original, hwnd, message, wParam, lParam)
            }
        }
        private val original: Pointer = currentProcedure(child)

        init {
            install(child, procedure)
        }
    }

    @Suppress("FunctionName")
    private interface Native32 : StdCallLibrary {
        fun IsZoomed(window: HWND): Boolean
        fun ScreenToClient(window: HWND, point: POINT): Boolean
        fun GetDpiForWindow(window: HWND): Int

        companion object {
            val INSTANCE: Native32 = Native.load("user32", Native32::class.java, W32APIOptions.DEFAULT_OPTIONS)
        }
    }

    companion object {
        private fun currentProcedure(window: HWND): Pointer =
            Pointer(User32.INSTANCE.GetWindowLongPtr(window, GWLP_WNDPROC).toLong())

        private fun install(window: HWND, procedure: WinUser.WindowProc) {
            User32.INSTANCE.SetWindowLongPtr(window, GWLP_WNDPROC, CallbackReference.getFunctionPointer(procedure))
        }

        private const val GWLP_WNDPROC = -4
        private const val WM_GETMINMAXINFO = 0x0024
        private const val WM_NCCALCSIZE = 0x0083
        private const val WM_NCHITTEST = 0x0084
        private const val HTTRANSPARENT = -1
        private const val HTCLIENT = 1
        private const val HTCAPTION = 2
        private const val HTTOP = 12
        private const val UNSCALED_DPI = 96
        private val MIN_TRACK_SIZE_OFFSETS = longArrayOf(24L, 28L)
        private val RESIZE_EDGES = setOf(10, 11, 13, 14, 15, 16, 17)
        private const val FRAME_CHANGED_FLAGS = 0x0001 or 0x0002 or 0x0004 or 0x0010 or 0x0020

        val isSupported: Boolean = System.getProperty("os.name")
            .orEmpty()
            .startsWith("Windows", ignoreCase = true)

        fun install(window: Window): WindowsCaption? {
            if (!isSupported || !window.isDisplayable) return null
            val pointer = Native.getWindowPointer(window) ?: return null
            return runCatching { WindowsCaption(HWND(pointer)) }.getOrNull()
        }
    }
}

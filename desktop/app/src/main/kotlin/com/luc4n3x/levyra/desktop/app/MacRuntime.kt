package com.luc4n3x.levyra.desktop.app

import com.sun.jna.Callback
import com.sun.jna.CallbackReference
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import java.util.concurrent.ConcurrentLinkedQueue

internal object MacRuntime {
    private const val GLOBAL_BLOCK = 1 shl 28
    private const val BLOCK_BYTES = 32L
    private const val DESCRIPTOR_BYTES = 16L
    private val logger = System.getLogger("Levyra.Desktop")
    private val runtime by lazy { NativeLibrary.getInstance("objc") }
    private val system by lazy { NativeLibrary.getInstance("System") }
    private val pending = ConcurrentLinkedQueue<() -> Unit>()
    private val runPending = object : MainThreadTask {
        override fun invoke(context: Pointer?) {
            val task = pending.poll() ?: return
            runCatching(task).onFailure { logger.log(System.Logger.Level.WARNING, "macOS call failed", it) }
        }
    }

    fun onMainThread(task: () -> Unit) {
        pending += task
        system.getFunction("dispatch_async_f")
            .invokeVoid(arrayOf(system.getGlobalVariableAddress("_dispatch_main_q"), null, runPending))
    }

    fun classNamed(name: String): Pointer = runtime.getFunction("objc_getClass").invokePointer(arrayOf(name))

    fun text(value: String): Pointer? {
        val bytes = value.toByteArray(Charsets.UTF_8) + 0
        return send(classNamed("NSString"), "stringWithUTF8String:", bytes)
    }

    fun number(value: Double): Pointer? = send(classNamed("NSNumber"), "numberWithDouble:", value)

    fun send(target: Pointer?, selector: String, vararg arguments: Any?): Pointer? =
        runtime.getFunction("objc_msgSend").invokePointer(message(target, selector, arguments))

    fun sendForDouble(target: Pointer?, selector: String): Double =
        runtime.getFunction("objc_msgSend").invokeDouble(message(target, selector, emptyArray()))

    fun sendForFlag(target: Pointer?, selector: String): Boolean =
        runtime.getFunction("objc_msgSend").invokeInt(message(target, selector, emptyArray())) and 0xFF != 0

    fun block(handler: Callback): Memory {
        val descriptor = Memory(DESCRIPTOR_BYTES).apply {
            setLong(0L, 0L)
            setLong(Native.LONG_SIZE.toLong(), BLOCK_BYTES)
        }
        return BlockMemory(handler, descriptor).apply {
            setPointer(0L, system.getGlobalVariableAddress("_NSConcreteGlobalBlock"))
            setInt(8L, GLOBAL_BLOCK)
            setInt(12L, 0)
            setPointer(16L, CallbackReference.getFunctionPointer(handler))
            setPointer(24L, descriptor)
        }
    }

    private fun message(target: Pointer?, selector: String, arguments: Array<out Any?>): Array<Any?> =
        arrayOf(target, runtime.getFunction("sel_registerName").invokePointer(arrayOf(selector)), *arguments)

    @Suppress("unused", "UnusedPrivateProperty")
    private class BlockMemory(private val handler: Callback, private val descriptor: Memory) : Memory(BLOCK_BYTES)

    private interface MainThreadTask : Callback {
        fun invoke(context: Pointer?)
    }
}

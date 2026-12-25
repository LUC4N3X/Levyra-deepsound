package com.luc4n3x.levyra.js

import java.nio.charset.StandardCharsets
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

class QuickJsException(val kind: String, message: String) : RuntimeException("QuickJS $kind: $message") {
    val corruptsRuntime: Boolean get() = kind == "timeout" || kind == "oom" || kind == "stack" || kind == "closed"
}

internal object QuickJsNative {
    @JvmStatic external fun create(memoryLimit: Long, stackLimit: Long): Long
    @JvmStatic external fun eval(handle: Long, token: Long, source: ByteArray, fileName: String, timeoutMs: Long): ByteArray?
    @JvmStatic external fun cancel(handle: Long, token: Long)
    @JvmStatic external fun memoryUsed(handle: Long): Long
    @JvmStatic external fun destroy(handle: Long)
}

class QuickJsEngine private constructor(private val executor: ExecutorService) {
    private val handleLock = Any()
    private val closed = AtomicBoolean(false)
    private val evaluationTokens = AtomicLong(0L)
    private val runningToken = AtomicLong(NO_CANCEL_TOKEN)
    private var handle = 0L

    val isClosed: Boolean get() = closed.get()

    suspend fun evaluate(source: String, fileName: String, timeoutMs: Long): String? {
        val evaluationId = evaluationTokens.incrementAndGet()
        return submit(cancelToken = evaluationId) {
            QuickJsNative.eval(requireHandle(), evaluationId, source.toByteArray(StandardCharsets.UTF_8), fileName, timeoutMs)
                ?.toString(StandardCharsets.UTF_8)
        }
    }

    suspend fun memoryUsedBytes(): Long = submit(cancelToken = NO_CANCEL_TOKEN) { QuickJsNative.memoryUsed(requireHandle()) }

    fun close() {
        if (!closed.compareAndSet(false, true)) return
        synchronized(handleLock) { if (handle != 0L) QuickJsNative.cancel(handle, CANCEL_ALL_TOKEN) }
        runCatching {
            executor.execute {
                synchronized(handleLock) {
                    if (handle != 0L) QuickJsNative.destroy(handle)
                    handle = 0L
                }
            }
        }
        executor.shutdown()
    }

    private fun requireHandle(): Long = synchronized(handleLock) {
        if (closed.get() || handle == 0L) throw QuickJsException("closed", "engine closed")
        handle
    }

    private suspend fun <T> submit(cancelToken: Long, block: () -> T): T =
        suspendCancellableCoroutine { continuation ->
            val task = try {
                executor.submit {
                    runningToken.set(cancelToken)
                    val result = if (continuation.isActive) runCatching(block) else null
                    runningToken.set(NO_CANCEL_TOKEN)
                    if (result != null && continuation.isActive) {
                        result.fold(continuation::resume, continuation::resumeWithException)
                    }
                }
            } catch (_: RejectedExecutionException) {
                continuation.resumeWithException(QuickJsException("closed", "engine closed"))
                return@suspendCancellableCoroutine
            }
            continuation.invokeOnCancellation {
                task.cancel(false)
                if (cancelToken != NO_CANCEL_TOKEN && runningToken.get() == cancelToken) synchronized(handleLock) { if (handle != 0L) QuickJsNative.cancel(handle, cancelToken) }
            }
        }

    companion object {
        private const val THREAD_STACK_BYTES = 16L * 1024L * 1024L
        private const val NO_CANCEL_TOKEN = -1L
        private const val CANCEL_ALL_TOKEN = 0L
        const val LIBRARY_PATH_PROPERTY = "levyra.js.library"
        private val libraryLoaded: Result<Unit> by lazy { runCatching { loadNativeLibrary() } }

        val isAvailable: Boolean get() = libraryLoaded.isSuccess
        val loadFailure: Throwable? get() = libraryLoaded.exceptionOrNull()

        @Suppress("UnsafeDynamicallyLoadedCode")
        private fun loadNativeLibrary() {
            val path = System.getProperty(LIBRARY_PATH_PROPERTY)
            if (path == null) System.loadLibrary("levyrajs") else System.load(path)
        }

        suspend fun create(memoryLimitBytes: Long, stackLimitBytes: Long, threadName: String): QuickJsEngine {
            require(stackLimitBytes in 1 until THREAD_STACK_BYTES)
            libraryLoaded.getOrThrow()
            val executor = Executors.newSingleThreadExecutor { runnable ->
                Thread(null, runnable, threadName, THREAD_STACK_BYTES).apply { isDaemon = true }
            }
            val engine = QuickJsEngine(executor)
            try {
                engine.submit(cancelToken = NO_CANCEL_TOKEN) {
                    val created = QuickJsNative.create(memoryLimitBytes, stackLimitBytes)
                    synchronized(engine.handleLock) { engine.handle = created }
                }
            } catch (error: Throwable) {
                engine.close()
                throw error
            }
            return engine
        }
    }
}

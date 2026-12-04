package com.luc4n3x.levyra.js

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuickJsEngineTest {
    private suspend fun engine(memory: Long = 32L shl 20) = QuickJsEngine.create(memory, 1L shl 20, "quickjs-test")

    @Test
    fun evaluatesUnicodeAndKeepsGlobalState() = runBlocking {
        val engine = engine()
        try {
            engine.evaluate("var greeting = 'ciao 🎵 città';", "a.js", 1_000)
            assertEquals("CIAO 🎵 CITTÀ", engine.evaluate("greeting.toUpperCase()", "b.js", 1_000))
            assertNull(engine.evaluate("undefined", "c.js", 1_000))
        } finally {
            engine.close()
        }
    }

    @Test
    fun scriptErrorsAreReportedAndRuntimeStaysUsable() = runBlocking {
        val engine = engine()
        try {
            val error = runCatching { engine.evaluate("throw new Error('boom')", "a.js", 1_000) }.exceptionOrNull()
            assertTrue(error is QuickJsException && error.kind == "script" && !error.corruptsRuntime)
            assertEquals("2", engine.evaluate("1 + 1", "b.js", 1_000))
        } finally {
            engine.close()
        }
    }

    @Test
    fun nonAsciiErrorMessagesReachKotlinSafely() = runBlocking {
        val engine = engine()
        try {
            val error = runCatching { engine.evaluate("throw new Error('città 🎵')", "a.js", 1_000) }.exceptionOrNull()
            assertTrue(error is QuickJsException && error.kind == "script" && error.message.orEmpty().contains("citt"))
            assertEquals("2", engine.evaluate("1 + 1", "b.js", 1_000))
        } finally {
            engine.close()
        }
    }

    @Test
    fun timeoutWhileConvertingAThrownValueIsReportedAsTimeout() = runBlocking {
        val engine = engine()
        try {
            val error = runCatching {
                engine.evaluate("throw { toString() { for (;;) {} } }", "throw.js", 200)
            }.exceptionOrNull()
            assertTrue("$error", error is QuickJsException && error.kind == "timeout" && error.corruptsRuntime)
        } finally {
            engine.close()
        }
    }

    @Test
    fun resultConversionOutOfMemoryIsReportedAsOom() = runBlocking {
        val engine = engine()
        try {
            val error = runCatching {
                engine.evaluate("({ toString() { return 'x'.repeat(100000000) } })", "convert.js", 5_000)
            }.exceptionOrNull()
            assertTrue("$error", error is QuickJsException && error.kind == "oom" && error.corruptsRuntime)
        } finally {
            engine.close()
        }
    }

    @Test
    fun infiniteLoopStopsAtTheDeadline() = runBlocking {
        val engine = engine()
        try {
            val started = System.nanoTime()
            val error = runCatching { engine.evaluate("for (;;) {}", "loop.js", 200) }.exceptionOrNull()
            val elapsedMs = (System.nanoTime() - started) / 1_000_000
            assertTrue(error is QuickJsException && error.kind == "timeout" && error.corruptsRuntime)
            assertTrue("elapsed $elapsedMs", elapsedMs in 150..2_000)
        } finally {
            engine.close()
        }
    }

    @Test
    fun memoryLimitIsEnforced() = runBlocking {
        val engine = engine(memory = 8L shl 20)
        try {
            val error = runCatching {
                engine.evaluate("var a = []; for (;;) a.push(new Array(1e5).fill(1));", "oom.js", 5_000)
            }.exceptionOrNull()
            assertTrue("$error", error is QuickJsException && error.kind == "oom")
        } finally {
            engine.close()
        }
    }

    @Test
    fun deepRecursionFailsInsteadOfCrashing() = runBlocking {
        val engine = engine()
        try {
            val error = runCatching { engine.evaluate("function f(n){return f(n+1)+1} f(0)", "deep.js", 5_000) }.exceptionOrNull()
            assertTrue("$error", error is QuickJsException && error.kind == "stack")
        } finally {
            engine.close()
        }
    }

    @Test
    fun cancellationInterruptsRunningScript() = runBlocking {
        val engine = engine()
        try {
            val started = System.nanoTime()
            val result = withTimeoutOrNull(150) { engine.evaluate("for (;;) {}", "loop.js", 10_000) }
            assertNull(result)
            val elapsedMs = (System.nanoTime() - started) / 1_000_000
            assertTrue("elapsed $elapsedMs", elapsedMs < 2_000)
            assertEquals("3", engine.evaluate("1 + 2", "next.js", 1_000))
        } finally {
            engine.close()
        }
    }

    @Test
    fun cancellingQueuedEvaluationLeavesRunningOneAlone() = runBlocking {
        val engine = engine()
        try {
            val running = async { engine.evaluate("var t = Date.now(); while (Date.now() - t < 300) {} 'done'", "busy.js", 5_000) }
            delay(50)
            val queued = async { engine.evaluate("1", "queued.js", 5_000) }
            delay(20)
            queued.cancel()
            assertEquals("done", running.await())
            assertEquals("2", engine.evaluate("1 + 1", "after.js", 1_000))
        } finally {
            engine.close()
        }
    }

    @Test
    fun cancellingRunningThenQueuedEvaluationStopsTheRunningOne() = runBlocking {
        val engine = engine()
        try {
            val running = async { engine.evaluate("for (;;) {}", "spin.js", 0) }
            delay(50)
            val queued = async { engine.evaluate("1", "queued.js", 0) }
            delay(20)
            running.cancel()
            queued.cancel()
            assertEquals("2", withTimeoutOrNull(2_000) { engine.evaluate("1 + 1", "after.js", 1_000) })
        } finally {
            engine.close()
        }
    }

    @Test
    fun resultConversionStaysUnderTheDeadline() = runBlocking {
        val engine = engine()
        try {
            val started = System.nanoTime()
            try {
                engine.evaluate("({ toString() { for (;;) {} } })", "convert.js", 200)
                fail("conversion escaped the deadline")
            } catch (error: QuickJsException) {
                assertEquals("timeout", error.kind)
            }
            assertTrue((System.nanoTime() - started) / 1_000_000 < 2_000)
        } finally {
            engine.close()
        }
    }

    @Test
    fun closedEngineRejectsWorkAndCloseIsIdempotent() = runBlocking {
        val engine = engine()
        val pending = async { runCatching { engine.evaluate("for (;;) {}", "loop.js", 5_000) }.exceptionOrNull() }
        delay(50)
        engine.close()
        engine.close()
        assertTrue(pending.await() is QuickJsException)
        try {
            engine.evaluate("1", "a.js", 1_000)
            fail("closed engine evaluated")
        } catch (error: QuickJsException) {
            assertEquals("closed", error.kind)
        }
    }

    @Test
    fun repeatedCreateAndCloseDoesNotGrowNativeHeap() = runBlocking {
        repeat(5) { engine().close() }
        System.gc()
        val before = android.os.Debug.getNativeHeapAllocatedSize()
        repeat(40) {
            val engine = engine()
            engine.evaluate("var x = []; for (var i = 0; i < 20000; i++) x.push({i: i, s: 'v' + i}); x.length", "a.js", 2_000)
            engine.close()
        }
        delay(300)
        System.gc()
        val grownKb = (android.os.Debug.getNativeHeapAllocatedSize() - before) / 1024
        assertTrue("native heap grew ${grownKb}KB", grownKb < 8_192)
    }
}

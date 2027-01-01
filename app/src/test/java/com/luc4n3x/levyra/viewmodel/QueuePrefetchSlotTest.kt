package com.luc4n3x.levyra.viewmodel

import com.luc4n3x.levyra.data.PlaybackSingleFlight
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class QueuePrefetchSlotTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val slot = QueuePrefetchSlot()

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun `two quick skips join the lookups that were already running`() = runBlocking {
        val lookups = PlaybackSingleFlight<String, String>(scope)
        val network = CompletableDeferred<Unit>()
        val started = AtomicInteger(0)
        val bothStarted = CompletableDeferred<Unit>()
        suspend fun lookup(id: String) = lookups.run(id) {
            if (started.incrementAndGet() == 2) bothStarted.complete(Unit)
            network.await()
            "video-$id"
        }
        slot.launchIn(scope) { preparing ->
            preparing.set(setOf("b", "c"))
            launch { lookup("b") }
            launch { lookup("c") }
        }
        withTimeout(5_000L) { bothStarted.await() }

        slot.cancelUnlessPreparing("b")
        val skippedOver = async(start = CoroutineStart.UNDISPATCHED) { lookup("b") }
        skippedOver.cancel()
        slot.cancelUnlessPreparing("c")
        val selected = async(start = CoroutineStart.UNDISPATCHED) { lookup("c") }
        network.complete(Unit)

        assertEquals("video-c", withTimeout(5_000L) { selected.await() })
        assertEquals(2, started.get())
    }

    @Test
    fun `starting any other track drops the preparation`() = runBlocking {
        listOf("x", null).forEach { other ->
            val ready = CompletableDeferred<Unit>()
            val dropped = CompletableDeferred<Unit>()
            slot.launchIn(scope) { preparing ->
                preparing.set(setOf("b"))
                ready.complete(Unit)
                try {
                    awaitCancellation()
                } finally {
                    dropped.complete(Unit)
                }
            }
            withTimeout(5_000L) { ready.await() }

            slot.cancelUnlessPreparing(other)

            withTimeout(5_000L) { dropped.await() }
        }
    }
}

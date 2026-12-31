package com.luc4n3x.levyra.data

import android.content.Context
import android.content.SharedPreferences
import java.net.UnknownHostException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Answers
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class PlaybackResilienceEngineTest {
    private val preferences = mock(SharedPreferences::class.java, Answers.RETURNS_DEEP_STUBS)
    private val context = mock(Context::class.java).also {
        `when`(it.applicationContext).thenReturn(it)
        `when`(it.getSharedPreferences(anyString(), anyInt())).thenReturn(preferences)
    }

    @Test
    fun everyClientAttemptEndsWithItsOutcome() = runBlocking {
        val engine = PlaybackResilienceEngine(context)
        withContext(PlaybackAttribution("a", "DIRECT")) {
            runCatching {
                engine.traced<String>("IOS", "audio", { it }) { throw UnknownHostException("Unable to resolve host") }
            }
            withTimeoutOrNull(30L) { engine.traced<String>("ANDROID_VR", "audio", { it }) { awaitCancellation() } }
            launch(start = CoroutineStart.UNDISPATCHED) {
                engine.traced<String>("WEB", "audio", { it }) { awaitCancellation() }
            }.cancelAndJoin()
            engine.traced("VISIONOS", "audio", { it }) { "VISIONOS direct" }
        }

        val clients = clientAttempts(engine.recentEvents(), "a")
        assertEquals(
            listOf("IOS" to "Network", "ANDROID_VR" to "Timeout", "WEB" to "cancelled", "VISIONOS" to "success"),
            clients.map { it.profile to it.outcome }
        )
        assertTrue(clients.all { it.latencyMs >= 1L && it.strategy == "DIRECT" })
    }
}

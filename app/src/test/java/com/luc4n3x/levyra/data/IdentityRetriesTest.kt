package com.luc4n3x.levyra.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class IdentityRetriesTest {
    private val retries = IdentityRetries()
    private var attempts = 0

    @Test
    fun replacedTokenPlaysTheSameSongAgain() {
        assertEquals("stream", resolve { if (attempts == 1) throw refused() else "stream" })
        assertEquals(2, attempts)
    }

    @Test
    fun errorWithoutANewIdentityIsNotRetried() {
        assertThrows(YoutubePlayerRequestException::class.java) {
            resolve { throw YoutubePlayerRequestException(403, "HTTP 403") }
        }
        assertEquals(1, attempts)
    }

    @Test
    fun requestAfterARotationSharesTheTwoRetries() {
        assertThrows(YoutubePlayerRequestException::class.java) {
            resolve { throw if (attempts == 1) refused() else YoutubePlayerRequestException(403, "HTTP 403") }
        }
        assertEquals(2, attempts)

        assertThrows(YoutubePlayerRequestException::class.java) { resolve { throw refused() } }
        assertEquals(4, attempts)
    }

    private fun refused() = YoutubePlayerRequestException(null, "refused", tokenReplaced = true)

    private fun resolve(attempt: () -> String): String = runBlocking {
        retries.run({ it.tokenReplaced }) {
            attempts++
            attempt()
        }
    }
}

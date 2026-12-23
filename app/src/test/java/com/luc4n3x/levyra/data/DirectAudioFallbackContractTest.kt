package com.luc4n3x.levyra.data

import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectAudioFallbackContractTest {
    @Test
    fun playbackProbeIgnoresAttestationWhileOtherCallersKeepIt() {
        val resolver = readSource("data/PlaybackResolver.kt")

        assertTrue(resolver.contains("verifyDirectAudioUrlFast(url, identity = identity, trustAttestedGoogleVideo = false)"))
        assertTrue(resolver.contains("trustAttestedGoogleVideo: Boolean = true"))
    }

    private fun readSource(relativePath: String): String =
        Files.readString(sourceFile(relativePath)).replace("\r\n", "\n")

    private fun sourceFile(relativePath: String): Path {
        return sequenceOf(
            Path.of("app/src/main/java/com/luc4n3x/levyra/$relativePath"),
            Path.of("src/main/java/com/luc4n3x/levyra/$relativePath")
        ).firstOrNull(Files::exists) ?: error("Source file not found: $relativePath")
    }
}

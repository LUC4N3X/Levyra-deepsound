package com.luc4n3x.levyra.data

import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackAudioStrategyContractTest {
    @Test
    fun `reel audio strategy cannot consume the muxed fallback`() {
        val resolver = readResolverSource()
        val policyDispatch = resolver
            .substringAfter("private suspend fun resolveAudioByCompatibilityPolicy")
            .substringBefore("private suspend fun resolveVideoByCompatibilityPolicy")
        val reelAudio = resolver
            .substringAfter("private suspend fun resolveAudioWithAndroidReel")
            .substringBefore("private suspend fun resolveVideoWithAndroidReel")
        val reelAudioCandidates = resolver
            .substringAfter("private fun androidReelAudioCandidates")
            .substringBefore("private suspend fun firstPlayableAndroidReelAudio")

        assertTrue(policyDispatch.contains("PlaybackAudioStrategy.REEL_AUDIO"))
        assertTrue(policyDispatch.contains("resolveAudioWithAndroidReel(track, audioQuality)"))
        assertTrue(policyDispatch.contains("PlaybackAudioStrategy.REEL_MUXED"))
        assertTrue(policyDispatch.contains("resolveVideoWithAndroidReel(track)"))
        assertTrue(reelAudioCandidates.contains("mime.startsWith(\"audio/\", true)"))
        assertFalse(reelAudioCandidates.contains("mime.startsWith(\"video/\", true)"))
        assertTrue(reelAudio.contains("stream solo audio riproducibile"))
    }

    @Test
    fun `strategies tried on a search result reach the resolution log`() {
        val candidate = readResolverSource()
            .substringAfter("private suspend fun resolveAudioCandidateByPolicy")
            .substringBefore("private suspend fun attemptAudioStrategy")

        assertTrue(candidate.contains("#\$candidateNumber:\${strategy.name}"))
        assertTrue(candidate.contains("PlaybackStrategyAttempt(outcome, elapsedMs(startedAt)"))
    }

    @Test
    fun `malformed persisted stream entries are removed during restore`() {
        val restore = readResolverSource()
            .substringAfter("private fun restoreCache()")
            .substringBefore("private fun store(")

        assertTrue(restore.contains("val json = parsePersistedCacheEntry(value)"))
        assertTrue(restore.contains("if (json == null)"))
        assertTrue(restore.contains("editor.remove(key)"))
    }

    private fun readResolverSource(): String = Files.readString(resolverSource()).replace("\r\n", "\n")

    private fun resolverSource(): Path = sequenceOf(
        Path.of("app/src/main/java/com/luc4n3x/levyra/data/PlaybackResolver.kt"),
        Path.of("src/main/java/com/luc4n3x/levyra/data/PlaybackResolver.kt")
    ).firstOrNull(Files::exists) ?: error("PlaybackResolver source not found")
}

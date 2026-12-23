package com.luc4n3x.levyra.data

import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectAudioFallbackContractTest {
    @Test
    fun directAudioValidatesRankedCandidatesBeforeAcceptingOne() {
        val resolver = readSource("data/PlaybackResolver.kt")
        val function = resolver.indexOf("private suspend fun resolveWithInnerTubeOnce")
        val candidates = resolver.indexOf("val audioCandidates = buildList", function)
        val loop = resolver.indexOf("for ((format, _, label) in audioCandidates)", candidates)
        val strictProbe = resolver.indexOf("probeClientAudio(url, clientIdentity", loop)
        val rejection = resolver.indexOf("isVideoMode).playable", strictProbe)
        val assignment = resolver.indexOf("bestAudioUrl = url", loop)

        assertTrue(function >= 0)
        assertTrue(candidates > function)
        assertTrue(loop > candidates)
        assertTrue(strictProbe > loop)
        assertTrue(rejection > strictProbe)
        assertTrue(assignment > rejection)
    }

    @Test
    fun strictCandidateProbeCoversAudioAndVideoPlaybackButNotOfflineExport() {
        val resolver = readSource("data/PlaybackResolver.kt")
        val function = resolver.indexOf("private suspend fun resolveWithInnerTubeOnce")
        val candidates = resolver.indexOf("val audioCandidates = buildList", function)
        val loop = resolver.indexOf("for ((format, _, label) in audioCandidates)", candidates)
        val assignment = resolver.indexOf("bestAudioUrl = url", loop)
        val candidateProbe = resolver.substring(loop, assignment)
        val normalizedProbe = candidateProbe.replace(Regex("\\s+"), " ")

        assertTrue(
            normalizedProbe.contains(
                "if (!preferMp4Audio && " +
                    "!probeClientAudio(url, clientIdentity, session.visitorData, isVideoMode).playable " +
                    ") { if (isVideoMode) break continue }"
            )
        )
        assertTrue(resolver.contains("verifyDirectAudioUrlFast(url, identity = identity, trustAttestedGoogleVideo = false)"))
        assertTrue(resolver.contains("trustAttestedGoogleVideo: Boolean = true"))
        assertTrue(resolver.contains("if (separateAudioConfirmed && !selection.candidate.muxed)"))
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

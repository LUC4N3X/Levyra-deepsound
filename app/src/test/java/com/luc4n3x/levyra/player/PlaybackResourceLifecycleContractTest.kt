package com.luc4n3x.levyra.player

import java.nio.file.Files
import java.nio.file.Path
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackResourceLifecycleContractTest {
    @Test
    fun `transition player excludes video renderers and has one release path`() {
        val service = readSource("player/PlaybackService.kt")
        val transitionStart = service.indexOf("private fun buildTransitionPlayer")
        val transitionEnd = service.indexOf("private suspend fun runCrossfadeRamp", transitionStart)
        val transition = service.substring(transitionStart, transitionEnd)
        val videoRendererOverride = transition
            .substringAfter("override fun buildVideoRenderers")
            .substringBefore("override fun buildAudioSink")

        assertTrue(transition.contains("override fun buildVideoRenderers"))
        assertTrue(Regex("""\)\s*=\s*Unit""").containsMatchIn(videoRendererOverride))
        assertFalse(videoRendererOverride.contains("super.buildVideoRenderers"))
        assertTrue(service.contains("private fun releaseTransitionPlayer"))
        assertTrue(service.contains("releaseTransitionPlayer(secondary)"))
        assertTrue(service.contains("releaseTransitionPlayer()"))
    }

    @Test
    fun `native heap sampling stays off main and recovery reuses the sample`() {
        val service = readSource("player/PlaybackService.kt")
        val recovery = service
            .substringAfter("private fun recyclePlaybackPipeline")
            .substringBefore("private fun cancelQueueTransition")

        assertTrue(
            service.contains(
                "withContext(Dispatchers.Default) { Debug.getNativeHeapAllocatedSize() }"
            )
        )
        assertTrue(service.contains("recyclePlaybackPipeline(player, threshold, nativeAllocatedBytes)"))
        assertFalse(recovery.contains("Debug.getNativeHeapAllocatedSize()"))
    }

    @Test
    fun `primary audio processors are owned by the service instance`() {
        val service = readSource("player/PlaybackService.kt")
        val viewModel = readPackageSources("viewmodel")

        assertTrue(service.contains("private val normalizationProcessor = NormalizationAudioProcessor()"))
        assertTrue(service.contains("private fun applyPremiumAudioSettingsInternal"))
        assertTrue(service.contains("private var pendingAudioSettings: LevyraAudioSettings? = null"))
        assertTrue(service.contains("activateServiceAndApplyPendingAudioSettings()"))
        assertFalse(viewModel.contains("PlaybackService.normalizationProcessor"))
    }

    @Test
    fun `service queue prefetch respects disabled preload setting`() {
        val service = readSource("player/PlaybackService.kt")
        val prepareStart = service.indexOf("private fun prepareQueueNextInternal")
        val prepareEnd = service.indexOf("private fun queuePairStillCurrent", prepareStart)
        val prepare = service.substring(prepareStart, prepareEnd)

        assertTrue(prepare.contains("if (!currentAudioSettings.preloadNextTrack) return false"))
    }

    @Test
    fun `motion gesture gate reads the local player not the cached session wrapper`() {
        val service = readSource("player/PlaybackService.kt")
        val sync = service
            .substringAfter("private fun syncMotionGestureContext")
            .substringBefore("private fun handleMotionFlipToPause")

        assertTrue(sync.contains("val playing = activePlayer?.isPlaying == true"))
        assertFalse(sync.contains("mediaSession"))
    }

    @Test
    fun `media button start reaches foreground unless the service already is`() {
        val service = readSource("player/PlaybackService.kt")
        val start = service
            .substringAfter("override fun onStartCommand")
            .substringBefore("super.onStartCommand(intent, flags, startId)")

        assertTrue(start.contains("intent?.action == Intent.ACTION_MEDIA_BUTTON && !inForeground"))
        assertTrue(start.contains("val inForeground = isRunningInForeground()"))
        assertFalse(start.contains("isPlaybackOngoing"))
        assertTrue(start.contains("MEDIA_BUTTON_START_NOTIFICATION_ID"))
        assertFalse(start.contains("DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID"))
        val foregroundCheck = service.substringAfter("fun isRunningInForeground()").substringBefore("private fun ")
        assertTrue(foregroundCheck.contains("getRunningServices"))
        assertTrue(foregroundCheck.contains("it.foreground"))
        assertFalse(foregroundCheck.contains("foregroundServiceType"))
    }

    private fun readSource(relativePath: String): String =
        Files.readString(sourceFile(relativePath)).replace("\r\n", "\n")

    private fun readPackageSources(relativeDir: String): String =
        Files.newDirectoryStream(sourceFile(relativeDir), "*.kt").use { files ->
            files.sorted().joinToString("\n") { Files.readString(it).replace("\r\n", "\n") }
        }

    private fun sourceFile(relativePath: String): Path = sequenceOf(
        Path.of("app/src/main/java/com/luc4n3x/levyra/$relativePath"),
        Path.of("src/main/java/com/luc4n3x/levyra/$relativePath")
    ).firstOrNull(Files::exists) ?: error("Source file not found: $relativePath")
}
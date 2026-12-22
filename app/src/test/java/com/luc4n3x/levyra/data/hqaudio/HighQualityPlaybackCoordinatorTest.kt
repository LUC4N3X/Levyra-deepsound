package com.luc4n3x.levyra.data.hqaudio

import com.luc4n3x.levyra.data.PlaybackBlockedException
import com.luc4n3x.levyra.domain.HighQualityAudioMode
import com.luc4n3x.levyra.domain.PlaybackStreamProvenance
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.player.LevyraPlaybackCacheKey
import com.luc4n3x.levyra.player.allowsPlaybackDiskCache
import com.luc4n3x.levyra.player.queue.queueStoredCopy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class HighQualityPlaybackCoordinatorTest {
    @Test
    fun catalogCleanRatingIsKnownWhileUnmarkedYoutubeRatingRemainsUnknown() {
        val coordinator = coordinator(exactProvider())
        val clean = playbackTrack().copy(explicit = false, metadataProvider = "spotify")
        assertEquals(false, coordinator.queryFor(clean, false, "Auto")!!.explicit)
        assertNull(coordinator.queryFor(clean.copy(metadataProvider = "youtube"), false, "Auto")!!.explicit)
        assertEquals(true, coordinator.queryFor(clean.copy(explicit = true), false, "Auto")!!.explicit)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val provenance = { PlaybackStreamProvenance(networkRoute = "streaming-direct") }

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun coordinator(
        provider: FakeHighQualityProvider,
        mode: HighQualityAudioMode = HighQualityAudioMode.AUTOMATIC
    ) = HighQualityPlaybackCoordinator(
        HighQualityAudioResolver(provider, HighQualityMappingStore(InMemoryMappingStorage()), scope)
    ).apply { this.mode = mode }

    private fun exactProvider(
        tier: AudioQualityTier = AudioQualityTier.KBPS_320,
        estimatedKbps: Int = tier.kbps
    ) = FakeHighQualityProvider(
        searchOutcome = { ProviderSearchOutcome.Found(listOf(candidate())) },
        lookupOutcome = { ProviderLookupOutcome.Found(candidate()) },
        streamOutcome = { ProviderStreamOutcome.Resolved(resolvedStream(it, tier, estimatedKbps = estimatedKbps)) }
    )

    private fun upgradeDecision(tier: AudioQualityTier, estimatedKbps: Int, normalKbps: Int): Track {
        val normal = normalTrack(averageBitrate = normalKbps * 1_000)
        return coordinator(exactProvider(tier, estimatedKbps)).play(normal = { normal })
    }

    private fun HighQualityPlaybackCoordinator.play(
        requested: Track = playbackTrack(),
        normal: suspend () -> Track = { normalTrack() }
    ): Track = runBlocking {
        val query = queryFor(requested, isVideoMode = false, audioQuality = "Auto") ?: error("not eligible")
        resolve(requested, query, provenance, normal)
    }

    @Test
    fun downloadResolutionReturnsOnlyVerifiedLosslessAndHonorsTheSelectedMode() = runBlocking {
        val flac = exactProvider().apply {
            streamOutcome = { ProviderStreamOutcome.Resolved(resolvedStream(it).copy(
                tier = AudioQualityTier.LOSSLESS, mimeType = "audio/flac", codec = "flac", container = "flac",
                bitDepth = 16, sampleRateHz = 44_100
            )) }
        }
        val coordinator = coordinator(flac, HighQualityAudioMode.PREFER_LOSSLESS)
        val result = coordinator.resolveLosslessDownload(playbackTrack(), "Auto", provenance)!!
        assertEquals("audio/flac", result.playbackManifest!!.streams.single { it.selected }.mimeType)
        assertEquals(44_100, result.playbackManifest!!.streams.single { it.selected }.sampleRate)

        assertNotNull(coordinator.resolveLosslessDownload(result.copy(streamUrl = ""), "Auto", provenance))
        coordinator.mode = HighQualityAudioMode.PREFER_320
        assertNull(coordinator.resolveLosslessDownload(playbackTrack(), "Auto", provenance))
    }

    @Test
    fun youtubeOnlyModeRescuesAFailedNormalStreamFromAlternativeProviders() = runBlocking {
        val youtubeOnly = coordinator(exactProvider(), HighQualityAudioMode.OFF)
        assertNull(youtubeOnly.queryFor(playbackTrack(), false, "Auto"))
        assertTrue(youtubeOnly.canRescueUnavailableNormal(playbackTrack(), false, "Auto"))
        assertFalse(youtubeOnly.canRescueUnavailableNormal(playbackTrack(), true, "Auto"))
        assertFalse(youtubeOnly.canRescueUnavailableNormal(playbackTrack(), false, "Low"))

        val rescued = youtubeOnly.rescueUnavailableNormal(playbackTrack(), false, "Auto", provenance)!!
        assertTrue(rescued.streamUrl.isNotBlank())
        assertNotNull(rescued.playbackManifest!!.alternativeSource)

        val alternativeFirst = coordinator(exactProvider(), HighQualityAudioMode.PREFER_320)
        assertFalse(alternativeFirst.canRescueUnavailableNormal(playbackTrack(), false, "Auto"))
        assertNull(alternativeFirst.rescueUnavailableNormal(playbackTrack(), false, "Auto", provenance))
    }

    @Test
    fun rescueIgnoresAMissRememberedByTheLossyOnlyLookup() = runBlocking {
        var catalogued = false
        val provider = exactProvider().apply {
            searchOutcome = { ProviderSearchOutcome.Found(if (catalogued) listOf(candidate()) else emptyList()) }
            lookupOutcome = { if (catalogued) ProviderLookupOutcome.Found(candidate()) else ProviderLookupOutcome.Missing }
        }
        val coordinator = coordinator(provider, HighQualityAudioMode.PREFER_320)
        val normal = normalTrack()
        assertNull(coordinator.play(normal = { normal }).playbackManifest?.alternativeSource)

        catalogued = true
        coordinator.mode = HighQualityAudioMode.OFF
        assertNotNull(coordinator.rescueUnavailableNormal(playbackTrack(), false, "Auto", provenance))
    }

    @Test
    fun streamOnlyRightsPlayButNeverBecomeAHighBitrateDownload() = runBlocking {
        val streamOnly = exactProvider().apply {
            searchOutcome = { ProviderSearchOutcome.Found(listOf(candidate().copy(offlineAllowed = false))) }
            lookupOutcome = { ProviderLookupOutcome.Found(candidate().copy(offlineAllowed = false)) }
        }
        val played = coordinator(streamOnly).play()
        assertFalse(played.playbackManifest!!.alternativeSource!!.offlineAllowed)
        assertFalse(played.allowsPlaybackDiskCache())
        assertTrue(coordinator(exactProvider()).play().allowsPlaybackDiskCache())
        assertNull(coordinator(streamOnly).resolveLossyDownload(playbackTrack(), "High", provenance))
        assertNotNull(coordinator(exactProvider()).resolveLossyDownload(playbackTrack(), "High", provenance))
    }

    @Test
    fun downloadKeepsTheOfflineCopyWhenPlaybackPrefersAStreamOnlyRelease() = runBlocking {
        val streamOnly = candidate(id = "stream-only").copy(offlineAllowed = false)
        val offline = candidate(id = "offline", album = "After Hours (Deluxe)")
        val provider = exactProvider().apply {
            pageOutcome = { _, _ -> ProviderSearchOutcome.Found(listOf(streamOnly, offline)) }
            lookupOutcome = { id -> ProviderLookupOutcome.Found(if (id == streamOnly.providerTrackId) streamOnly else offline) }
        }
        val coordinator = coordinator(provider)
        assertEquals("stream-only", coordinator.play().playbackManifest!!.alternativeSource!!.providerTrackId)
        val download = coordinator.resolveLossyDownload(playbackTrack(), "High", provenance)!!
        assertEquals("offline", download.playbackManifest!!.alternativeSource!!.providerTrackId)
    }

    @Test
    fun downloadResolutionRejectsLossyFallbackAndDataSaver() = runBlocking {
        val coordinator = coordinator(exactProvider(), HighQualityAudioMode.PREFER_LOSSLESS)
        assertNull(coordinator.resolveLosslessDownload(playbackTrack(), "Auto", provenance))
        assertNull(coordinator.resolveLosslessDownload(playbackTrack(), "Low", provenance))
    }

    @Test
    fun tidalManifestDoesNotMakeLosslessDownloadLookLikeALocalTrack() = runBlocking {
        val flac = exactProvider().apply {
            streamOutcome = { ProviderStreamOutcome.Resolved(resolvedStream(it).copy(
                tier = AudioQualityTier.LOSSLESS, mimeType = "audio/flac", codec = "flac", container = "flac"
            )) }
        }
        val coordinator = coordinator(flac, HighQualityAudioMode.PREFER_LOSSLESS)
        val resolved = coordinator.resolveLosslessDownload(playbackTrack(), "Auto", provenance)!!
        val tidal = resolved.copy(
            streamUrl = "file:///cache/tidal-manifests/test.mpd",
            playbackManifest = resolved.playbackManifest!!.copy(
                alternativeSource = resolved.playbackManifest!!.alternativeSource!!.copy(providerId = "tidal")
            )
        )
        assertNotNull(coordinator.resolveLosslessDownload(tidal, "Auto", provenance))
    }

    @Test
    fun verifiedJioSaavnStreamStartsWithoutWaitingForYoutube() {
        var youtubeRequested = false
        val result = coordinator(exactProvider()).play {
            youtubeRequested = true
            normalTrack()
        }
        assertFalse(youtubeRequested)
        assertEquals(320, result.playbackManifest?.alternativeSource?.bitrateKbps)
    }

    @Test
    fun slowProviderStartsYoutubeAfterTheHeadStartAndStillWinsWithinGrace() {
        val youtubeStarted = CompletableDeferred<Unit>()
        var providerSawYoutubeStart = false
        val provider = exactProvider().apply {
            streamOutcome = {
                providerSawYoutubeStart = withTimeoutOrNull(1_100L) { youtubeStarted.await() } != null
                ProviderStreamOutcome.Resolved(resolvedStream(it))
            }
        }
        val result = coordinator(provider).play {
            youtubeStarted.complete(Unit)
            normalTrack()
        }

        assertTrue(providerSawYoutubeStart)
        assertEquals("jiosaavn", result.playbackManifest?.alternativeSource?.providerId)
    }

    @Test
    fun providerReadyAfterGraceDoesNotWaitForASlowYoutubeLookup() {
        val provider = exactProvider().apply {
            streamOutcome = {
                delay(1_500L)
                ProviderStreamOutcome.Resolved(resolvedStream(it))
            }
        }
        val startedAt = System.nanoTime()
        val result = coordinator(provider).play {
            delay(4_000L)
            normalTrack()
        }
        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L

        assertEquals("jiosaavn", result.playbackManifest?.alternativeSource?.providerId)
        assertTrue("took $elapsedMs ms", elapsedMs < 3_000L)
    }

    @Test
    fun blockingYoutubeLookupDoesNotHoldBackAReadyProviderStream() {
        val provider = exactProvider().apply {
            streamOutcome = {
                delay(600L)
                ProviderStreamOutcome.Resolved(resolvedStream(it))
            }
        }
        val startedAt = System.nanoTime()
        val result = coordinator(provider).play {
            withContext(Dispatchers.IO) { Thread.sleep(4_000L) }
            normalTrack()
        }
        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L

        assertEquals("jiosaavn", result.playbackManifest?.alternativeSource?.providerId)
        assertTrue("took $elapsedMs ms", elapsedMs < 3_000L)
    }

    @Test
    fun readyAlternativeDoesNotWaitForAStalledNormalResolverInLosslessMode() = runBlocking {
        val provider = exactProvider().apply {
            streamOutcome = {
                delay(1_500L)
                ProviderStreamOutcome.Resolved(resolvedStream(it))
            }
        }
        val coordinator = coordinator(provider, HighQualityAudioMode.PREFER_LOSSLESS)
        val requested = playbackTrack()
        val query = coordinator.queryFor(requested, false, "Auto")!!
        val normalCancelled = CompletableDeferred<Unit>()

        val result = withTimeout(4_000L) {
            coordinator.resolve(requested, query, provenance) {
                try {
                    awaitCancellation()
                } finally {
                    normalCancelled.complete(Unit)
                }
            }
        }

        assertEquals("jiosaavn", result.playbackManifest?.alternativeSource?.providerId)
        assertTrue(withTimeoutOrNull(1_000L) { normalCancelled.await() } != null)
    }

    @Test
    fun losslessCanUpgradeATrackPreviouslyResolvedTo320() {
        val cached320 = coordinator(exactProvider(), HighQualityAudioMode.PREFER_320).play()
        val provider = exactProvider().apply {
            streamOutcome = { ProviderStreamOutcome.Resolved(resolvedStream(it).copy(
                tier = AudioQualityTier.LOSSLESS, mimeType = "audio/flac", container = "flac", codec = "flac",
                estimatedKbps = 250, bitDepth = 16, sampleRateHz = 44_100
            )) }
        }

        val upgraded = coordinator(provider, HighQualityAudioMode.PREFER_LOSSLESS).play(cached320) { cached320 }

        assertEquals("audio/flac", upgraded.playbackManifest?.streams?.single()?.mimeType)
    }

    @Test
    fun lowerTierProviderDoesNotReplaceAHigherQualityNormalStream() {
        val normal = normalTrack(averageBitrate = 256_000)
        val result = coordinator(exactProvider(AudioQualityTier.KBPS_160, estimatedKbps = 192)).play { normal }

        assertSame(normal, result)
    }

    @Test
    fun providerMissFinishesBeforeYoutubeFallbackStarts() {
        val provider = FakeHighQualityProvider()
        val normal = normalTrack()
        val result = coordinator(provider).play {
            assertFalse(provider.searches.isEmpty())
            normal
        }
        assertSame(normal, result)
    }

    @Test
    fun importedPlaylistTracksCanUseTheVerifiedJioSaavnStream() {
        val requested = playbackTrack().copy(source = "Imported playlist", streamUrl = "")
        val result = coordinator(exactProvider()).play(requested)
        assertEquals("https://aac.saavncdn.com/820/pW-kkdqr_320.mp4", result.streamUrl)
        assertEquals(requested.id, result.id)
        assertEquals(requested.videoUrl, result.videoUrl)
        assertEquals(320, result.playbackManifest?.alternativeSource?.bitrateKbps)
    }

    @Test
    fun verifiedAlternativeKeepsTheOriginalTrackIdentity() {
        val requested = playbackTrack()
        val result = coordinator(exactProvider()).play(requested)
        assertEquals("https://aac.saavncdn.com/820/pW-kkdqr_320.mp4", result.streamUrl)
        assertEquals(requested.id, result.id)
        assertEquals(requested.title, result.title)
        assertEquals(requested.artist, result.artist)
        assertEquals(requested.album, result.album)
        assertEquals(requested.thumbnailUrl, result.thumbnailUrl)
        assertEquals(requested.largeThumbnailUrl, result.largeThumbnailUrl)
        assertEquals(requested.videoUrl, result.videoUrl)
        assertEquals(requested.durationMs, result.durationMs)
        val manifest = requireNotNull(result.playbackManifest)
        assertEquals(YOUTUBE_ID, manifest.sourceVideoId)
        assertEquals(320, manifest.alternativeSource?.bitrateKbps)
        assertEquals("pW-kkdqr", manifest.alternativeSource?.providerTrackId)
        assertTrue(manifest.isFresh())
        assertTrue(result.source.startsWith(HighQualityPlaybackCoordinator.SOURCE_LABEL))
        assertEquals("", result.videoStreamUrl)
        assertNull(result.youtubeLoudnessDb)
    }

    @Test
    fun alternativeUsesItsOwnMediaCacheNamespace() {
        val result = coordinator(exactProvider()).play()
        val alternativeKey = LevyraPlaybackCacheKey.stream(result)
        assertTrue(alternativeKey.contains(":stream-v2:alt-"))
        assertNotEquals(LevyraPlaybackCacheKey.stream(normalTrack()), alternativeKey)
    }

    @Test
    fun providerFailureKeepsNormalSource() {
        val provider = FakeHighQualityProvider(searchOutcome = { ProviderSearchOutcome.Failed(ProviderFailure.NETWORK) })
        val normal = normalTrack()
        val result = coordinator(provider).play(normal = { normal })
        assertSame(normal, result)
    }

    @Test
    fun upgradeDecisionUsesTheMeasuredBitrateAgainstTheNormalStream() {
        val cases = listOf(
            Triple(AudioQualityTier.KBPS_160, 248, 160) to true,
            Triple(AudioQualityTier.KBPS_160, 192, 160) to true,
            Triple(AudioQualityTier.KBPS_160, 175, 160) to false,
            Triple(AudioQualityTier.KBPS_160, 160, 128) to true,
            Triple(AudioQualityTier.KBPS_160, 160, 160) to false,
            Triple(AudioQualityTier.KBPS_96, 96, 160) to false,
            Triple(AudioQualityTier.KBPS_320, 321, 160) to true
        )
        cases.forEach { (case, upgraded) ->
            val (tier, estimated, normal) = case
            val result = upgradeDecision(tier, estimated, normal)
            assertEquals("$case", upgraded, result.playbackManifest?.alternativeSource != null)
        }
    }

    @Test
    fun streamMeasuredBetweenTiersIsReportedWithItsRealBitrate() {
        val result = upgradeDecision(AudioQualityTier.KBPS_160, 248, 160)
        val manifest = requireNotNull(result.playbackManifest)
        val descriptor = manifest.streams.single()
        assertEquals(248, manifest.alternativeSource?.bitrateKbps)
        assertEquals("~248 kbps", descriptor.qualityLabel)
        assertEquals(248_000, descriptor.bitrate)
        assertEquals(248_000, descriptor.averageBitrate)
        assertTrue(result.source.endsWith("~248 kbps"))
        assertFalse(result.source.contains("320"))
    }

    @Test
    fun verified320KeepsItsNominalLabelAndMeasuredAverage() {
        val result = upgradeDecision(AudioQualityTier.KBPS_320, 322, 160)
        val descriptor = requireNotNull(result.playbackManifest).streams.single()
        assertEquals(320, result.playbackManifest?.alternativeSource?.bitrateKbps)
        assertEquals("320 kbps", descriptor.qualityLabel)
        assertEquals(320_000, descriptor.bitrate)
        assertEquals(322_000, descriptor.averageBitrate)
    }

    @Test
    fun genuine160IsUsedWhenNormalStreamIsLower() {
        val result = coordinator(exactProvider(AudioQualityTier.KBPS_160)).play(normal = { normalTrack(averageBitrate = 128_000) })
        assertEquals(160, result.playbackManifest?.alternativeSource?.bitrateKbps)
    }

    @Test
    fun alternativeCoversNormalResolutionFailure() {
        val result = coordinator(exactProvider()).play(normal = { throw PlaybackBlockedException("Stream non disponibile") })
        assertEquals(320, result.playbackManifest?.alternativeSource?.bitrateKbps)
    }

    @Test
    fun normalFailureIsRethrownWhenNoAlternativeExists() {
        val provider = FakeHighQualityProvider()
        try {
            coordinator(provider).play(normal = { throw PlaybackBlockedException("Stream non disponibile") })
            fail("expected normal failure")
        } catch (error: PlaybackBlockedException) {
            assertEquals("Stream non disponibile", error.message)
        }
    }

    @Test
    fun ineligibleRequestsNeverQueryProvider() {
        val coordinator = coordinator(exactProvider())
        val track = playbackTrack()
        assertNull(coordinator.queryFor(track, isVideoMode = true, audioQuality = "Auto"))
        assertNull(coordinator.queryFor(track, isVideoMode = false, audioQuality = "Low"))
        assertNull(coordinator.queryFor(track.copy(source = "Offline"), isVideoMode = false, audioQuality = "Auto"))
        assertNull(coordinator.queryFor(track.copy(streamUrl = "content://media/1"), isVideoMode = false, audioQuality = "Auto"))
        assertNull(coordinator.queryFor(track.copy(artist = " "), isVideoMode = false, audioQuality = "Auto"))
        coordinator.mode = HighQualityAudioMode.OFF
        assertNull(coordinator.queryFor(track, isVideoMode = false, audioQuality = "High"))
    }

    @Test
    fun onlyMusicVideoTitlesAreReducedToTheirRecording() {
        val coordinator = coordinator(exactProvider())
        val audio = playbackTrack().copy(title = "Tum Hi Ho - Aashiqui", artist = "Arijit Singh", videoType = "MUSIC_VIDEO_TYPE_ATV")
        val untyped = audio.copy(videoType = "")
        val video = audio.copy(title = "NovaFeel - Dark Paradise (Official Video)", artist = "NovaFeel Channel", videoType = "MUSIC_VIDEO_TYPE_OMV")

        assertEquals("Tum Hi Ho - Aashiqui", coordinator.queryFor(audio, false, "Auto")?.title)
        assertEquals("Tum Hi Ho - Aashiqui", coordinator.queryFor(untyped, false, "Auto")?.title)
        val videoQuery = coordinator.queryFor(video, false, "Auto")
        assertEquals("Dark Paradise", videoQuery?.title)
        assertEquals("NovaFeel", videoQuery?.artist)
    }

    @Test
    fun unknownDurationSearchesOnlyAfterTheNormalStreamVerifiesIt() {
        val provider = exactProvider()
        val requested = playbackTrack().copy(durationMs = 0L)
        val result = coordinator(provider, HighQualityAudioMode.PREFER_320).play(requested) {
            assertTrue(provider.searches.isEmpty())
            normalTrack()
        }
        assertEquals(320, result.playbackManifest?.alternativeSource?.bitrateKbps)
        assertEquals(requested.id, result.id)
        assertFalse(provider.searches.isEmpty())
    }

    @Test
    fun unknownDurationWithoutVerifiedDurationKeepsNormalSourceWithoutSearching() {
        val provider = exactProvider()
        val normal = normalTrack().copy(durationMs = 0L)
        val result = coordinator(provider).play(playbackTrack().copy(durationMs = 0L)) { normal }
        assertSame(normal, result)
        assertTrue(provider.searches.isEmpty())
    }

    @Test
    fun explicitFlagIsOnlyTrustedWhenSet() {
        val coordinator = coordinator(exactProvider())
        assertNull(coordinator.queryFor(playbackTrack(), false, "Auto")?.explicit)
        assertEquals(true, coordinator.queryFor(playbackTrack().copy(explicit = true), false, "Auto")?.explicit)
    }

    @Test
    fun cachedUpgradeServesVerifiedStreamUntilDisabled() {
        val coordinator = coordinator(exactProvider())
        coordinator.play()
        val cached = coordinator.cachedUpgrade(playbackTrack(), normalTrack(), false, "Auto", provenance)
        assertEquals(320, cached?.playbackManifest?.alternativeSource?.bitrateKbps)
        coordinator.mode = HighQualityAudioMode.OFF
        assertNull(coordinator.cachedUpgrade(playbackTrack(), normalTrack(), false, "Auto", provenance))
    }

    @Test
    fun playerFailureReturnsToNormalSource() {
        val coordinator = coordinator(exactProvider())
        val alternative = coordinator.play()
        assertTrue(coordinator.handlesFailure(alternative))
        coordinator.reportFailure(alternative, "HTTP 403")
        assertNull(coordinator.cachedUpgrade(playbackTrack(), normalTrack(), false, "Auto", provenance))
        val normal = normalTrack()
        assertSame(normal, coordinator.play(normal = { normal }))
    }

    @Test
    fun alreadyUpgradedTrackDoesNotStartAnotherProviderLookup() {
        val provider = exactProvider()
        val coordinator = coordinator(provider)
        val alternative = coordinator.play()
        val searchesBefore = provider.searches.size
        assertNull(coordinator.queryFor(alternative, isVideoMode = false, audioQuality = "Auto"))
        assertEquals(searchesBefore, provider.searches.size)
    }

    @Test
    fun cachedNormalStreamWaitsForAFirstHighQualityLookup() {
        val coordinator = coordinator(exactProvider())
        val requested = playbackTrack()
        assertTrue(coordinator.awaitsUpgrade(requested, normalTrack(), isVideoMode = false, audioQuality = "Auto"))
        coordinator.play(requested)
        assertTrue(!coordinator.awaitsUpgrade(requested, normalTrack(), isVideoMode = false, audioQuality = "Auto"))
        assertNotNull(coordinator.cachedUpgrade(requested, normalTrack(), isVideoMode = false, audioQuality = "Auto", provenance = provenance))
    }

    @Test
    fun videoModeAndDataSaverNeverWaitForAnUpgrade() {
        val coordinator = coordinator(exactProvider())
        val requested = playbackTrack()
        assertTrue(!coordinator.awaitsUpgrade(requested, normalTrack(), isVideoMode = true, audioQuality = "Auto"))
        assertTrue(!coordinator.awaitsUpgrade(requested, normalTrack(), isVideoMode = false, audioQuality = "Low"))
    }

    private var clockOffsetMs = 0L
    private val shiftedClock = { System.currentTimeMillis() + clockOffsetMs }

    private fun flacProvider(outcome: suspend (AlternativeTrackCandidate) -> ProviderStreamOutcome = ::resolvedFlac) =
        FakeHighQualityProvider(
            searchOutcome = { ProviderSearchOutcome.Found(listOf(candidate(id = "flac-1").copy(providerId = "kuwo"))) },
            streamOutcome = outcome,
            id = "kuwo",
            displayName = "Kuwo",
            lossless = true,
            supportsLookup = false
        )

    private fun resolvedFlac(candidate: AlternativeTrackCandidate) = ProviderStreamOutcome.Resolved(
        resolvedStream(candidate, expiresAtMs = shiftedClock() + 1_800_000L).copy(
            tier = AudioQualityTier.LOSSLESS, mimeType = "audio/flac", container = "flac", codec = "flac",
            bitDepth = 16, sampleRateHz = 44_100
        )
    )

    private fun losslessCoordinator(vararg providers: FakeHighQualityProvider) = HighQualityPlaybackCoordinator(
        HighQualityAudioResolver(
            providers.toList(), HighQualityMappingStore(InMemoryMappingStorage()), scope, clock = shiftedClock
        ),
        shiftedClock
    ).apply { mode = HighQualityAudioMode.PREFER_LOSSLESS }

    @Test
    fun replayFromTheQueueStaysLosslessWhenTheStoredCopyKeepsItsOldManifest() {
        val coordinator = losslessCoordinator(flacProvider(), exactProvider())
        val queued = coordinator.play().queueStoredCopy()
        assertEquals("", queued.streamUrl)
        assertNotNull(queued.playbackManifest)

        val cached = coordinator.cachedUpgrade(queued, null, false, "High", provenance)
        assertEquals("kuwo", cached?.playbackManifest?.alternativeSource?.providerId)

        clockOffsetMs = 3_600_000L
        val replayed = coordinator.play(queued)
        assertEquals("audio/flac", replayed.playbackManifest?.streams?.single()?.mimeType)
    }

    @Test
    fun expiredLosslessStreamIsLookedUpAgain() {
        val coordinator = losslessCoordinator(flacProvider())
        val played = coordinator.play()
        assertNull(coordinator.queryFor(played, isVideoMode = false, audioQuality = "High"))
        clockOffsetMs = 3_600_000L
        assertNotNull(coordinator.queryFor(played, isVideoMode = false, audioQuality = "High"))
        assertTrue(coordinator.awaitsUpgrade(played, played, isVideoMode = false, audioQuality = "High"))
    }

    @Test
    fun onlyAFreshStreamFailureQuarantinesTheLosslessSource() {
        val coordinator = losslessCoordinator(flacProvider(), exactProvider())
        val expired = coordinator.play()
        clockOffsetMs = 3_600_000L
        coordinator.reportFailure(expired, "HTTP 403")
        val renewed = coordinator.play()
        assertEquals("kuwo", renewed.playbackManifest?.alternativeSource?.providerId)

        coordinator.reportFailure(renewed, "HTTP 403")
        assertEquals("jiosaavn", coordinator.play().playbackManifest?.alternativeSource?.providerId)
    }

    @Test
    fun replayingACached320FallbackLooksForLosslessAgain() = runBlocking {
        var losslessOnline = false
        val flac = flacProvider { if (losslessOnline) resolvedFlac(it) else ProviderStreamOutcome.Failed(ProviderFailure.NETWORK) }
        val coordinator = losslessCoordinator(flac, exactProvider())
        assertEquals("jiosaavn", coordinator.play().playbackManifest?.alternativeSource?.providerId)

        losslessOnline = true
        clockOffsetMs = HighQualityAudioResolver.LOSSLESS_FALLBACK_RETRY_MS + 1_000L
        fun replay() = coordinator.cachedUpgrade(playbackTrack(), null, false, "High", provenance)
            ?.playbackManifest?.alternativeSource?.providerId
        assertEquals("jiosaavn", replay())
        withTimeout(5_000L) { while (replay() != "kuwo") delay(20L) }
    }
}

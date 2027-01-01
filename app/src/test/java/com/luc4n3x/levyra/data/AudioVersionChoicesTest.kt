package com.luc4n3x.levyra.data

import com.luc4n3x.levyra.data.locallibrary.withoutPreferredLocalStream
import com.luc4n3x.levyra.domain.DownloadQualityUnavailableException
import com.luc4n3x.levyra.domain.ResolvedPlaybackManifest
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.feature.radio.MemoryRadioPreferences
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AudioVersionChoicesTest {
    private var now = 1_000L
    private val preferences = MemoryRadioPreferences()

    @Before
    fun openStore() = AudioVersionChoices.use(VideoSourceChoiceStore(preferences, clock = { now }))

    @After
    fun closeStore() = AudioVersionChoices.use(null)

    @Test
    fun withoutAChoiceEveryKeyStaysAsItWasBefore() {
        val track = track()
        val opened = keysOf(track)
        AudioVersionChoices.use(null)

        assertEquals(keysOf(track), opened)
        assertEquals(OFFICIAL, PlaybackSourceIdentity.sourceVideoId(track))
        assertTrue(AudioVersionChoices.allowsStream(track.streaming(OFFICIAL)))
    }

    @Test
    fun aChoiceMovesPlaybackAndCacheKeysButNotTheCatalogIdentity() {
        val before = keysOf(track())
        AudioVersionChoices.choose(track(), OLDER)

        assertEquals(OLDER, PlaybackSourceIdentity.sourceVideoId(track()))
        assertEquals(OFFICIAL, PlaybackSourceIdentity.catalogVideoId(track()))
        keysOf(track()).zip(before).forEach { (chosen, official) -> assertNotEquals(official, chosen) }
    }

    @Test
    fun aChoiceSurvivesARestartAndReachesOtherCopiesOfTheSong() {
        AudioVersionChoices.choose(track(), OLDER)
        AudioVersionChoices.use(VideoSourceChoiceStore(preferences))

        val fromPlaylist = track(id = "playlist-row").copy(videoUrl = "https://music.youtube.com/watch?v=$OFFICIAL")
        assertEquals(OLDER, AudioVersionChoices.chosenVideoId(fromPlaylist))
        assertNull(AudioVersionChoices.chosenVideoId(track(id = "otherSong01")))
    }

    @Test
    fun pickingTheOfficialUploadForgetsTheChoice() {
        val before = keysOf(track())
        AudioVersionChoices.choose(track(), OLDER)
        AudioVersionChoices.choose(track(), OFFICIAL)

        assertNull(AudioVersionChoices.chosenVideoId(track()))
        assertEquals(before, keysOf(track()))
        assertFalse(AudioVersionChoices.allowsStream(track().streaming(OLDER)))
        assertTrue(AudioVersionChoices.allowsStream(track().streaming(OFFICIAL)))
    }

    @Test
    fun goingBackToTheOfficialUploadRejectsOlderFallbacksAfterARestart() {
        val fallback = track().streaming(OLDER)
        assertTrue(AudioVersionChoices.allowsStream(fallback))
        AudioVersionChoices.choose(track(), OLDER)
        now = 2_000L
        AudioVersionChoices.choose(track(), OFFICIAL)
        openStore()

        val resolvedAt = { at: Long -> fallback.copy(playbackManifest = fallback.playbackManifest?.copy(resolvedAtMs = at)) }
        assertFalse(AudioVersionChoices.allowsStream(resolvedAt(500L)))
        assertFalse(AudioVersionChoices.allowsStream(resolvedAt(2_000L)))
        assertTrue(AudioVersionChoices.allowsStream(resolvedAt(2_001L)))
        assertTrue(AudioVersionChoices.allowsStream(track().streaming(OFFICIAL)))
    }

    @Test
    fun anEditorialSongThatBecomesItsFallbackFollowsTheChoiceOfThatUpload() {
        val editorial = track().copy(source = "Levyra Editorial Discovery")
        AudioVersionChoices.choose(track(id = OLDER), "thirdCopy01")

        val request = fallbackRequest(editorial, track(id = OLDER))
        val played = PlaybackSourceIdentity.sourceVideoId(request)
        val rebased = rebaseEditorialFallbackSource(editorial, request.streaming(played)).streaming(played)

        assertEquals("thirdCopy01", played)
        assertEquals(OLDER, PlaybackSourceIdentity.catalogVideoId(rebased))
        assertEquals(played, PlaybackSourceIdentity.sourceVideoId(rebased))
        assertTrue(AudioVersionChoices.allowsStream(rebased))
    }

    @Test
    fun aStoredStreamOfUnknownOriginIsReusedOnlyForUnchangedSongs() {
        val stored = track().copy(streamUrl = "https://audio.example/stored", playbackManifest = null)
        assertTrue(AudioVersionChoices.allowsStream(stored))

        AudioVersionChoices.choose(track(), OLDER)
        AudioVersionChoices.choose(track(), OFFICIAL)
        openStore()
        assertFalse(AudioVersionChoices.allowsStream(stored))
    }

    @Test
    fun aMissingUploadReturnsToTheOfficialOneUntilItIsPickedAgain() {
        AudioVersionChoices.choose(track(), OLDER)
        AudioVersionChoices.markUnavailable(OLDER)
        assertEquals(OFFICIAL, PlaybackSourceIdentity.sourceVideoId(track()))

        AudioVersionChoices.choose(track(), OLDER)
        assertEquals(OLDER, PlaybackSourceIdentity.sourceVideoId(track()))
    }

    @Test
    fun theOfficialUploadCanBePickedWhileTheOtherOneIsMissing() {
        AudioVersionChoices.choose(track(), OLDER)
        AudioVersionChoices.markUnavailable(OLDER)
        assertEquals(OLDER, AudioVersionChoices.savedVideoId(track()))

        AudioVersionChoices.choose(track(), OFFICIAL)
        AudioVersionChoices.use(VideoSourceChoiceStore(preferences))
        assertEquals(OFFICIAL, AudioVersionChoices.savedVideoId(track()))
        assertEquals(OFFICIAL, PlaybackSourceIdentity.sourceVideoId(track()))
    }

    @Test
    fun anOutageKeepsTheChosenUpload() = runBlocking {
        AudioVersionChoices.choose(track(), OLDER)
        var duringFallback = ""
        runCatching {
            AudioVersionChoices.withoutChosen(OLDER) {
                duringFallback = PlaybackSourceIdentity.sourceVideoId(track())
                throw IOException("timeout")
            }
        }
        assertEquals(OFFICIAL, duringFallback)
        assertEquals(OLDER, PlaybackSourceIdentity.sourceVideoId(track()))

        AudioVersionChoices.withoutChosen(OLDER) { track() }
        assertEquals(OFFICIAL, PlaybackSourceIdentity.sourceVideoId(track()))
        assertFalse(AudioVersionChoices.allowsStream(track().streaming(OLDER)))
        assertTrue(AudioVersionChoices.allowsStream(track().streaming(OFFICIAL)))
    }

    @Test
    fun anUploadThePlayerRejectsGivesWayToTheOfficialOneOnlyOnce() {
        val rejected = track().streaming(OLDER)
        assertFalse(AudioVersionChoices.setAsideUnplayable(rejected))

        AudioVersionChoices.choose(track(), OLDER)
        assertTrue(AudioVersionChoices.setAsideUnplayable(rejected))
        assertTrue(AudioVersionChoices.setAsideUnplayable(rejected))
        assertEquals(OFFICIAL, PlaybackSourceIdentity.sourceVideoId(track()))
        assertEquals(OLDER, AudioVersionChoices.savedVideoId(track()))
        assertFalse(AudioVersionChoices.setAsideUnplayable(track().streaming(OFFICIAL)))
        assertFalse(AudioVersionChoices.setAsideUnplayable(track()))
    }

    @Test
    fun aRejectedUploadIsTriedAgainWhenTheOfficialOneCannotBeResolvedEither() = runBlocking {
        AudioVersionChoices.choose(track(), OLDER)
        assertTrue(AudioVersionChoices.setAsideUnplayable(track().streaming(OLDER)))
        AudioVersionChoices.resolvingOfficial(track()) { track().streaming(OFFICIAL) }
        assertEquals(OFFICIAL, PlaybackSourceIdentity.sourceVideoId(track()))

        listOf(CancellationException("skipped"), DownloadQualityUnavailableException()).forEach { unrelated ->
            runCatching { AudioVersionChoices.resolvingOfficial(track()) { throw unrelated } }
            assertEquals(OFFICIAL, PlaybackSourceIdentity.sourceVideoId(track()))
        }

        runCatching { AudioVersionChoices.resolvingOfficial(track()) { throw IOException("offline") } }
        assertEquals(OLDER, PlaybackSourceIdentity.sourceVideoId(track()))
    }

    @Test
    fun aDownloadOfAnotherUploadDoesNotCountAsTheChosenOne() {
        now = 5_000L
        AudioVersionChoices.choose(track(), OLDER)
        now = 8_000L
        AudioVersionChoices.noteDownloaded(track(), track().streaming(OLDER))
        assertFalse(AudioVersionChoices.outdates(track(), savedAtMs = 8_000L))
        AudioVersionChoices.noteDownloaded(track(), track().streaming(OFFICIAL))
        assertTrue(AudioVersionChoices.outdates(track(), savedAtMs = 8_000L))
        assertEquals(OLDER, AudioVersionChoices.savedVideoId(track()))
        AudioVersionChoices.markUnavailable(OLDER)
        AudioVersionChoices.noteDownloaded(track(), track().streaming(OFFICIAL))
        assertNull(AudioVersionChoices.chosenVideoId(track()))

        AudioVersionChoices.choose(track(), OFFICIAL)
        now = 9_000L
        AudioVersionChoices.noteDownloaded(track(), track().streaming(OFFICIAL))
        assertFalse(AudioVersionChoices.outdates(track(), savedAtMs = 9_000L))
        AudioVersionChoices.noteDownloaded(track(), track().streaming(OLDER))
        assertTrue(AudioVersionChoices.outdates(track(), savedAtMs = 9_000L))
    }

    @Test
    fun onlySongsWithASavedChoiceMayReplaceTheirCopy() {
        assertFalse(AudioVersionChoices.hasChanged(track()))
        AudioVersionChoices.choose(track(), OLDER)

        assertTrue(AudioVersionChoices.hasChanged(track()))
        assertFalse(AudioVersionChoices.hasChanged(track().copy(source = "Offline")))
        assertFalse(AudioVersionChoices.hasChanged(track(id = "otherSong01")))
    }

    @Test
    fun aStreamOfAnotherUploadIsDroppedOnlyWhenAVersionWasChosen() {
        val official = track().streaming(OFFICIAL)
        assertEquals(STREAM, official.withoutPreferredLocalStream().streamUrl)

        AudioVersionChoices.choose(track(), OLDER)
        assertEquals("", official.withoutPreferredLocalStream().streamUrl)
        assertEquals(STREAM, track().streaming(OLDER).withoutPreferredLocalStream().streamUrl)
    }

    @Test
    fun aCachedFallbackIsNotReusedOnceTheOfficialUploadIsPicked() {
        val fallback = track().streaming(OLDER)
        assertEquals(fallback, cachedPlaybackFor(track(), fallback))

        AudioVersionChoices.choose(track(), OLDER)
        AudioVersionChoices.choose(track(), OFFICIAL)
        assertNull(cachedPlaybackFor(track(), fallback))
        assertEquals(STREAM, cachedPlaybackFor(track(), track().streaming(OFFICIAL))?.streamUrl)
    }

    @Test
    fun refreshingAnExpiredStreamAsksForTheChosenUpload() {
        val officialUrl = track().videoUrl
        val matched = track(id = "spotify:road").copy(videoUrl = officialUrl, audioVideoId = OFFICIAL, counterpartVideoId = OFFICIAL)
        assertEquals(officialUrl, savedSourceTrack(matched, OFFICIAL, officialUrl, isVideoMode = false).videoUrl)

        AudioVersionChoices.choose(matched, OLDER)
        AudioVersionChoices.choose(track(id = OLDER), "thirdCopy01")
        val refreshed = savedSourceTrack(matched, OLDER, officialUrl, isVideoMode = false)
        assertEquals(OLDER, PlaybackSourceIdentity.sourceVideoId(refreshed))
        assertEquals(officialUrl, refreshed.videoUrl)
    }

    @Test
    fun anUploadStandingInForAnotherSongIgnoresItsOwnChoice() {
        AudioVersionChoices.choose(track(id = OLDER), "thirdCopy01")

        val refreshed = savedSourceTrack(track(), OLDER, "", isVideoMode = false)

        assertEquals(OLDER, PlaybackSourceIdentity.sourceVideoId(refreshed))
        assertEquals(OLDER, PlaybackSourceIdentity.sourceVideoId(fallbackRequest(track(), track(id = OLDER))))
        assertEquals("thirdCopy01", PlaybackSourceIdentity.sourceVideoId(track(id = OLDER)))
    }

    @Test
    fun onlyCopiesSavedBeforeTheChoiceAreOutdated() {
        assertFalse(AudioVersionChoices.outdates(track(), savedAtMs = 0L))
        now = 5_000L
        AudioVersionChoices.choose(track(), OLDER)

        assertTrue(AudioVersionChoices.outdates(track(), savedAtMs = 5_000L))
        assertFalse(AudioVersionChoices.outdates(track(), savedAtMs = 5_001L))
    }

    @Test
    fun goingBackToTheOfficialUploadOutdatesOnlyCopiesOfTheOtherOnes() {
        listOf(OLDER to 5_000L, "thirdCopy01" to 6_000L, OFFICIAL to 7_000L).forEach { (upload, at) ->
            now = at
            AudioVersionChoices.choose(track(), upload)
        }
        AudioVersionChoices.use(VideoSourceChoiceStore(preferences))

        assertEquals(
            listOf(false, true, true, false),
            listOf(4_999L, 5_000L, 7_000L, 7_001L).map { AudioVersionChoices.outdates(track(), savedAtMs = it) }
        )
    }

    @Test
    fun aSpotifySongCanGoBackToItsOfficialUpload() {
        val song = track(id = "spotify:track:one").copy(videoUrl = "https://www.youtube.com/watch?v=$OFFICIAL")
        AudioVersionChoices.choose(song, OLDER)
        assertEquals(OLDER, AudioVersionChoices.chosenVideoId(song))
        val fromSearch = song.copy(videoUrl = "")
        assertEquals(OLDER, AudioVersionChoices.savedVideoId(fromSearch))
        assertTrue(needsCatalogYoutubeIdentity(fromSearch))
        AudioVersionChoices.choose(song, OFFICIAL)

        assertNull(AudioVersionChoices.chosenVideoId(song))
    }

    @Test
    fun pickingTheOfficialUploadFirstStoresNothing() {
        AudioVersionChoices.choose(track(), OFFICIAL)

        assertTrue(preferences.all.isEmpty())
    }

    @Test
    fun downloadsAndMusicVideosKeepTheirOwnSource() {
        AudioVersionChoices.choose(track(), OLDER)
        val video = track().copy(
            videoUrl = "https://www.youtube.com/watch?v=musicVideo1",
            audioVideoId = OFFICIAL,
            counterpartVideoId = "musicVideo1",
            videoType = "MUSIC_VIDEO_TYPE_OMV"
        )

        assertNull(AudioVersionChoices.chosenVideoId(track().copy(source = "Offline")))
        assertNull(AudioVersionChoices.chosenVideoId(video))
        assertEquals("musicVideo1", PlaybackSourceIdentity.sourceVideoId(video))
    }

    private fun keysOf(track: Track) = listOf(
        PlaybackSourceIdentity.canonicalKey(track),
        PlaybackSourceIdentity.canonicalKey(track.copy(isrc = "AA0000000001")),
        PlaybackSourceIdentity.matchKey(track, videoMode = false, audioQuality = "High")
    )

    private fun Track.streaming(videoId: String) =
        copy(
            streamUrl = STREAM,
            playbackManifest = ResolvedPlaybackManifest(
                sourceVideoId = videoId,
                provider = "youtube",
                resolvedAtMs = 0L,
                expiresAtMs = 0L,
                durationMs = durationMs,
                selectedAudioUrl = STREAM,
                selectedVideoUrl = "",
                streams = emptyList()
            )
        )

    private fun track(id: String = OFFICIAL) = Track(
        id = id,
        title = "Road",
        artist = "North Wind",
        album = "Album",
        durationMs = 180_000L,
        streamUrl = "",
        videoUrl = "https://www.youtube.com/watch?v=$id",
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = "YouTube Music",
        moodTags = emptySet(),
        energy = 0,
        vocal = 0,
        replayScore = 0,
        cacheScore = 0,
        accentStart = 0,
        accentEnd = 0
    )

    private companion object {
        const val OFFICIAL = "official001"
        const val OLDER = "olderCopy01"
        const val STREAM = "https://r1.googlevideo.com/videoplayback?expire=9999999999"
    }
}

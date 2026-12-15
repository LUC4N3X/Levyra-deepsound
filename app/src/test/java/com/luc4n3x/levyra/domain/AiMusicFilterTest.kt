package com.luc4n3x.levyra.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiMusicFilterTest {

    @Test
    fun missingRecordsStayUnknownEvenWithAiWordsInTheTitle() {
        val track = track("dQw4w9WgXcQ", title = "AI Generated Suno Udio Song", artist = "AI Artist")
        val rules = ContentFilterRules(
            settings = AiMusicFilterSettings(skipAiMusic = true, includeSuspected = true),
            classifier = AiMusicClassifier(listOf(record("yt:aaaaaaaaaaa", AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE)))
        )

        assertEquals(AiClassification.UNKNOWN, rules.classifier.assess(track).classification)
        assertNull(rules.reasonFor(track))
    }

    @Test
    fun platformDisclosureOnAudioTrackIsConfirmedAndOnVideoOnlySuspected() {
        val classifier = AiMusicClassifier(
            listOf(
                record("yt:audioAudio1", AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE),
                record("yt:videoVideo1", AiTrackLabel.PLATFORM_VIDEO_DISCLOSURE)
            )
        )

        val audio = classifier.assess(listOf("yt:audioAudio1"))
        val video = classifier.assess(listOf("yt:videoVideo1"))

        assertEquals(AiClassification.CONFIRMED_AI, audio.classification)
        assertEquals(AiAssessmentSource.PLATFORM_LABEL, audio.source)
        assertEquals(AiClassification.SUSPECTED_AI, video.classification)
    }

    @Test
    fun userVerdictOverridesPlatformDisclosure() {
        val classifier = AiMusicClassifier(
            listOf(
                record("yt:audioAudio1", AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE),
                record("yt:videoVideo1", AiTrackLabel.USER_NOT_AI)
            )
        )

        val assessment = classifier.assess(listOf("yt:audioAudio1", "yt:videoVideo1"))

        assertEquals(AiClassification.UNKNOWN, assessment.classification)
        assertTrue(assessment.correctedByUser)
        assertEquals(AiTrackLabel.USER_NOT_AI, classifier.labelFor(listOf("yt:audioAudio1", "yt:videoVideo1"))?.label)
    }

    @Test
    fun userLabelsSeparateSyntheticVoiceFromGeneratedMusic() {
        val classifier = AiMusicClassifier(
            listOf(
                record("yt:voiceVoice1", AiTrackLabel.USER_SYNTHETIC_VOICE),
                record("yt:musicMusic1", AiTrackLabel.USER_AI_MUSIC)
            )
        )

        assertEquals(AiContentKind.SYNTHETIC_VOICE, classifier.assess(listOf("yt:voiceVoice1")).kind)
        assertEquals(AiContentKind.GENERATED_MUSIC, classifier.assess(listOf("yt:musicMusic1")).kind)
        assertEquals(AiAssessmentSource.USER_LABEL, classifier.assess(listOf("yt:musicMusic1")).source)
    }

    @Test
    fun audioDisclosureWinsOverVideoDisclosureForTheSameTrack() {
        val classifier = AiMusicClassifier(
            listOf(
                record("yt:videoVideo1", AiTrackLabel.PLATFORM_VIDEO_DISCLOSURE),
                record("yt:audioAudio1", AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE)
            )
        )

        assertEquals(
            AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE,
            classifier.labelFor(listOf("yt:videoVideo1", "yt:audioAudio1"))?.label
        )
    }

    @Test
    fun artistCatalogNeedsTwoConfirmedTracksAndIgnoresVideoDisclosures() {
        val one = AiMusicClassifier(listOf(record("yt:aaaaaaaaaa1", AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE, "UCartist")))
        val videos = AiMusicClassifier(
            listOf(
                record("yt:aaaaaaaaaa1", AiTrackLabel.PLATFORM_VIDEO_DISCLOSURE, "UCartist"),
                record("yt:aaaaaaaaaa2", AiTrackLabel.PLATFORM_VIDEO_DISCLOSURE, "UCartist")
            )
        )
        val two = AiMusicClassifier(
            listOf(
                record("yt:aaaaaaaaaa1", AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE, "UCartist"),
                record("yt:aaaaaaaaaa2", AiTrackLabel.USER_AI_MUSIC, "UCartist")
            )
        )

        assertEquals(AiClassification.UNKNOWN, one.assess(listOf("yt:bbbbbbbbbb1"), "UCartist").classification)
        assertEquals(AiClassification.UNKNOWN, videos.assess(listOf("yt:bbbbbbbbbb1"), "UCartist").classification)
        val inferred = two.assess(listOf("yt:bbbbbbbbbb1"), "UCartist")
        assertEquals(AiClassification.SUSPECTED_AI, inferred.classification)
        assertEquals(AiAssessmentSource.ARTIST_CATALOG, inferred.source)
        assertEquals(AiClassification.UNKNOWN, two.assess(listOf("yt:bbbbbbbbbb1"), "UCother").classification)
        assertEquals(AiClassification.UNKNOWN, two.assess(listOf("yt:bbbbbbbbbb1"), "").classification)
    }

    @Test
    fun malformedStoredValuesAreIgnored() {
        assertNull(AiTrackLabel.fromStorage(""))
        assertNull(AiTrackLabel.fromStorage("ai"))
        assertEquals(AiTrackLabel.USER_AI_MUSIC, AiTrackLabel.fromStorage(" user_ai_music "))
        val classifier = AiMusicClassifier(listOf(record(" ", AiTrackLabel.USER_AI_MUSIC)))
        assertTrue(classifier.isEmpty)
    }

    @Test
    fun rulesAreInactiveByDefaultAndWithoutEvidence() {
        val evidence = AiMusicClassifier(listOf(record("yt:aaaaaaaaaa1", AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE)))

        assertTrue(ContentFilterRules.Inactive.isInactive)
        assertTrue(ContentFilterRules(AiMusicFilterSettings.Default, emptyList(), evidence).isInactive)
        assertTrue(ContentFilterRules(AiMusicFilterSettings(skipAiMusic = true), listOf(" "), AiMusicClassifier.Empty).isInactive)
        assertFalse(ContentFilterRules(AiMusicFilterSettings(skipAiMusic = true), emptyList(), evidence).isInactive)
        assertFalse(AiMusicFilterSettings.Default.skipAiMusic)
        assertFalse(AiMusicFilterSettings.Default.includeSuspected)
        assertTrue(AiMusicFilterSettings.Default.allowManualPlayback)
    }

    @Test
    fun blockedSongIsFilteredEvenWhenAiSkippingIsOff() {
        val rules = ContentFilterRules(blockedTrackKeys = listOf("yt:aaaaaaaaaa1"))

        assertEquals(ContentFilterReason.BLOCKED_SONG, rules.reasonFor(listOf("yt:aaaaaaaaaa1")))
        assertNull(rules.reasonFor(listOf("yt:aaaaaaaaaa2")))
        assertNull(rules.reasonFor(emptyList()))
    }

    @Test
    fun suspectedTracksNeedTheExperimentalSetting() {
        val classifier = AiMusicClassifier(
            listOf(
                record("yt:videoVideo1", AiTrackLabel.PLATFORM_VIDEO_DISCLOSURE),
                record("yt:audioAudio1", AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE)
            )
        )
        val confirmedOnly = ContentFilterRules(AiMusicFilterSettings(skipAiMusic = true), emptyList(), classifier)
        val withSuspected = ContentFilterRules(
            AiMusicFilterSettings(skipAiMusic = true, includeSuspected = true),
            emptyList(),
            classifier
        )
        val off = ContentFilterRules(AiMusicFilterSettings(), emptyList(), classifier)

        assertNull(confirmedOnly.reasonFor(listOf("yt:videoVideo1")))
        assertEquals(ContentFilterReason.AI_CONFIRMED, confirmedOnly.reasonFor(listOf("yt:audioAudio1")))
        assertEquals(ContentFilterReason.AI_SUSPECTED, withSuspected.reasonFor(listOf("yt:videoVideo1")))
        assertNull(off.reasonFor(listOf("yt:audioAudio1")))
    }

    @Test
    fun userCorrectionStopsFiltering() {
        val rules = ContentFilterRules(
            AiMusicFilterSettings(skipAiMusic = true, includeSuspected = true),
            emptyList(),
            AiMusicClassifier(
                listOf(
                    record("yt:audioAudio1", AiTrackLabel.USER_NOT_AI, "UCartist"),
                    record("yt:aaaaaaaaaa1", AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE, "UCartist"),
                    record("yt:aaaaaaaaaa2", AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE, "UCartist")
                )
            )
        )

        assertNull(rules.reasonFor(listOf("yt:audioAudio1"), "UCartist"))
    }

    @Test
    fun contentKeysCoverEveryYoutubeIdentityWithoutDuplicates() {
        val track = track(
            "abcdefghij1",
            videoUrl = "https://music.youtube.com/watch?v=abcdefghij1&list=x",
            audioVideoId = "audioAudio1",
            counterpartVideoId = "abcdefghij1"
        )

        assertEquals(listOf("yt:abcdefghij1", "yt:audioAudio1"), contentTrackKeys(track))
    }

    @Test
    fun nonYoutubeTracksUseProviderScopedKeys() {
        val deezer = track("12345", source = "Deezer")
        val other = track("12345", source = "qobuz")

        assertEquals(listOf("deezer:12345"), contentTrackKeys(deezer))
        assertFalse(contentTrackKeys(deezer).single() == contentTrackKeys(other).single())
        assertEquals("", providerContentTrackKey(" ", "1"))
        assertEquals("", youtubeContentTrackKey("short"))
        assertEquals(emptyList<String>(), contentTrackKeys(track("", source = "")))
    }

    @Test
    fun primaryArtistUsesStableBrowseIdNotDisplayName() {
        val first = track("aaaaaaaaaa1", artist = "Same Name", artistBrowseIds = listOf(" ", "UCone"))
        val second = track("aaaaaaaaaa2", artist = "Same Name", artistBrowseIds = listOf("UCtwo"))

        assertEquals("UCone", primaryContentArtistId(first))
        assertEquals("UCtwo", primaryContentArtistId(second))
        assertEquals("", primaryContentArtistId(track("aaaaaaaaaa3")))
    }

    @Test
    fun disclosureCountsAsAudioOnlyForArtTracksOrTheAudioCounterpart() {
        val atv = track("abcdefghij1", videoType = "MUSIC_VIDEO_TYPE_ATV")
        val omv = track("abcdefghij1", videoType = "MUSIC_VIDEO_TYPE_OMV", audioVideoId = "audioAudio1")

        assertTrue(disclosureIsOnAudioTrack(atv, "abcdefghij1"))
        assertFalse(disclosureIsOnAudioTrack(omv, "abcdefghij1"))
        assertTrue(disclosureIsOnAudioTrack(omv, "audioAudio1"))
        assertFalse(disclosureIsOnAudioTrack(atv, ""))
        assertFalse(disclosureIsOnAudioTrack(atv, "zzzzzzzzzz1"))
    }

    @Test
    fun disclosureOnTheSongCounterpartOfAVideoCountsAsAudio() {
        val video = track("videoVideo1", videoType = "MUSIC_VIDEO_TYPE_OMV", counterpartVideoId = "songSong001")
        val song = track("songSong002", videoType = "MUSIC_VIDEO_TYPE_ATV", counterpartVideoId = "videoVideo2")

        assertTrue(disclosureIsOnAudioTrack(video, "songSong001"))
        assertFalse(disclosureIsOnAudioTrack(song, "videoVideo2"))
    }

    @Test
    fun newestUserVerdictWinsAcrossAliases() {
        val classifier = AiMusicClassifier(
            listOf(
                AiTrackRecord("yt:videoVideo1", AiTrackLabel.USER_AI_MUSIC, updatedAt = 1L),
                AiTrackRecord("yt:audioAudio1", AiTrackLabel.USER_NOT_AI, updatedAt = 2L),
                AiTrackRecord("yt:otherOther1", AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE, updatedAt = 3L)
            )
        )

        assertEquals(AiTrackLabel.USER_NOT_AI, classifier.labelFor(listOf("yt:videoVideo1", "yt:audioAudio1", "yt:otherOther1"))?.label)
    }

    @Test
    fun artistCatalogCountsRecordingsNotStoredAliases() {
        val aliases = AiMusicClassifier(
            listOf(
                AiTrackRecord("yt:audioAudio1", AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE, "UCartist", title = "Song"),
                AiTrackRecord("yt:videoVideo1", AiTrackLabel.USER_AI_MUSIC, "UCartist", title = "Song")
            )
        )
        val corrected = AiMusicClassifier(
            listOf(
                AiTrackRecord("yt:audioAudio1", AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE, "UCartist", title = "One"),
                AiTrackRecord("yt:audioAudio2", AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE, "UCartist", title = "Two"),
                AiTrackRecord("yt:videoVideo2", AiTrackLabel.USER_NOT_AI, "UCartist", title = "Two")
            )
        )

        assertEquals(AiClassification.UNKNOWN, aliases.assess(listOf("yt:newNewNew01"), "UCartist").classification)
        assertEquals(AiClassification.UNKNOWN, corrected.assess(listOf("yt:newNewNew01"), "UCartist").classification)
    }

    private fun record(key: String, label: AiTrackLabel, artistId: String = "") =
        AiTrackRecord(trackKey = key, label = label, primaryArtistId = artistId)

    private fun track(
        id: String,
        title: String = "Title $id",
        artist: String = "Artist",
        source: String = "youtube",
        videoUrl: String = "",
        audioVideoId: String = "",
        counterpartVideoId: String = "",
        videoType: String = "",
        artistBrowseIds: List<String> = emptyList()
    ) = Track(
        id = id,
        title = title,
        artist = artist,
        album = "",
        durationMs = 180_000L,
        streamUrl = "",
        videoUrl = videoUrl,
        thumbnailUrl = "",
        largeThumbnailUrl = "",
        source = source,
        moodTags = emptySet(),
        energy = 0,
        vocal = 0,
        replayScore = 0,
        cacheScore = 0,
        accentStart = 0,
        accentEnd = 0,
        audioVideoId = audioVideoId,
        counterpartVideoId = counterpartVideoId,
        videoType = videoType,
        artistBrowseIds = artistBrowseIds
    )
}

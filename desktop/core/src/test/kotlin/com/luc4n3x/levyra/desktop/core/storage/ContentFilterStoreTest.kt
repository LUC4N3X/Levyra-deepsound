package com.luc4n3x.levyra.desktop.core.storage

import com.luc4n3x.levyra.desktop.core.model.Track
import com.luc4n3x.levyra.domain.AiMusicFilterSettings
import com.luc4n3x.levyra.domain.AiTrackLabel
import com.luc4n3x.levyra.domain.ContentFilterReason
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ContentFilterStoreTest {

    private lateinit var directory: Path
    private var now = 1_000L

    @Before
    fun setUp() {
        directory = Files.createTempDirectory("levyra-content-filter")
    }

    @After
    fun tearDown() {
        directory.toFile().deleteRecursively()
    }

    private fun newStore() = ContentFilterStore(
        JsonFileStore(
            file = directory.resolve("content-filter.json"),
            serializer = ContentFilterData.serializer(),
            defaultValue = { ContentFilterData() }
        ),
        nowMillis = { now++ }
    )

    private fun track(id: String, musicVideo: Boolean = false) = Track(
        id = id,
        title = "Track $id",
        artist = "Artist",
        videoUrl = "https://www.youtube.com/watch?v=$id",
        musicVideo = musicVideo
    )

    @Test
    fun `defaults keep the filter off and inactive`() {
        val store = newStore()

        assertEquals(AiMusicFilterSettings(), store.data.value.settings)
        assertTrue(store.rules.value.isInactive)
        assertNull(store.rules.value.reasonFor(track("aaaaaaaaaa1")))
    }

    @Test
    fun `blocking survives a restart and unblocking removes it`() {
        val song = track("aaaaaaaaaa1")
        newStore().toggleBlock(song)

        val reloaded = newStore()
        assertTrue(reloaded.isBlocked(song))
        assertEquals(ContentFilterReason.BLOCKED_SONG, reloaded.rules.value.reasonFor(song))
        assertEquals(listOf("yt:aaaaaaaaaa1"), reloaded.data.value.blocked.map { it.trackKey })

        reloaded.unblock("yt:aaaaaaaaaa1")
        assertFalse(newStore().isBlocked(song))
    }

    @Test
    fun `toggle block twice restores the track`() {
        val store = newStore()
        val song = track("aaaaaaaaaa1")

        store.toggleBlock(song)
        store.toggleBlock(song)

        assertFalse(store.isBlocked(song))
        assertTrue(store.rules.value.isInactive)
    }

    @Test
    fun `platform disclosure filters only when ai skipping is on`() {
        val store = newStore()
        val song = track("aaaaaaaaaa1")
        store.recordPlatformDisclosure(song, "aaaaaaaaaa1", desktopDisclosureOnAudioTrack(song, "Artist - Topic"))

        assertNull(store.rules.value.reasonFor(song))
        store.setSettings(AiMusicFilterSettings(skipAiMusic = true))
        assertEquals(ContentFilterReason.AI_CONFIRMED, store.rules.value.reasonFor(song))
        assertEquals(AiMusicFilterSettings(skipAiMusic = true), newStore().data.value.settings)
    }

    @Test
    fun `two confirmed songs by an artist make the artist suspected`() {
        val store = newStore()
        store.setSettings(AiMusicFilterSettings(skipAiMusic = true, includeSuspected = true))
        store.setUserLabel(track("aaaaaaaaaa1"), AiTrackLabel.USER_AI_MUSIC)
        val other = track("aaaaaaaaaa3")

        assertNull(store.rules.value.reasonFor(other))
        store.setUserLabel(track("aaaaaaaaaa2"), AiTrackLabel.USER_AI_MUSIC)
        assertEquals(ContentFilterReason.AI_SUSPECTED, store.rules.value.reasonFor(other))
        assertNull(store.rules.value.reasonFor(other.copy(artist = "Someone Else")))
    }

    @Test
    fun `video disclosure is only suspected`() {
        val store = newStore()
        val video = track("aaaaaaaaaa1", musicVideo = true)
        store.recordPlatformDisclosure(video, "aaaaaaaaaa1", desktopDisclosureOnAudioTrack(video, "Artist - Topic"))
        store.setSettings(AiMusicFilterSettings(skipAiMusic = true))

        assertNull(store.rules.value.reasonFor(video))
        store.setSettings(AiMusicFilterSettings(skipAiMusic = true, includeSuspected = true))
        assertEquals(ContentFilterReason.AI_SUSPECTED, store.rules.value.reasonFor(video))
    }

    @Test
    fun `settings updates change only their own field`() {
        val store = newStore()

        store.updateSettings { it.copy(skipAiMusic = true) }
        store.updateSettings { it.copy(allowManualPlayback = false) }

        assertEquals(AiMusicFilterSettings(skipAiMusic = true, allowManualPlayback = false), store.data.value.settings)
        assertEquals(store.data.value.settings, store.rules.value.settings)
    }

    @Test
    fun `user correction is never overwritten by a later platform disclosure`() {
        val store = newStore()
        val song = track("aaaaaaaaaa1")
        store.setSettings(AiMusicFilterSettings(skipAiMusic = true))
        store.setUserLabel(song, AiTrackLabel.USER_NOT_AI)

        store.recordPlatformDisclosure(song, "aaaaaaaaaa1", onAudioTrack = true)

        assertEquals(AiTrackLabel.USER_NOT_AI, store.userLabel(song))
        assertNull(store.rules.value.reasonFor(song))
    }

    @Test
    fun `clearing a user label falls back to unknown`() {
        val store = newStore()
        val song = track("aaaaaaaaaa1")
        store.setSettings(AiMusicFilterSettings(skipAiMusic = true))
        store.setUserLabel(song, AiTrackLabel.USER_SYNTHETIC_VOICE)
        assertEquals(ContentFilterReason.AI_CONFIRMED, store.rules.value.reasonFor(song))

        store.setUserLabel(song, null)

        assertNull(store.userLabel(song))
        assertNull(store.rules.value.reasonFor(song))
    }

    @Test
    fun `audio disclosure is not downgraded by a video disclosure`() {
        val store = newStore()
        val song = track("aaaaaaaaaa1")
        store.recordPlatformDisclosure(song, "aaaaaaaaaa1", onAudioTrack = true)
        store.recordPlatformDisclosure(song, "aaaaaaaaaa1", onAudioTrack = false)

        assertEquals(AiTrackLabel.PLATFORM_AUDIO_DISCLOSURE.storageValue, store.data.value.aiLabels.single().label)
    }

    @Test
    fun `invalid source ids are ignored`() {
        val store = newStore()
        store.recordPlatformDisclosure(track("aaaaaaaaaa1"), "bad id", onAudioTrack = true)

        assertTrue(store.data.value.aiLabels.isEmpty())
    }

    @Test
    fun `platform labels are bounded and user labels are kept`() {
        val store = newStore()
        store.setUserLabel(track("userUser001"), AiTrackLabel.USER_AI_MUSIC)
        repeat(ContentFilterStore.MAX_PLATFORM_LABELS + 5) { index ->
            val id = "p" + index.toString().padStart(10, '0')
            store.recordPlatformDisclosure(track(id), id, onAudioTrack = true)
        }

        val labels = store.data.value.aiLabels
        assertEquals(ContentFilterStore.MAX_PLATFORM_LABELS + 1, labels.size)
        assertTrue(labels.any { it.trackKey == "yt:userUser001" })
        assertFalse(labels.any { it.trackKey == "yt:p0000000000" })
    }

    @Test
    fun `malformed stored labels are ignored`() {
        Files.write(
            directory.resolve("content-filter.json"),
            """{"skipAiMusic":true,"aiLabels":[{"trackKey":"yt:aaaaaaaaaa1","label":"bogus"}],"unknownField":1}"""
                .toByteArray(StandardCharsets.UTF_8)
        )

        val store = newStore()

        assertTrue(store.data.value.skipAiMusic)
        assertTrue(store.data.value.records.isEmpty())
        assertNull(store.rules.value.reasonFor(track("aaaaaaaaaa1")))
    }

    @Test
    fun `keys separate local files and providers`() {
        val local = Track(id = "x", title = "x", videoUrl = "", offlinePath = "/music/a.flac")
        val other = Track(id = "plain", title = "x", videoUrl = "")

        assertEquals(listOf("local:/music/a.flac"), desktopContentTrackKeys(local))
        assertEquals(listOf("desktop:plain"), desktopContentTrackKeys(other))
        assertEquals(listOf("yt:aaaaaaaaaa1"), desktopContentTrackKeys(track("aaaaaaaaaa1")))
        assertFalse(desktopDisclosureOnAudioTrack(track("aaaaaaaaaa1"), "Artist"))
    }
}

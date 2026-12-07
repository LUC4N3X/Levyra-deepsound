package com.luc4n3x.levyra.feature.relay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RelayTransferPolicyTest {
    private val online = listOf(relayTrack("a"), relayTrack("b"))
    private val local = relayTrack("local:x", title = "Home Demo", artist = "Band")

    private fun session(tracks: List<RelayTrack>, index: Int, positionMs: Long = 30_000) =
        RelaySession(tracks, index, positionMs, playing = true, shuffle = false, repeat = RelayRepeat.Off)

    @Test
    fun onlineTracksAlwaysTravel() {
        val (adopted, skipped) = RelayTransferPolicy.adoptable(session(online, 1)) { null }

        assertEquals(online, adopted.tracks)
        assertEquals(1, adopted.index)
        assertEquals(30_000, adopted.positionMs)
        assertEquals(0, skipped)
    }

    @Test
    fun localOnlyTracksAreMatchedAgainstTheReceiversLibrary() {
        val mine = relayTrack("local:mine", title = "home demo", artist = "BAND")
        val library = mapOf(RelayTransferPolicy.matchKey(mine.title, mine.artist) to mine)

        val (adopted, skipped) = RelayTransferPolicy.adoptable(session(listOf(online[0], local), 1)) {
            library[RelayTransferPolicy.matchKey(it.title, it.artist)]
        }

        assertEquals(listOf(online[0], mine), adopted.tracks)
        assertEquals(1, adopted.index)
        assertEquals(0, skipped)
    }

    @Test
    fun unavailableCurrentTrackStartsAtTheNextPortableTrackFromTheBeginning() {
        val (adopted, skipped) = RelayTransferPolicy.adoptable(session(listOf(online[0], local, online[1]), 1)) { null }

        assertEquals(listOf(online[0], online[1]), adopted.tracks)
        assertEquals(1, adopted.index)
        assertEquals(0, adopted.positionMs)
        assertEquals(1, skipped)
    }

    @Test
    fun unavailableLastTrackWrapsToTheFirstPortableTrack() {
        val (adopted, _) = RelayTransferPolicy.adoptable(session(listOf(online[0], local), 1)) { null }

        assertEquals(0, adopted.index)
    }

    @Test
    fun nothingPortableYieldsAnEmptySession() {
        val (adopted, skipped) = RelayTransferPolicy.adoptable(session(listOf(local), 0)) { null }

        assertTrue(adopted.isEmpty)
        assertEquals(1, skipped)
    }

    @Test
    fun matchKeyIgnoresCaseAndPunctuation() {
        assertEquals(RelayTransferPolicy.matchKey("Don't Stop!", "A-ha"), RelayTransferPolicy.matchKey("dont stop", "AHA"))
        assertFalse(RelayTransferPolicy.matchKey("One", "A") == RelayTransferPolicy.matchKey("Two", "A"))
    }

    @Test
    fun stateDiffIgnoresNormalProgressButCatchesSeeks() {
        val playing = RelayPlayerState(track = online[0], playing = true, positionMs = 10_000)

        assertFalse(RelayStateDiff.isMeaningfulChange(playing, playing.copy(positionMs = 11_000), 1_000))
        assertTrue(RelayStateDiff.isMeaningfulChange(playing, playing.copy(positionMs = 60_000), 1_000))
        assertTrue(RelayStateDiff.isMeaningfulChange(playing, playing.copy(playing = false), 0))
        assertTrue(RelayStateDiff.isMeaningfulChange(playing, playing.copy(queue = online), 0))
    }

    @Test
    fun remotePositionIsExtrapolatedOnlyWhilePlaying() {
        val playing = RelayRemoteSnapshot(RelayPlayerState(playing = true, positionMs = 1_000, durationMs = 5_000), receivedAtMs = 100)
        val paused = RelayRemoteSnapshot(RelayPlayerState(playing = false, positionMs = 1_000), receivedAtMs = 100)

        assertEquals(3_000, playing.positionAt(2_100))
        assertEquals(5_000, playing.positionAt(90_000))
        assertEquals(1_000, paused.positionAt(2_100))
    }

    @Test
    fun reconnectBackoffIsBounded() {
        assertEquals(1_000, RelayEngine.backoffMs(1))
        assertEquals(2_000, RelayEngine.backoffMs(2))
        assertEquals(30_000, RelayEngine.backoffMs(10))
    }
}

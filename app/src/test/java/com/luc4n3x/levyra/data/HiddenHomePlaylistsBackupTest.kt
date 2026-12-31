package com.luc4n3x.levyra.data

import com.luc4n3x.levyra.domain.HiddenHomePlaylist
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenHomePlaylistsBackupTest {
    private val current = listOf(HiddenHomePlaylist("kept", "Kept"))

    @Test
    fun olderBackupsKeepTheCurrentHiddenPlaylists() {
        assertEquals(current, backupHiddenHomePlaylists(JSONObject()) { current })
    }

    @Test
    fun aBackupThatKnowsTheListReplacesIt() {
        val restored = backupHiddenHomePlaylists(JSONObject("""{"hiddenHomePlaylists": [{"id": "one", "title": "One"}]}""")) { current }

        assertEquals(listOf(HiddenHomePlaylist("one", "One")), restored)
        assertTrue(backupHiddenHomePlaylists(JSONObject("""{"hiddenHomePlaylists": []}""")) { current }.isEmpty())
    }
}

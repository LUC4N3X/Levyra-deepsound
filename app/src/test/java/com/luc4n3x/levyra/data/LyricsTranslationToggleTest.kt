package com.luc4n3x.levyra.data

import com.luc4n3x.levyra.data.local.LyricsSelectionDao
import com.luc4n3x.levyra.data.local.LyricsSelectionEntity
import com.luc4n3x.levyra.data.local.findFirst
import com.luc4n3x.levyra.data.local.replace
import com.luc4n3x.levyra.domain.LyricLine
import com.luc4n3x.levyra.domain.LyricsTranslationState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LyricsTranslationToggleTest {
    private val line = LyricLine(startMs = 0L, endMs = 1_000L, text = "Buenos dias")

    @Test
    fun selectionMadeWithTheOtherTranslationSettingIsStillFound() = runBlocking {
        val dao = FakeSelectionDao()
        dao.upsert(entity("off", "first"))

        assertEquals("first", dao.findFirst(listOf("on", "off"))?.candidateId)

        dao.replace(entity("on", "second"), obsoleteKey = "off")

        assertEquals("second", dao.findFirst(listOf("off", "on"))?.candidateId)
        assertNull(dao.get("off"))
    }

    @Test
    fun localModeExplainsWhyThereIsNoTranslation() {
        assertEquals(
            LyricsTranslationState.UNAVAILABLE,
            lyricsTranslationStateFor(LyricsTranslationState.DISABLED, enabled = true, localMode = true, lines = listOf(line))
        )
        assertEquals(
            LyricsTranslationState.PROVIDER,
            lyricsTranslationStateFor(LyricsTranslationState.DISABLED, enabled = true, localMode = true, lines = listOf(line.copy(translated = "Good morning")))
        )
        assertEquals(
            LyricsTranslationState.DISABLED,
            lyricsTranslationStateFor(LyricsTranslationState.DISABLED, enabled = false, localMode = true, lines = listOf(line))
        )
        assertEquals(
            LyricsTranslationState.DISABLED,
            lyricsTranslationStateFor(LyricsTranslationState.DISABLED, enabled = true, localMode = false, lines = listOf(line))
        )
    }

    @Test
    fun partlyTranslatedSelectionFromTheOtherSettingIsTranslatedAgain() {
        val partial = listOf(line.copy(translated = "Good morning"), LyricLine(startMs = 1_000L, endMs = 2_000L, text = "Buenas noches"))
        assertEquals(
            LyricsTranslationState.DISABLED,
            restoredSelectionTranslationState(LyricsTranslationState.PROVIDER, translate = true, savedWithOtherSetting = true, lines = partial)
        )
        assertEquals(
            LyricsTranslationState.PROVIDER,
            restoredSelectionTranslationState(LyricsTranslationState.PROVIDER, translate = true, savedWithOtherSetting = false, lines = partial)
        )
        assertEquals(
            LyricsTranslationState.PROVIDER,
            restoredSelectionTranslationState(LyricsTranslationState.PROVIDER, translate = true, savedWithOtherSetting = true, lines = partial.map { it.copy(translated = "x") })
        )
    }

    private fun entity(key: String, candidateId: String) = LyricsSelectionEntity(
        trackKey = key,
        candidateId = candidateId,
        provider = "LRCLIB",
        title = "Song",
        artist = "Artist",
        durationSec = 180L,
        payload = "",
        updatedAt = 0L
    )

    private class FakeSelectionDao : LyricsSelectionDao {
        private val rows = HashMap<String, LyricsSelectionEntity>()
        override suspend fun get(trackKey: String) = rows[trackKey]
        override suspend fun upsert(entity: LyricsSelectionEntity) {
            rows[entity.trackKey] = entity
        }
        override suspend fun delete(trackKey: String) {
            rows.remove(trackKey)
        }
        override suspend fun countProviderSelections() = rows.size
        override suspend fun deleteOldestProviderSelections(count: Int) = Unit
    }
}

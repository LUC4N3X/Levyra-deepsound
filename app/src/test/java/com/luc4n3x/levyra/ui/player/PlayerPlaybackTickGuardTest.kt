package com.luc4n3x.levyra.ui.player

import com.luc4n3x.levyra.core.LevyraSourceRoots
import com.luc4n3x.levyra.ui.miniPlayerSpinAngle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PlayerPlaybackTickGuardTest {
    @Test
    fun `player surfaces never read the position frozen in the player projection`() {
        listOf("ui/player/LevyraNowPlaying.kt", "ui/player/PlayerFocus.kt", "ui/tv/LevyraTvPlayer.kt").forEach { path ->
            val text = LevyraSourceRoots.sourceFile(path).toFile().readText()
            assertFalse("$path must collect playbackTick", frozenPosition.containsMatchIn(text))
        }
    }

    @Test
    fun `stepped spin keeps its period and sweep`() {
        assertEquals(90f, miniPlayerSpinAngle(0f, 450L, 1_800), 0.001f)
        assertEquals(10f, miniPlayerSpinAngle(350f, 100L, 1_800), 0.001f)
        assertEquals(15f, miniPlayerSpinAngle(0f, 7_800L, 5_200, 30f), 0.001f)
    }

    private val frozenPosition = Regex("""\bstate\.(positionMs|bufferedPositionMs)\b""")
}

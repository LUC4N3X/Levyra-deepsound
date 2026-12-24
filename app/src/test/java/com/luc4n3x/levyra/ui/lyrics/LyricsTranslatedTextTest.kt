package com.luc4n3x.levyra.ui.lyrics

import com.luc4n3x.levyra.domain.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsTranslatedTextTest {
    private val line = LyricLine(startMs = 0L, endMs = 1_000L, text = "Buenos dias", translated = "Good morning")

    @Test
    fun translationFollowsTheOriginalOnlyWhenEnabled() {
        assertEquals("Buenos dias\nGood morning", lyricTextWithTranslation(line, showTranslation = true).text)
        assertEquals("Buenos dias", lyricTextWithTranslation(line, showTranslation = false).text)
    }

    @Test
    fun untranslatedAndBlankLinesKeepOneRow() {
        assertEquals("Buenos dias", lyricTextWithTranslation(line.copy(translated = ""), showTranslation = true).text)
        assertEquals("~", lyricTextWithTranslation(line.copy(text = "", translated = ""), showTranslation = true, blankText = "~").text)
    }
}

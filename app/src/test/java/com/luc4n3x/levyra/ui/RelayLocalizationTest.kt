package com.luc4n3x.levyra.ui

import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.relayKeys
import com.luc4n3x.levyra.ui.i18n.relayLocalizationEntries
import com.luc4n3x.levyra.ui.i18n.relayText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RelayLocalizationTest {
    @Test
    fun everyLanguageResolvesRelayStringsWithAnIntentionalEnglishFallback() {
        LevyraStrings.all().forEach { strings ->
            assertTrue(strings.entryKeys.containsAll(relayKeys))
            relayKeys.forEach { assertTrue(strings.value(it).isNotBlank()) }
        }
        assertEquals(relayLocalizationEntries("en"), relayLocalizationEntries("unknown"))
    }

    @Test
    fun placeholdersSurviveTranslation() {
        LevyraStrings.all().forEach { strings ->
            assertTrue(strings.value("relayPlayingOn").contains("{device}"))
            assertTrue(strings.value("relayNoticeSkipped").contains("{count}"))
        }
        assertEquals("Playing on Desk", relayText(relayLocalizationEntries("en").getValue("relayPlayingOn"), device = "Desk"))
    }
}

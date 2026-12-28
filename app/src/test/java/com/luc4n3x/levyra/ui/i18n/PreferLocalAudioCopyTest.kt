package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferLocalAudioCopyTest {

    @Test
    fun copyCoversEveryCatalogLanguage() {
        val catalog = LevyraLanguageCatalog.selectableLanguages.map { it.code }.toSet()
        assertEquals(catalog, preferLocalAudioLocalizationCodes())
        catalog.forEach { code ->
            val copy = preferLocalAudioCopy(code)
            listOf(copy.title, copy.subtitle, copy.permissionNeeded, copy.playbackPriorityTitle, copy.playbackPrioritySubtitle,
                copy.playbackPriorityDownloaded, copy.playbackPriorityOnline, copy.playbackPriorityHighest).forEach {
                assertTrue("$code has blank copy", it.isNotBlank())
            }
        }
    }
}

package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveRadioSongArtworkCopyTest {

    @Test
    fun copyCoversEveryCatalogLanguage() {
        val catalog = LevyraLanguageCatalog.selectableLanguages.map { it.code }.toSet()
        assertEquals(catalog, liveRadioSongArtworkLocalizationCodes())
        catalog.forEach { code ->
            val copy = liveRadioSongArtworkCopy(code)
            assertTrue("$code has blank copy", copy.title.isNotBlank() && copy.subtitle.isNotBlank())
        }
    }
}

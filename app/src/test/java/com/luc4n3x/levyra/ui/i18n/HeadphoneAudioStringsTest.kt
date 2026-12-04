package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import org.junit.Assert.*
import org.junit.Test

class HeadphoneAudioStringsTest {
    @Test
    fun allSelectableLanguagesHaveHeadphoneCopyAndUnknownLocaleFallsBack() {
        val codes = LevyraLanguageCatalog.selectableLanguages.map { it.code }.toSet()
        assertEquals(codes, HeadphoneAudioStrings.localizationCodes())
        codes.forEach { code ->
            assertTrue(HeadphoneAudioStrings.title(code).isNotBlank())
            assertTrue(HeadphoneAudioStrings.subtitle(code).isNotBlank())
        }
        assertEquals(HeadphoneAudioStrings.title("en"), HeadphoneAudioStrings.title("unknown"))
        assertNotEquals(HeadphoneAudioStrings.title("en"), HeadphoneAudioStrings.title("it"))
    }
}

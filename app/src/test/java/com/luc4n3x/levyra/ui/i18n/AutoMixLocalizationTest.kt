package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoMixLocalizationTest {
    @Test
    fun everySupportedLanguageShipsCompleteAutoMixCopy() {
        val supported = LevyraLanguageCatalog.selectableLanguages.map { it.code }.toSet()
        assertEquals(supported, autoMixLocalizationCodes())
        val english = autoMixCopy("en")
        supported.forEach { code ->
            val copy = autoMixCopy(code)
            assertEquals(code, 46, copy.values.size)
            assertTrue(code, copy.values.all(String::isNotBlank))
            if (code != "en") assertNotEquals(code, english.description, copy.description)
        }
    }

    @Test
    fun portugueseVariantsStayDistinct() {
        assertNotEquals(autoMixCopy("pt").download, autoMixCopy("pt-BR").download)
    }
}

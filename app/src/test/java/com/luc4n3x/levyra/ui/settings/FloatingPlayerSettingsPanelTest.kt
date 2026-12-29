package com.luc4n3x.levyra.ui.settings

import com.luc4n3x.levyra.domain.LevyraLanguageCatalog
import com.luc4n3x.levyra.ui.i18n.floatingPlayerCopy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingPlayerSettingsPanelTest {
    private val copy = floatingPlayerCopy("en")

    @Test
    fun explainsThePermissionOnlyWhileItIsMissing() {
        assertEquals(copy.subtitle, floatingPlayerSubtitle(copy, waitingForPermission = false, sdk = 36))
        assertEquals(copy.permissionNeeded, floatingPlayerSubtitle(copy, waitingForPermission = true, sdk = 34))
    }

    @Test
    fun addsTheRestrictedSettingsHintFromAndroid15() {
        val subtitle = floatingPlayerSubtitle(copy, waitingForPermission = true, sdk = 35)
        assertTrue(subtitle.startsWith(copy.permissionNeeded))
        assertTrue(subtitle.endsWith(copy.restrictedHint))
    }

    @Test
    fun everyLanguageHasItsOwnCopy() {
        LevyraLanguageCatalog.selectableLanguages.map { it.code }.filter { it != "en" }.forEach { code ->
            val translated = floatingPlayerCopy(code)
            listOf(
                translated.title to copy.title,
                translated.subtitle to copy.subtitle,
                translated.permissionNeeded to copy.permissionNeeded,
                translated.restrictedHint to copy.restrictedHint
            ).forEach { (value, english) ->
                assertTrue("$code is not translated: $value", value.isNotBlank() && value != english)
            }
        }
    }
}

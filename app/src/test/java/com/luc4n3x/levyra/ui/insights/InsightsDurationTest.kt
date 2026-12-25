package com.luc4n3x.levyra.ui.insights

import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import java.text.NumberFormat
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class InsightsDurationTest {
    private val strings = LevyraStrings.all().first { it.code == "en" }
    private val number = NumberFormat.getIntegerInstance(Locale.ENGLISH)

    @Test
    fun durationSwitchesUnitsAtOneMinuteAndOneHour() {
        val hour = strings.recapUnitHours
        val minute = strings.recapUnitMinutes

        assertEquals("0$minute", formatBreakdownDuration(0L, number, strings))
        assertEquals("<1$minute", formatBreakdownDuration(59_999L, number, strings))
        assertEquals("1$minute", formatBreakdownDuration(60_000L, number, strings))
        assertEquals("59$minute", formatBreakdownDuration(3_599_999L, number, strings))
        assertEquals("1$hour 0$minute", formatBreakdownDuration(3_600_000L, number, strings))
    }

    @Test
    fun durationUsesTheDigitsOfTheLocale() {
        val arabic = LevyraStrings.all().first { it.code == "ar" }
        val digits = NumberFormat.getIntegerInstance(Locale.forLanguageTag("ar-EG-u-nu-arab"))

        assertEquals(
            "٣${arabic.recapUnitHours} ٧${arabic.recapUnitMinutes}",
            formatBreakdownDuration((3 * 60 + 7) * 60_000L, digits, arabic)
        )
        assertEquals("<١${arabic.recapUnitMinutes}", formatBreakdownDuration(5_000L, digits, arabic))
    }
}

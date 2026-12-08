package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.LevyraLanguageCatalog

internal object LevyraPluralRules {
    const val ZERO = 0
    const val ONE = 1
    const val TWO = 2
    const val FEW = 3
    const val MANY = 4
    const val OTHER = 5

    fun select(code: String, count: Int): Int {
        val n = count.coerceAtLeast(0)
        val mod10 = n % 10
        val mod100 = n % 100
        return when (LevyraLanguageCatalog.translationCode(code)) {
            "ar" -> when {
                n == 0 -> ZERO
                n == 1 -> ONE
                n == 2 -> TWO
                mod100 in 3..10 -> FEW
                mod100 in 11..99 -> MANY
                else -> OTHER
            }
            "pl" -> when {
                n == 1 -> ONE
                mod10 in 2..4 && mod100 !in 12..14 -> FEW
                else -> MANY
            }
            "ru", "uk", "hr", "sr" -> when {
                mod10 == 1 && mod100 != 11 -> ONE
                mod10 in 2..4 && mod100 !in 12..14 -> FEW
                else -> MANY
            }
            "cs", "sk" -> when {
                n == 1 -> ONE
                n in 2..4 -> FEW
                else -> OTHER
            }
            "ro" -> when {
                n == 1 -> ONE
                n == 0 || mod100 in 1..19 -> FEW
                else -> OTHER
            }
            "he" -> when (n) {
                1 -> ONE
                2 -> TWO
                else -> OTHER
            }
            "fr", "hi", "bn", "fa", "gu", "mr" -> if (n == 1) ONE else OTHER
            "ja", "ko", "zh", "zh-Hant", "vi", "th", "id", "ms", "tr" -> OTHER
            else -> if (n == 1) ONE else OTHER
        }
    }
}

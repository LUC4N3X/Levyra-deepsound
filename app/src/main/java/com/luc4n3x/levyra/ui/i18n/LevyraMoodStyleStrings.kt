package com.luc4n3x.levyra.ui.i18n

import com.luc4n3x.levyra.domain.MoodStyle

class MoodStyleCopy internal constructor(private val values: List<String>) {
    val title: String get() = values[0]
    val mixed: String get() = values[1]
    val hint: String get() = values[2]
    val loading: String get() = values[3]
    val empty: String get() = values[4]
    val tone: String get() = values[5]
    val toneLow: String get() = values[6]
    val toneHigh: String get() = values[7]
    val toneHint: String get() = values[8]
    val pointDescription: String get() = values[9]
    val groupToggle: String get() = values[10]
    val groupClear: String get() = values[11]

    fun name(style: MoodStyle): String = values[FIXED_ENTRIES + style.ordinal]

    internal companion object {
        const val FIXED_ENTRIES = 12
    }
}

internal fun moodStyleCopy(code: String): MoodStyleCopy =
    LevyraL10n.app(code).memo("mood_style") { p ->
        MoodStyleCopy(
            values = p.list("mood_style_values")
        )
    }

internal fun moodStyleLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

internal fun moodStyleRawEntries(code: String): List<String> = LevyraL10n.app(code).list("mood_style_values")

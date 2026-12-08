package com.luc4n3x.levyra.ui.i18n

internal data class SleepTimerCopy(
    val chooseDuration: String,
    val endsAt: String,
    val active: String,
    val minuteUnit: String,
    val fadeActive: String
) {
    val addFifteen: String get() = "+15 $minuteUnit"
}

internal fun sleepTimerCopy(code: String): SleepTimerCopy =
    LevyraL10n.app(code).memo("sleep_timer") { p ->
        SleepTimerCopy(
            chooseDuration = p["sleep_timer_choose_duration"],
            endsAt = p["sleep_timer_ends_at"],
            active = p["sleep_timer_active"],
            minuteUnit = p["sleep_timer_minute_unit"],
            fadeActive = p["sleep_timer_fade_active"]
        )
    }

internal fun sleepTimerLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

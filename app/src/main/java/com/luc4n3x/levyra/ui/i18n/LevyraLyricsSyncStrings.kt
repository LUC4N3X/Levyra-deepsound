package com.luc4n3x.levyra.ui.i18n

internal data class LyricsSyncCopy(
    val title: String,
    val hint: String,
    val earlierAction: String,
    val laterAction: String,
    private val earlierStateTemplate: String,
    private val laterStateTemplate: String,
    val inSync: String,
    val trackScope: String,
    val trackScopeHint: String,
    val deviceScope: String,
    val deviceScopeHint: String,
    val manualLabel: String,
    val apply: String,
    val invalidInput: String,
    val advanced: String
) {
    fun earlierState(value: String): String = earlierStateTemplate.replace("{value}", value)

    fun laterState(value: String): String = laterStateTemplate.replace("{value}", value)
}

internal fun lyricsSyncCopy(code: String): LyricsSyncCopy =
    LevyraL10n.app(code).memo("lyrics_sync") { p ->
        LyricsSyncCopy(
            title = p["lyrics_sync_title"],
            hint = p["lyrics_sync_hint"],
            earlierAction = p["lyrics_sync_earlier_action"],
            laterAction = p["lyrics_sync_later_action"],
            earlierStateTemplate = p["lyrics_sync_earlier_state_template"],
            laterStateTemplate = p["lyrics_sync_later_state_template"],
            inSync = p["lyrics_sync_in_sync"],
            trackScope = p["lyrics_sync_track_scope"],
            trackScopeHint = p["lyrics_sync_track_scope_hint"],
            deviceScope = p["lyrics_sync_device_scope"],
            deviceScopeHint = p["lyrics_sync_device_scope_hint"],
            manualLabel = p["lyrics_sync_manual_label"],
            apply = p["lyrics_sync_apply"],
            invalidInput = p["lyrics_sync_invalid_input"],
            advanced = p["lyrics_sync_advanced"]
        )
    }

internal fun lyricsSyncLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

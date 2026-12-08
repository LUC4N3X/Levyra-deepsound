package com.luc4n3x.levyra.ui.i18n

enum class SettingsHubText {
    Studios, StudiosHint, Appearance, Listening, Library, Accounts, System,
    Content, Advanced, Style, Gestures, Video, QualityAndLocation, WhenToDownload, ManualBackup, ProfileAndTaste
}

class SettingsHubCopy internal constructor(private val texts: Map<SettingsHubText, String>) {

    operator fun get(key: SettingsHubText): String = texts.getValue(key)

}

internal val LevyraStrings.settingsHubCopy: SettingsHubCopy
    get() = LevyraL10n.app(code).memo("settings_hub") { p ->
        SettingsHubCopy(SettingsHubText.entries.associateWith { p[LevyraL10n.camelToXmlKey("settings_hub", it.name)] })
    }

internal fun settingsHubLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

internal fun settingsHubIncompleteLocalizationCodes(): Set<String> = emptySet()

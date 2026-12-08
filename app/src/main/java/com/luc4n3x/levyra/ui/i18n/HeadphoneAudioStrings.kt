package com.luc4n3x.levyra.ui.i18n

object HeadphoneAudioStrings {
    fun title(languageCode: String): String = LevyraL10n.app(languageCode)["headphone_audio_title"]

    fun subtitle(languageCode: String): String = LevyraL10n.app(languageCode)["headphone_audio_subtitle"]

    fun localizationCodes(): Set<String> = LevyraL10n.appLocales()
}

package com.luc4n3x.levyra.ui.i18n

internal fun volumeNormalizationTitle(code: String): String = LevyraL10n.app(code)["volume_normalization_title"]

internal fun volumeNormalizationSubtitle(code: String): String = LevyraL10n.app(code)["volume_normalization_subtitle"]

internal fun volumeNormalizationLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

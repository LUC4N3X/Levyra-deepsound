package com.luc4n3x.levyra.ui.i18n

internal fun settingsFooterLegalInformation(code: String): String =
    LevyraL10n.app(code)["settings_footer_legal_information"]

internal fun settingsFooterLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

internal fun settingsFooterExitApplication(code: String): String =
    LevyraL10n.app(code)["settings_footer_exit_application"]

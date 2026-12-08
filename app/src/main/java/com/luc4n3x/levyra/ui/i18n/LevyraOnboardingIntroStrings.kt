package com.luc4n3x.levyra.ui.i18n

internal data class OnboardingIntroDiscoveryCopy(val title: String, val body: String)

internal object LevyraOnboardingIntroStrings {
    fun forCode(code: String): OnboardingIntroDiscoveryCopy =
        LevyraL10n.app(code).memo("onboarding_intro") { p ->
            OnboardingIntroDiscoveryCopy(
                title = p["onboarding_intro_title"],
                body = p["onboarding_intro_body"]
            )
        }
}

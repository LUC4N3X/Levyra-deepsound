package com.luc4n3x.levyra.ui.i18n

internal data class OnboardingYoutubeMusicCopy(
    val title: String,
    val body: String,
    val optionalTitle: String,
    val optionalBody: String,
    val secureTitle: String,
    val secureBody: String,
    val connect: String,
    val skip: String,
    val connectedTitle: String,
    val connectedBody: String,
    val login: String,
    val checking: String,
    val retry: String,
    val networkError: String,
    val signInError: String,
    val genericError: String,
    val announceTitle: String
)

internal object LevyraOnboardingYoutubeMusicStrings {
    fun forCode(code: String): OnboardingYoutubeMusicCopy =
        LevyraL10n.app(code).memo("onboarding_youtube_music") { p ->
            OnboardingYoutubeMusicCopy(
                title = p["onboarding_youtube_music_title"],
                body = p["onboarding_youtube_music_body"],
                optionalTitle = p["onboarding_youtube_music_optional_title"],
                optionalBody = p["onboarding_youtube_music_optional_body"],
                secureTitle = p["onboarding_youtube_music_secure_title"],
                secureBody = p["onboarding_youtube_music_secure_body"],
                connect = p["onboarding_youtube_music_connect"],
                skip = p["onboarding_youtube_music_skip"],
                connectedTitle = p["onboarding_youtube_music_connected_title"],
                connectedBody = p["onboarding_youtube_music_connected_body"],
                login = p["onboarding_youtube_music_login"],
                checking = p["onboarding_youtube_music_checking"],
                retry = p["onboarding_youtube_music_retry"],
                networkError = p["onboarding_youtube_music_network_error"],
                signInError = p["onboarding_youtube_music_sign_in_error"],
                genericError = p["onboarding_youtube_music_generic_error"],
                announceTitle = p["onboarding_youtube_music_announce_title"]
            )
        }
}

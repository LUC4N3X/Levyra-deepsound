package com.luc4n3x.levyra.ui.i18n

enum class YoutubeMusicLinkText {
    Subtitle, SignedOutTitle, SignedOutBody, Recommended,
    PhoneMethod, PhoneMethodDesc, BrowserMethod, BrowserMethodDesc,
    QrTitle, QrStep1, QrStep2, QrStep3, QrExpires, NewCode,
    Waiting, PhoneConnected, SigningIn, SignedInAs, Expired, NoNetwork, OpenFailed, InvalidCode, SignInFailed, FirewallHint,
    BrowserTitle, BrowserBody, BrowserEmpty, BrowserProtected, BrowserWindow, BrowserNotSignedIn, BrowserFailed,
    SignIn, Active, UseAccount, SignOut, SignOutBody, AddAccount, Close, Cancel, Retry,
    SignInComputer, SignInComputerDesc, ScanPrompt, Connecting, ConfirmTitle, ConfirmBody, SentTo, Unreachable, Refused, NotSignedIn,
    ScanInvalid, CameraUnavailable
}

class YoutubeMusicLinkCopy internal constructor(private val texts: Map<YoutubeMusicLinkText, String>) {
    operator fun get(key: YoutubeMusicLinkText): String = texts.getValue(key)

    fun format(key: YoutubeMusicLinkText, name: String = "", time: String = ""): String =
        get(key).replace("{name}", name).replace("{time}", time)
}

internal val LevyraStrings.youtubeMusicLinkCopy: YoutubeMusicLinkCopy
    get() = LevyraL10n.app(code).memo("youtube_music_link") { p ->
        YoutubeMusicLinkCopy(YoutubeMusicLinkText.entries.associateWith { p[LevyraL10n.camelToXmlKey("youtube_music_link", it.name)] })
    }

internal fun youtubeMusicLinkLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

internal fun youtubeMusicLinkCompleteLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

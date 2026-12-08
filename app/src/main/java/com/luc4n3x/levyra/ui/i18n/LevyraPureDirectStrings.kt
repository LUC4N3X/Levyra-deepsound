package com.luc4n3x.levyra.ui.i18n

import androidx.compose.runtime.Composable
import java.util.Locale

internal data class PureDirectActions(val enable: String, val disable: String)

internal fun pureDirectActions(code: String): PureDirectActions =
    LevyraL10n.app(code).memo("pure_direct_actions") { p ->
        PureDirectActions(
            enable = p["pure_direct_actions_enable"],
            disable = p["pure_direct_actions_disable"]
        )
    }

internal enum class PureDirectCopy {
    TITLE,
    CONNECTED,
    NO_DAC,
    PERMISSION,
    PROBING,
    REQUESTED,
    DENIED,
    DISCONNECTED,
    INCOMPATIBLE,
    FAILED,
    DIAGNOSTICS,
    STANDARD,
    DIRECT,
    REFRESH,
    TEST_RATES,
    TONE,
    TONE_CONFIRM,
    CANCEL,
    REPORT,
    GITHUB,
    REPORT_FAILED,
    REPORT_EXPORTED,
    REPORT_CLIPBOARD,
    VERSION,
    SOURCE,
    OUTPUT,
    DECODED,
    EFFECTIVE,
    HZ,
    BITS,
    JOIN,
    RANGE,
    RATES,
    CLOCK,
    FEEDBACK_LOCKED,
    FEEDBACK_PENDING,
    NOMINAL,
    BUFFER,
    FRAMES,
    UNDERRUNS,
    PACKETS,
    TIMEOUTS,
    FEEDBACK_REJECTED,
    PCM,
    VERIFIED,
    UNVERIFIED,
    HARDWARE,
    DRIVER,
    ERROR,
    VOLUME,
    READ_VOLUME,
    VOLUME_VALUE,
    NOT_AVAILABLE,
    INCREASE,
    DECREASE,
    RATE_PASS,
    RATE_FAILED,
    TONE_PASS,
    TONE_FAILED,
    PENDING_FORMAT,
    GITHUB_UNAVAILABLE
}

internal fun localizedPureDirectCopy(copy: PureDirectCopy, language: String): String =
    LevyraL10n.app(language)[LevyraL10n.camelToXmlKey("pure_direct_copy", copy.name)]

@Composable
internal fun pureDirectString(copy: PureDirectCopy, vararg arguments: Any): String {
    val language = LocalLevyraStrings.current.code
    val value = localizedPureDirectCopy(copy, language)
    return if (arguments.isEmpty()) value else String.format(Locale.forLanguageTag(language), value, *arguments)
}

package com.luc4n3x.levyra.ui.i18n

import androidx.compose.runtime.Composable
import java.util.Locale

internal enum class PureDirectNativeCopy {
    NO_OUTPUT,
    NO_WIRED,
    OUTPUT_DEVICE,
    OUTPUT_WIRED,
    OUTPUT_LINE,
    REQUESTED_PATH,
    OBTAINED_PATH,
    OBTAINED_BIT_PERFECT,
    OBTAINED_DIRECT,
    OBTAINED_MIXER,
    OBTAINED_UNKNOWN,
    DIRECT_PROFILE,
    DECLARED,
    NOT_DECLARED,
    UNKNOWN,
    BIT_PERFECT,
    BIT_PERFECT_APPLIED,
    BIT_PERFECT_NOT_OFFERED,
    BIT_PERFECT_REJECTED,
    BIT_PERFECT_REQUIRES,
    RESAMPLING,
    RESAMPLING_NONE,
    RESAMPLING_LIKELY,
    RESAMPLING_MATCH,
    ROUTED,
    ROUTED_OTHER,
    DSP_BYPASSED,
    FALLBACK_FORMAT,
    FALLBACK_ERROR,
    FALLBACK_BLOCKED,
    FALLBACK_DISCONNECTED,
    DECLARED_CAPS,
    NOT_REPORTED,
    SYSTEM,
    HAL_HIDDEN,
    FLOAT,
    NATIVE_NOTE,
    PATH_USB,
    PATH_NATIVE,
    PATH_RELAY,
    DSP,
    HAL,
    FALLBACK
}

internal fun localizedPureDirectNativeCopy(copy: PureDirectNativeCopy, language: String): String =
    LevyraL10n.app(language)[LevyraL10n.camelToXmlKey("pure_direct_native", copy.name)]

@Composable
internal fun pureDirectNativeString(copy: PureDirectNativeCopy, vararg arguments: Any): String {
    val language = LocalLevyraStrings.current.code
    val value = localizedPureDirectNativeCopy(copy, language)
    return if (arguments.isEmpty()) value else String.format(Locale.forLanguageTag(language), value, *arguments)
}

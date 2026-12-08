package com.luc4n3x.levyra.ui.i18n

private val networkOverlayKeys: Set<String> = linkedSetOf(
    "networkTitle",
    "networkSubtitle",
    "networkDns",
    "networkDnsSystem",
    "networkDnsCustom",
    "networkCustomDohUrl",
    "networkProxy",
    "networkProxyDisabled",
    "networkProxyHost",
    "networkProxyPort",
    "networkProxyAuthentication",
    "networkProxyUsername",
    "networkProxyPassword",
    "networkBypassStreams",
    "networkBypassStreamsSubtitle",
    "networkRestrictedCompatibility",
    "networkRestrictedCompatibilitySubtitle",
    "networkByeDpi",
    "networkByeDpiSubtitle",
    "networkYoutubeRegionProfile",
    "networkYoutubeRegionProfileSubtitle",
    "networkTest",
    "networkTestSuccess",
    "networkTestDnsFailed",
    "networkTestProxyAuthFailed",
    "networkTestTimeout",
    "networkTestRefused",
    "networkTestTls",
    "networkTestInvalid",
    "networkTestUnknown",
    "networkErrorProxyHost",
    "networkErrorProxyPort",
    "networkErrorProxyCredentials",
    "networkErrorDohUrl",
    "networkApplied"
)

internal fun networkLocalizationEntries(code: String): Map<String, String> =
    coreOverlayEntries(code, networkOverlayKeys)

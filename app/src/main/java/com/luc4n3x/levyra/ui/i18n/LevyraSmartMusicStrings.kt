package com.luc4n3x.levyra.ui.i18n

enum class SmartMusicText {
    MoodTitle, MoodSubtitle, MoodEntry, MoodCalm, MoodIntense,
    MoodPresetSunrise, MoodPresetWindDown, MoodPresetSummit, MoodPresetWave, MoodPresetSteady, MoodSongs, MoodGenerating, MoodLoading,
    MoodEmpty, MoodError, MoodPlay, MoodQueue, MoodSave, MoodSaved, MoodSaveFailed, MoodRegenerate,
    MoodPin, MoodUnpin, MoodExclude, MoodFit, MoodEvidence, MoodEvidenceNone, MoodEstimated, MoodShortfall,
    MoodCurveDescription, MoodRaise, MoodLower, MoodClose, MoodKept, BubbleNear,
    BubbleNearHint, BubbleAdventurous, BubbleAdventurousHint, BubbleOut, BubbleOutHint, BubbleExplore, BubbleAnywhere, BubbleCountry,
    BubbleScene, BubbleDecade, BubbleCity, BubbleCityHint, BubbleCityGo, BubbleDistance, BubbleAttribution,
    ReasonSecondHop, ReasonScene, ReasonCountry, ReasonDecade, ReasonCity, ResumeTitle, ResumeSubtitle, ResumeGentle,
    ResumeBalanced, ResumeGenerous, ResumeMinPause, ResumeAfter, ResumeBack, ResumeNote, AdaptiveTitle, AdaptiveSubtitle,
    AdaptiveExperimental, AdaptiveConsentTitle, AdaptiveConsentBody, AdaptiveConsentAllow, AdaptiveConsentCancel, AdaptiveSensitivity, AdaptiveLow, AdaptiveBalanced,
    AdaptiveHigh, AdaptiveMaxBoost, AdaptiveLevelNow, AdaptiveReference, AdaptiveBoostNow, AdaptiveRelativeNote, AdaptiveHeadphonesNote, AdaptiveHistory,
    AdaptiveGrant, AdaptiveNotificationText, AdaptiveNotificationStop, CondOff, CondWaiting, CondCalibrating, CondListening, CondAdapting,
    CondSpeaker, CondBleed, CondUnstable, CondOverload, CondSilent, CondPermission, CondUnavailable,
    ToneMelancholy, ToneCalm, ToneTender, ToneBrooding, ToneFlowing, ToneWarm, ToneTense, ToneDriving, ToneEuphoric, ArcTarget, ArcSongs, ArcPeak
}

class SmartMusicCopy internal constructor(private val values: List<String>) {
    operator fun get(key: SmartMusicText): String = values[key.ordinal]
}

internal fun smartMusicCopy(code: String): SmartMusicCopy =
    LevyraL10n.app(code).memo("smart_music") { p ->
        SmartMusicCopy(SmartMusicText.entries.map { p[LevyraL10n.camelToXmlKey("smart_music", it.name)] })
    }

internal fun smartMusicLocalizationCodes(): Set<String> = LevyraL10n.appLocales()

internal fun smartMusicRawEntries(code: String): List<String> = smartMusicCopy(code).let { copy -> SmartMusicText.entries.map { copy[it] } }

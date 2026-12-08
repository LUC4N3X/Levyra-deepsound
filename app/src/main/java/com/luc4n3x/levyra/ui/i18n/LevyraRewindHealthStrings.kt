package com.luc4n3x.levyra.ui.i18n

enum class MusicExperienceText {
    RewindSubtitle, Chapters, Coverage, Private, HealthTitle, HealthSubtitle,
    Scan, Issues, Repair, RepairBody, Missing, Empty, Unreadable, Incomplete,
    Permission, Unavailable, ScanHint, ActiveDays
}

fun LevyraStrings.musicExperience(key: MusicExperienceText): String =
    LevyraL10n.app(code)[LevyraL10n.camelToXmlKey("music_experience", key.name)]

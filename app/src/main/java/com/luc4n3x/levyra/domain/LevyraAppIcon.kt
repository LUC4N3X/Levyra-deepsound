package com.luc4n3x.levyra.domain

enum class LevyraAppIconFamily { Signature, Minimal, Tones }

enum class LevyraAppIcon(val id: String, val family: LevyraAppIconFamily) {
    Aurora("aurora", LevyraAppIconFamily.Signature),
    Midnight("midnight", LevyraAppIconFamily.Signature),
    Daylight("daylight", LevyraAppIconFamily.Signature),
    Onyx("onyx", LevyraAppIconFamily.Minimal),
    Porcelain("porcelain", LevyraAppIconFamily.Minimal),
    Graphite("graphite", LevyraAppIconFamily.Minimal),
    Ocean("ocean", LevyraAppIconFamily.Tones),
    Forest("forest", LevyraAppIconFamily.Tones),
    Ember("ember", LevyraAppIconFamily.Tones),
    Rose("rose", LevyraAppIconFamily.Tones),
    Violet("violet", LevyraAppIconFamily.Tones),
    Gold("gold", LevyraAppIconFamily.Tones);

    val isDefault: Boolean get() = this == Default

    companion object {
        val Default: LevyraAppIcon = Aurora

        fun fromId(id: String?): LevyraAppIcon = entries.firstOrNull { it.id == id } ?: Default
    }
}

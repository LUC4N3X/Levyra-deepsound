package com.luc4n3x.levyra.domain

enum class LevyraAppIconFamily { Signature, Minimal, Tones }

class LevyraAppIconTint(
    val glyphStart: Long,
    val glyphEnd: Long,
    val backgroundStart: Long,
    val backgroundEnd: Long
) {
    fun logoColors(darkSurface: Boolean): Pair<Long, Long> {
        val glyphBrighter = luminance(glyphStart) >= luminance(backgroundStart)
        return if (glyphBrighter == darkSurface) glyphStart to glyphEnd else backgroundStart to backgroundEnd
    }

    private fun luminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val value = ((argb shr shift) and 0xFF) / 255.0
            return if (value <= 0.03928) value / 12.92 else Math.pow((value + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }
}

enum class LevyraAppIcon(val id: String, val family: LevyraAppIconFamily, val tint: LevyraAppIconTint? = null) {
    Aurora("aurora", LevyraAppIconFamily.Signature),
    Midnight("midnight", LevyraAppIconFamily.Signature),
    Daylight("daylight", LevyraAppIconFamily.Signature),
    Onyx("onyx", LevyraAppIconFamily.Minimal, LevyraAppIconTint(0xFFF4F4F6, 0xFFF4F4F6, 0xFF1E1E22, 0xFF0C0C0E)),
    Porcelain("porcelain", LevyraAppIconFamily.Minimal, LevyraAppIconTint(0xFF17171B, 0xFF17171B, 0xFFFFFFFF, 0xFFECECEE)),
    Graphite("graphite", LevyraAppIconFamily.Minimal, LevyraAppIconTint(0xFFECECF0, 0xFFECECF0, 0xFF4A4B52, 0xFF2C2D32)),
    Ocean("ocean", LevyraAppIconFamily.Tones, LevyraAppIconTint(0xFFBFE6FF, 0xFF7CC4F5, 0xFF123A5E, 0xFF071A2E)),
    Forest("forest", LevyraAppIconFamily.Tones, LevyraAppIconTint(0xFFC8F2D6, 0xFF86D6A3, 0xFF17402B, 0xFF0A1F14)),
    Ember("ember", LevyraAppIconFamily.Tones, LevyraAppIconTint(0xFFFFD9C2, 0xFFFF9F70, 0xFF5A2210, 0xFF260C05)),
    Rose("rose", LevyraAppIconFamily.Tones, LevyraAppIconTint(0xFFFFD6E4, 0xFFFF94B8, 0xFF5A1832, 0xFF280916)),
    Violet("violet", LevyraAppIconFamily.Tones, LevyraAppIconTint(0xFFE4DAFF, 0xFFB49CFF, 0xFF3A2378, 0xFF150B33)),
    Gold("gold", LevyraAppIconFamily.Tones, LevyraAppIconTint(0xFFFBE3A6, 0xFFC8913A, 0xFF1C1A17, 0xFF0A0908));

    val isDefault: Boolean get() = this == Default

    companion object {
        val Default: LevyraAppIcon = Aurora

        fun fromId(id: String?): LevyraAppIcon = entries.firstOrNull { it.id == id } ?: Default
    }
}

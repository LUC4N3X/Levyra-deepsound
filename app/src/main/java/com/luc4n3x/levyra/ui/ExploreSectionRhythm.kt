package com.luc4n3x.levyra.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.ui.components.levyraCalmHome
import com.luc4n3x.levyra.ui.i18n.HomeSubtitle
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.homeSectionSubtitles
import com.luc4n3x.levyra.ui.theme.LevyraHomeDesign

private val ExploreLegacyLead = 14.dp
private val ExploreLegacyHeaderGap = 10.dp

@Composable
internal fun exploreSectionLead(): Dp = if (levyraCalmHome) LevyraHomeDesign.sectionLead(false) else ExploreLegacyLead

@Composable
internal fun exploreHeaderGap(): Dp = if (levyraCalmHome) LevyraHomeDesign.SectionGap else ExploreLegacyHeaderGap

@Composable
internal fun exploreOverline(subtitle: HomeSubtitle, fallback: String? = null): String? {
    if (!levyraCalmHome) return fallback
    val code = LocalLevyraStrings.current.code
    return remember(code, subtitle) { homeSectionSubtitles(code)[subtitle] }
}

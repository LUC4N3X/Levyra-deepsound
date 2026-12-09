package com.luc4n3x.levyra.ui.iconstudio

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.luc4n3x.levyra.ui.SettingsButton
import com.luc4n3x.levyra.ui.SettingsStudioEntry
import com.luc4n3x.levyra.ui.i18n.IconStudioText
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.iconStudioCopy
import com.luc4n3x.levyra.ui.theme.LevyraBlue

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun iconStudioEntry(context: Context, strings: LevyraStrings): SettingsStudioEntry =
    SettingsStudioEntry(
        id = "icon",
        title = strings.iconStudioCopy[IconStudioText.Title],
        icon = Icons.Rounded.Apps,
        accent = LevyraBlue,
        shape = MaterialShapes.Cookie4Sided
    ) {
        context.startActivity(IconStudioActivity.intent(context))
    }

@Composable
internal fun IconStudioSettingsButton() {
    val context = LocalContext.current
    val copy = LocalLevyraStrings.current.iconStudioCopy
    SettingsButton(icon = Icons.Rounded.Apps, title = copy[IconStudioText.Title], subtitle = copy[IconStudioText.Intro]) {
        context.startActivity(IconStudioActivity.intent(context))
    }
}

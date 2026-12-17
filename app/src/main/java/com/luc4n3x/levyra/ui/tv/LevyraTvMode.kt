package com.luc4n3x.levyra.ui.tv

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.luc4n3x.levyra.domain.LevyraTvMode

internal val LocalLevyraTvMode = staticCompositionLocalOf { false }

@Composable
internal fun LevyraTvModeProvider(mode: LevyraTvMode, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val active = remember(mode, context) { mode.activeOn(context.isTelevision()) }
    val focus = remember(active, view) { if (active) LevyraTvFocusStack(view) else null }
    CompositionLocalProvider(
        LocalLevyraTvMode provides active,
        LocalLevyraTvFocusStack provides focus,
        content = content
    )
}

internal fun Context.isTelevision(): Boolean {
    val uiMode = getSystemService(UiModeManager::class.java)?.currentModeType
    return uiMode == Configuration.UI_MODE_TYPE_TELEVISION ||
        packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
}

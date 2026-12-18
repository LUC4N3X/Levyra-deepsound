package com.luc4n3x.levyra.ui.tv

import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.LocalRippleThemeConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.RippleDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.luc4n3x.levyra.domain.LevyraTvMode
import com.luc4n3x.levyra.isTelevision
import com.luc4n3x.levyra.ui.components.LevyraTouchAndFocusIndication
import com.luc4n3x.levyra.ui.theme.LevyraBlack
import com.luc4n3x.levyra.ui.theme.LevyraText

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
        LocalIndication provides if (active) LevyraTouchAndFocusIndication else LocalIndication.current,
        LocalRippleThemeConfiguration provides
            if (active) RippleDefaults.InsetFocusRingThemeConfiguration else LocalRippleThemeConfiguration.current,
        LocalRippleConfiguration provides if (active) rememberFocusRingRipple() else LocalRippleConfiguration.current,
        content = content
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun rememberFocusRingRipple(): RippleConfiguration {
    val outer = LevyraText
    val inner = LevyraBlack
    return remember(outer, inner) {
        RippleConfiguration(focus = RippleConfiguration.Focus.InsetRing(outerStrokeColor = outer, innerStrokeColor = inner))
    }
}

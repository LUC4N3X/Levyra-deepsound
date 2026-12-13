package com.luc4n3x.levyra.ui.localmode

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf

internal val LocalLevyraLocalMode = compositionLocalOf { false }

internal val LocalLevyraLocalModeToggle = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

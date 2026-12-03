package com.luc4n3x.levyra.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.luc4n3x.levyra.ui.GlassBackdropState
import com.luc4n3x.levyra.ui.ProgressiveTopBlur
import com.luc4n3x.levyra.ui.TopBlurBandHeight

@Composable
internal fun LevyraScrolledTopBar(glass: GlassBackdropState, listState: LazyListState) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    ProgressiveTopBlur(glass, listState, Modifier.fillMaxWidth().height(statusBarTop + TopBlurBandHeight))
}

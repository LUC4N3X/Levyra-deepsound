package com.luc4n3x.levyra.desktop.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import com.luc4n3x.levyra.desktop.core.model.DesktopSettings
import com.luc4n3x.levyra.domain.animationDurationScale

internal class DesktopMotionScale : MotionDurationScale {
    private var current by mutableFloatStateOf(1f)

    override val scaleFactor: Float get() = current

    fun follow(settings: DesktopSettings) {
        current = animationDurationScale(systemScale = 1f, speed = settings.animationSpeed, enabled = settings.animationsEnabled)
    }
}

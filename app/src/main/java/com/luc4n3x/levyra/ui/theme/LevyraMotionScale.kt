package com.luc4n3x.levyra.ui.theme

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import com.luc4n3x.levyra.domain.DEFAULT_ANIMATION_SPEED
import com.luc4n3x.levyra.domain.animationDurationScale

internal class LevyraMotionScale(private val resolver: ContentResolver) : MotionDurationScale {
    @Volatile
    var speed: Float = DEFAULT_ANIMATION_SPEED

    private var systemScale by mutableFloatStateOf(readSystemScale())

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            systemScale = readSystemScale()
        }
    }

    override val scaleFactor: Float
        get() = animationDurationScale(systemScale, speed)

    fun start() {
        systemScale = readSystemScale()
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
    }

    fun stop() {
        resolver.unregisterContentObserver(observer)
    }

    private fun readSystemScale(): Float =
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
}

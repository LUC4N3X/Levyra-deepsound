package com.luc4n3x.levyra.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import com.luc4n3x.levyra.domain.FluidMotion
import com.luc4n3x.levyra.ui.player.PlayerBackgroundCorner
import com.luc4n3x.levyra.ui.player.playerBackgroundRecede
import com.luc4n3x.levyra.ui.player.playerMotionProgress
import com.luc4n3x.levyra.ui.theme.LevyraMotion

@Composable
internal fun rememberPushDepth(open: Boolean, animated: Boolean): State<Float> =
    animateFloatAsState(
        targetValue = if (open && animated) 1f else 0f,
        animationSpec = tween(FluidMotion.PushMillis, easing = LevyraMotion.Easings.AccelerateDecelerate),
        label = "pushDepth"
    )

internal fun Modifier.playerRecedeLayer(expansion: () -> Float, pushDepth: State<Float>): Modifier =
    graphicsLayer {
        val value = expansion()
        val recede = playerBackgroundRecede(value)
        val corner = playerMotionProgress(value)
        val push = pushDepth.value
        val depthScale = FluidMotion.pushDepthScale(push)
        alpha = recede.alpha * FluidMotion.pushDepthAlpha(push)
        compositingStrategy = CompositingStrategy.ModulateAlpha
        scaleX = recede.scaleX * depthScale
        scaleY = recede.scaleY * depthScale
        translationY = recede.offsetYFraction * size.height
        val rounding = maxOf(corner, push)
        clip = rounding > 0f
        shape = RoundedCornerShape(PlayerBackgroundCorner.toPx() * rounding)
    }

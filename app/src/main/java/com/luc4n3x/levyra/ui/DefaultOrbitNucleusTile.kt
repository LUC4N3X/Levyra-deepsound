package com.luc4n3x.levyra.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.domain.Track
import com.luc4n3x.levyra.ui.components.LevyraNowPlayingBadge
import com.luc4n3x.levyra.ui.components.LevyraPressScale
import com.luc4n3x.levyra.ui.components.LevyraUtilitySeed
import com.luc4n3x.levyra.ui.components.levyraPressable
import com.luc4n3x.levyra.ui.components.levyraUtilityColors
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings

private const val NUCLEUS_SPIN_MILLIS = 14_000

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DefaultOrbitNucleusTile(
    shape: Shape,
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isResolving: Boolean,
    onPlay: () -> Unit,
    onActions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalLevyraStrings.current
    val tone = levyraUtilityColors(LevyraUtilitySeed)
    val spin = isCurrent && isPlaying && !isResolving && LocalAnimationsEnabled.current
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(spin) {
        if (spin) {
            while (true) {
                rotation.animateTo(rotation.value + 360f, tween(NUCLEUS_SPIN_MILLIS, easing = LinearEasing))
                rotation.snapTo(rotation.value % 360f)
            }
        }
    }
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(tone.container)
            .levyraPressable(
                onClick = onPlay,
                pressedScale = LevyraPressScale.Tile,
                role = Role.Button,
                onLongClick = onActions,
                onLongClickLabel = strings.songOptions
            )
            .semantics { contentDescription = "${track.title}, ${track.artist}" },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(7.dp)
                .graphicsLayer { rotationZ = rotation.value }
                .clip(MaterialShapes.Cookie12Sided.toShape())
        ) {
            CoverImage(track = track, modifier = Modifier.fillMaxSize(), highRes = true)
        }
        if (isCurrent) {
            LevyraNowPlayingBadge(
                isPlaying = isPlaying,
                isResolving = isResolving,
                size = 28.dp,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
            )
        }
    }
}

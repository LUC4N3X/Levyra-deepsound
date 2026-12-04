package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp

@Composable
fun ArtworkHeaderBackdrop(
    artworkUrl: String,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val surface = MaterialTheme.colorScheme.surfaceContainerLowest
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
    ) {
        if (artworkUrl.isNotBlank()) {
            Artwork(
                url = artworkUrl,
                modifier = Modifier
                    .matchParentSize()
                    .blur(72.dp)
                    .alpha(0.7f),
                cornerRadius = 0.dp,
                iconSize = 0.dp
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Brush.verticalGradient(0f to surface.copy(alpha = 0.30f), 1f to surface.copy(alpha = 0.88f)))
            )
        }
        Box(modifier = Modifier.padding(20.dp), content = content)
    }
}

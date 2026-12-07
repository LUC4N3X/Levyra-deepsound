package com.luc4n3x.levyra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.domain.ArtistHit
import com.luc4n3x.levyra.ui.components.levyraCalmHome
import com.luc4n3x.levyra.ui.components.levyraMarquee
import com.luc4n3x.levyra.ui.components.levyraShimmer
import com.luc4n3x.levyra.ui.components.rememberLevyraAvatarPressShape
import com.luc4n3x.levyra.ui.theme.LevyraCardDesign
import com.luc4n3x.levyra.ui.theme.LevyraIsDefaultSkin
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.theme.LevyraType

private const val ARTIST_NAME_MARQUEE_DELAY = 3000
private val homeArtistCardWidth: Dp get() = if (LevyraIsDefaultSkin) 124.dp else 112.dp
private val homeArtistArtworkSize: Dp get() = if (LevyraIsDefaultSkin) 124.dp else 104.dp
private val homeArtistCaptionGap: Dp get() = if (LevyraIsDefaultSkin) LevyraCardDesign.CaptionTopGap else 9.dp

@Composable
internal fun ArtistHitShelfItem(
    artist: ArtistHit,
    onClick: () -> Unit,
    audience: String = "",
    reserveAudience: Boolean = false,
    artworkMotion: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val animations = LocalAnimationsEnabled.current
    val calm = levyraCalmHome
    val avatarShape = rememberLevyraAvatarPressShape(pressed = pressed, animated = animations)
    val artworkSize = homeArtistArtworkSize
    val transformSource = rememberCardTransformSource(artist.thumbnailUrl, artworkSize / 2)
    Column(
        modifier = Modifier
            .width(homeArtistCardWidth)
            .cardTransformTrigger(transformSource)
            .pressable(onClick = onClick, interactionSource = interaction),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(homeArtistCaptionGap)
    ) {
        Box(Modifier.size(artworkSize).cardTransformArtwork(transformSource).clip(avatarShape)) {
            StableRemoteArtwork(
                url = artist.thumbnailUrl,
                contentDescription = artist.name,
                modifier = Modifier.fillMaxSize().then(artworkMotion),
                contentScale = ContentScale.Crop,
                highRes = true
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (calm) LevyraCardDesign.CaptionLineGap else 4.dp)
        ) {
            Text(
                text = artist.name,
                color = LevyraText,
                style = LevyraType.cardTitle,
                textAlign = TextAlign.Center,
                maxLines = if (animations || calm) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().levyraMarquee(animations && !calm, ARTIST_NAME_MARQUEE_DELAY)
            )
            if (audience.isNotBlank() || reserveAudience) {
                ArtistAudienceText(text = audience, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
internal fun TrendingArtistLoadingItem() {
    Column(
        modifier = Modifier.width(homeArtistCardWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(homeArtistCaptionGap)
    ) {
        Box(
            modifier = Modifier
                .size(homeArtistArtworkSize)
                .clip(CircleShape)
                .levyraShimmer()
                .background(Color(0xFF0B0A14))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.68f)
                .height(14.dp)
                .clip(RoundedCornerShape(99.dp))
                .levyraShimmer()
                .background(Color(0xFF0B0A14))
        )
    }
}

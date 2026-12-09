package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import com.luc4n3x.levyra.domain.LevyraAppIcon
import com.luc4n3x.levyra.desktop.app.generated.resources.Res
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_daylight
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_ember
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_forest
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_gold
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_graphite
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_midnight
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_ocean
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_onyx
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_porcelain
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_rose
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_icon_violet
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_logo
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_mark
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.imageResource
import org.jetbrains.compose.resources.painterResource

@Composable
fun levyraIconPainter(): Painter = painterResource(Res.drawable.levyra)

@Composable
fun levyraAppIconPainter(icon: LevyraAppIcon): Painter = painterResource(appIconResource(icon))

private fun appIconResource(icon: LevyraAppIcon): DrawableResource = when (icon) {
    LevyraAppIcon.Aurora -> Res.drawable.levyra
    LevyraAppIcon.Midnight -> Res.drawable.levyra_icon_midnight
    LevyraAppIcon.Daylight -> Res.drawable.levyra_icon_daylight
    LevyraAppIcon.Onyx -> Res.drawable.levyra_icon_onyx
    LevyraAppIcon.Porcelain -> Res.drawable.levyra_icon_porcelain
    LevyraAppIcon.Graphite -> Res.drawable.levyra_icon_graphite
    LevyraAppIcon.Ocean -> Res.drawable.levyra_icon_ocean
    LevyraAppIcon.Forest -> Res.drawable.levyra_icon_forest
    LevyraAppIcon.Ember -> Res.drawable.levyra_icon_ember
    LevyraAppIcon.Rose -> Res.drawable.levyra_icon_rose
    LevyraAppIcon.Violet -> Res.drawable.levyra_icon_violet
    LevyraAppIcon.Gold -> Res.drawable.levyra_icon_gold
}

@Composable
fun levyraLogoPainter(): Painter = painterResource(Res.drawable.levyra_logo)

@Composable
fun levyraMarkPainter(): Painter {
    val image = imageResource(Res.drawable.levyra_mark)
    return remember(image) { BitmapPainter(image, filterQuality = FilterQuality.High) }
}

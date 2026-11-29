package com.luc4n3x.levyra.desktop.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import com.luc4n3x.levyra.desktop.app.generated.resources.Res
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_logo
import com.luc4n3x.levyra.desktop.app.generated.resources.levyra_mark
import org.jetbrains.compose.resources.imageResource
import org.jetbrains.compose.resources.painterResource

@Composable
fun levyraIconPainter(): Painter = painterResource(Res.drawable.levyra)

@Composable
fun levyraLogoPainter(): Painter = painterResource(Res.drawable.levyra_logo)

@Composable
fun levyraMarkPainter(): Painter {
    val image = imageResource(Res.drawable.levyra_mark)
    return remember(image) { BitmapPainter(image, filterQuality = FilterQuality.High) }
}

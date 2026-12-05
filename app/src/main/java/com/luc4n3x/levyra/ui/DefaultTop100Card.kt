package com.luc4n3x.levyra.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luc4n3x.levyra.ui.components.LevyraUtilitySeed
import com.materialkolor.hct.Hct

internal val DefaultTop100Width = 236.dp
private val DefaultTop100Shape = RoundedCornerShape(22.dp)
private const val DefaultTop100HueStep = 30.0

@Immutable
private data class DefaultVinylTones(val base: Color, val sleeve: Color, val label: Color)

private fun defaultVinylTones(global: Boolean, slot: Int): DefaultVinylTones {
    val seedHue = Hct.fromInt(LevyraUtilitySeed.toArgb()).hue
    val hue = if (global) seedHue else ((seedHue + (slot + 1) * DefaultTop100HueStep) % 360.0 + 360.0) % 360.0
    return DefaultVinylTones(
        base = Color(Hct.from(seedHue, 8.0, 12.0).toInt()),
        sleeve = Color(Hct.from(seedHue, 12.0, 17.0).toInt()),
        label = Color(Hct.from(hue, 38.0, 66.0).toInt())
    )
}

@Composable
internal fun DefaultTop100Card(label: String, date: String, mark: String, global: Boolean, slot: Int, modifier: Modifier = Modifier, travel: () -> Float = NoChartTravel) {
    val tones = remember(global, slot) { defaultVinylTones(global, slot) }
    Box(modifier.clip(DefaultTop100Shape).chartVinyl(tones.base, tones.sleeve, tones.label, travel)) {
        Column(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(ChartVinylSleeve)
                .padding(start = 16.dp, top = 16.dp, end = 10.dp, bottom = 14.dp)
        ) {
            Text(date, color = tones.label, fontSize = fixedSp(10f), fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp, maxLines = 1)
            Spacer(Modifier.weight(1f))
            Text(mark.uppercase(), color = Color.White.copy(alpha = 0.6f), fontSize = fixedSp(12f), fontWeight = FontWeight.Black, letterSpacing = 3.sp, maxLines = 1)
            Text(
                "100",
                color = Color.White,
                fontSize = fixedSp(44f),
                lineHeight = fixedSp(44f),
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.5).sp,
                maxLines = 1
            )
            Text(
                label,
                color = Color.White.copy(alpha = 0.9f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

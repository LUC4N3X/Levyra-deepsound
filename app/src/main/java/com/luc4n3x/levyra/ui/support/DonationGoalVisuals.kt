package com.luc4n3x.levyra.ui.support

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.data.donation.DonationGoal
import com.luc4n3x.levyra.data.donation.formatDonationPercent
import com.luc4n3x.levyra.data.donation.formatDonationUsd
import com.luc4n3x.levyra.ui.i18n.NewYearAnswers
import com.luc4n3x.levyra.ui.i18n.SupportDonationCopy
import com.luc4n3x.levyra.ui.i18n.supportDonationGoalProgress
import com.luc4n3x.levyra.ui.i18n.supportDonationGoalSupporters
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

internal val DonationHeart = Color(0xFFEA4AAA)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DonationGoalRing(
    goal: DonationGoal,
    languageTag: String,
    copy: SupportDonationCopy,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val progress = remember { Animatable(0f) }
    LaunchedEffect(goal.progress) {
        progress.animateTo(goal.progress, tween(durationMillis = 1_200, easing = FastOutSlowInEasing))
    }
    val burst = remember { Animatable(0f) }
    LaunchedEffect(goal.reached) {
        if (goal.reached) {
            burst.snapTo(0f)
            burst.animateTo(1f, tween(durationMillis = 1_800, easing = LinearEasing))
        }
    }
    val stroke = with(LocalDensity.current) { Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round) }
    val raised = formatDonationUsd(goal.raisedUsd, languageTag)
    val summary = supportDonationGoalProgress(languageTag, raised, formatDonationUsd(goal.goalUsd, languageTag))
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(168.dp)
                .donationConfetti({ burst.value }, DonationHeart)
                .semantics(mergeDescendants = true) {
                    contentDescription = "${copy.goalTitle}: $summary"
                    progressBarRangeInfo = ProgressBarRangeInfo(goal.progress, 0f..1f)
                },
            contentAlignment = Alignment.Center
        ) {
            CircularWavyProgressIndicator(
                progress = { progress.value },
                modifier = Modifier.fillMaxSize(),
                color = DonationHeart,
                trackColor = DonationHeart.copy(alpha = 0.16f),
                stroke = stroke,
                trackStroke = stroke
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = formatDonationPercent(goal, languageTag),
                    color = scheme.onSurface,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
                Text(
                    text = copy.goalTitle,
                    color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = if (goal.reached) copy.goalReached else summary,
            color = if (goal.reached) DonationHeart else scheme.onSurface,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${supportDonationGoalSupporters(languageTag, goal.supporters)} · ${copy.goalResets}",
            color = scheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DonationGoalBar(
    goal: DonationGoal,
    languageTag: String,
    copy: SupportDonationCopy,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val progress by animateFloatAsState(
        targetValue = goal.progress,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "donationGoalBar"
    )
    val summary = supportDonationGoalProgress(
        languageTag,
        formatDonationUsd(goal.raisedUsd, languageTag),
        formatDonationUsd(goal.goalUsd, languageTag)
    )
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {
            progressBarRangeInfo = ProgressBarRangeInfo(goal.progress, 0f..1f)
        },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (goal.reached) copy.goalReached else copy.goalTitle,
                color = if (goal.reached) DonationHeart else scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (goal.reached) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "$summary · ${formatDonationPercent(goal, languageTag)}",
                color = scheme.onSurface,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        LinearWavyProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
            color = DonationHeart,
            trackColor = DonationHeart.copy(alpha = 0.18f)
        )
    }
}

@Composable
internal fun NewYearHero(animated: Boolean, artwork: @Composable () -> Unit) {
    val reveal = remember { Animatable(if (animated) 0f else 1f) }
    LaunchedEffect(Unit) {
        reveal.animateTo(1f, tween(durationMillis = 2_600, easing = LinearEasing))
    }
    Box(
        modifier = Modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .aspectRatio(1.5f)
            .donationConfetti({ reveal.value }, DonationHeart)
            .clip(RoundedCornerShape(28.dp))
            .graphicsLayer {
                val zoom = 1.12f - 0.12f * FastOutSlowInEasing.transform(reveal.value)
                scaleX = zoom
                scaleY = zoom
            },
        propagateMinConstraints = true
    ) {
        artwork()
    }
}

@Composable
internal fun NewYearAnswerButtons(answers: NewYearAnswers, modifier: Modifier, onAnswer: () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Button(onClick = onAnswer, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(answers.donated, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
        TextButton(onClick = onAnswer, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(answers.declined, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

private class ConfettiPiece(
    val angle: Float,
    val speed: Float,
    val spin: Float,
    val width: Float,
    val height: Float,
    val tint: Int
)

private val confettiTints = listOf(Color(0xFF29ABE0), Color(0xFFFFDD00), Color(0xFF7C4DFF))

private val confettiPieces: List<ConfettiPiece> = Random(7).let { random ->
    List(32) {
        ConfettiPiece(
            angle = random.nextFloat() * 2f * PI.toFloat(),
            speed = 0.35f + random.nextFloat() * 0.4f,
            spin = random.nextFloat() * 3f - 1.5f,
            width = 5f + random.nextFloat() * 4f,
            height = 8f + random.nextFloat() * 5f,
            tint = random.nextInt(confettiTints.size + 1)
        )
    }
}

private fun Modifier.donationConfetti(progress: () -> Float, accent: Color): Modifier = drawWithContent {
    drawContent()
    val t = progress()
    if (t <= 0f || t >= 1f) return@drawWithContent
    val reach = size.minDimension
    val corner = CornerRadius(1.5.dp.toPx())
    val alpha = 1f - t
    confettiPieces.forEach { piece ->
        val distance = reach * piece.speed * t
        val x = center.x + cos(piece.angle) * distance
        val y = center.y + sin(piece.angle) * distance + reach * 0.8f * t * t
        val width = piece.width.dp.toPx()
        val height = piece.height.dp.toPx()
        val color = if (piece.tint == confettiTints.size) accent else confettiTints[piece.tint]
        rotate(degrees = piece.spin * 360f * t, pivot = Offset(x, y)) {
            drawRoundRect(
                color = color.copy(alpha = alpha),
                topLeft = Offset(x - width / 2f, y - height / 2f),
                size = Size(width, height),
                cornerRadius = corner
            )
        }
    }
}

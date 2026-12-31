package com.luc4n3x.levyra.ui.support

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil3.compose.AsyncImage
import com.luc4n3x.levyra.BuildConfig
import com.luc4n3x.levyra.R
import com.luc4n3x.levyra.data.donation.DONATION_GOAL_URL
import com.luc4n3x.levyra.data.donation.DonationGoal
import com.luc4n3x.levyra.data.donation.DonationGoalRepository
import com.luc4n3x.levyra.data.network.LevyraHttpClientFactory
import com.luc4n3x.levyra.ui.LocalAnimationsEnabled
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.NewYearAnswers
import com.luc4n3x.levyra.ui.i18n.SupportDonationCopy
import com.luc4n3x.levyra.ui.i18n.supportDonationCopy
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

private data class DonationChannel(
    val name: String,
    val url: String,
    val icon: ImageVector,
    val accent: Color
)

private val donationChannels = listOf(
    DonationChannel("Ko-fi", "https://ko-fi.com/luc4n3x", Icons.Rounded.LocalCafe, Color(0xFF29ABE0)),
    DonationChannel("Buy Me a Coffee", "https://buymeacoffee.com/luc4n3x", Icons.Rounded.Coffee, Color(0xFFFFDD00))
)

internal object DonationGoalSource {
    @Volatile
    private var instance: DonationGoalRepository? = null

    fun get(context: Context): DonationGoalRepository = instance ?: synchronized(this) {
        instance ?: DonationGoalRepository(
            client = LevyraHttpClientFactory.feeds(context.applicationContext).newBuilder()
                .connectTimeout(3, TimeUnit.SECONDS)
                .readTimeout(4, TimeUnit.SECONDS)
                .callTimeout(5, TimeUnit.SECONDS)
                .build(),
            url = if (BuildConfig.DONATION_GOAL_ENABLED) DONATION_GOAL_URL else "",
            userAgent = "LEVYRA/${BuildConfig.VERSION_NAME}",
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        ).also { instance = it }
    }
}

@Composable
internal fun rememberDonationGoal(): DonationGoal? {
    val context = LocalContext.current
    val repository = remember(context) { DonationGoalSource.get(context) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(repository, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { repository.keepFresh() }
    }
    val goal by repository.goal.collectAsState()
    return goal
}

@Composable
fun SupportDonationSettingsCard(
    languageCode: String,
    modifier: Modifier = Modifier
) {
    val copy = remember(languageCode) { supportDonationCopy(languageCode) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val goal = rememberDonationGoal()
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .clip(DonationCardShape)
            .background(DonationHeart.copy(alpha = 0.10f))
            .clickable(role = Role.Button, onClickLabel = copy.title) { sheetOpen = true }
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(DonationHeart.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.VolunteerActivism, contentDescription = null, tint = DonationHeart, modifier = Modifier.size(24.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = copy.title,
                color = scheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = copy.subtitle,
                color = scheme.onSurfaceVariant.copy(alpha = 0.88f),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (goal != null) {
                DonationGoalBar(goal, languageCode, copy, Modifier.padding(top = 8.dp))
            }
        }
    }
    if (sheetOpen) {
        SupportDonationSheet(copy, languageCode, goal) { sheetOpen = false }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SupportDonationSheet(
    copy: SupportDonationCopy,
    languageCode: String,
    goal: DonationGoal?,
    badge: String? = null,
    laterLabel: String? = null,
    newYearAnswers: NewYearAnswers? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val failure = remember(languageCode) { LevyraStrings.forCode(languageCode).cannotOpenExternalLink }
    val scheme = MaterialTheme.colorScheme
    val newYear = newYearAnswers != null
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetGesturesEnabled = !newYear,
        dragHandle = if (newYear) null else { { BottomSheetDefaults.DragHandle() } },
        properties = ModalBottomSheetProperties(
            shouldDismissOnBackPress = !newYear,
            shouldDismissOnClickOutside = !newYear
        ),
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
        )
    ) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, top = if (newYear) 24.dp else 0.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (badge != null) {
                Text(
                    text = badge,
                    color = DonationHeart,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(DonationHeart.copy(alpha = 0.14f))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                )
                Spacer(Modifier.height(18.dp))
            }
            if (newYear) {
                NewYearHero(animated = LocalAnimationsEnabled.current) {
                    AsyncImage(
                        model = R.drawable.new_year_hero,
                        contentDescription = null,
                        contentScale = ContentScale.Crop
                    )
                }
                Spacer(Modifier.height(20.dp))
            } else if (goal != null) {
                DonationGoalRing(goal, languageCode, copy)
                Spacer(Modifier.height(20.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .background(DonationHeart.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.VolunteerActivism, contentDescription = null, tint = DonationHeart, modifier = Modifier.size(36.dp))
                }
                Spacer(Modifier.height(16.dp))
            }
            Text(
                text = copy.title,
                color = scheme.onSurface,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = copy.body,
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                lineHeight = 21.sp,
                textAlign = TextAlign.Center
            )
            if (newYear && goal != null) {
                DonationGoalBar(goal, languageCode, copy, Modifier.padding(top = 18.dp))
            }
            Spacer(Modifier.height(22.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                donationChannels.forEach { channel ->
                    DonationChannelRow(channel = channel, detail = copy.oneTime) {
                        openDonationLink(context, channel.url, failure)
                    }
                }
            }
            if (laterLabel != null) {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(laterLabel, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
        }
        if (newYearAnswers != null) NewYearAnswerButtons(newYearAnswers, Modifier.padding(horizontal = 24.dp), onDismiss)
    }
}

@Composable
private fun DonationChannelRow(channel: DonationChannel, detail: String, onOpen: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(DonationRowShape)
            .background(scheme.surfaceContainerHigh)
            .clickable(role = Role.Button, onClickLabel = channel.name, onClick = onOpen)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(channel.accent.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(channel.icon, contentDescription = null, tint = channel.accent, modifier = Modifier.size(22.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(channel.name, color = scheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(detail, color = scheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(
            Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

private fun openDonationLink(context: Context, url: String, failureMessage: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        .onFailure { Toast.makeText(context, failureMessage, Toast.LENGTH_LONG).show() }
}

private val DonationCardShape = RoundedCornerShape(20.dp)
private val DonationRowShape = RoundedCornerShape(18.dp)

package com.luc4n3x.levyra.desktop.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.luc4n3x.levyra.data.donation.DonationGoal
import com.luc4n3x.levyra.data.donation.DonationGoalRepository
import com.luc4n3x.levyra.data.donation.DonationUpdatePrompt
import com.luc4n3x.levyra.desktop.app.AppInfo
import com.luc4n3x.levyra.desktop.app.ui.icons.LevyraIcons
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.SupportDonationCopy
import com.luc4n3x.levyra.ui.i18n.supportDonationCopy
import com.luc4n3x.levyra.ui.i18n.supportDonationUpdateBadge
import com.luc4n3x.levyra.ui.support.DonationGoalBar
import com.luc4n3x.levyra.ui.support.DonationGoalRing
import com.luc4n3x.levyra.ui.support.DonationHeart

private class DesktopDonationChannel(val name: String, val url: String, val accent: Color)

private val desktopDonationChannels = listOf(
    DesktopDonationChannel("Ko-fi", "https://ko-fi.com/luc4n3x", Color(0xFF29ABE0)),
    DesktopDonationChannel("Buy Me a Coffee", "https://buymeacoffee.com/luc4n3x", Color(0xFFFFDD00))
)

@Composable
internal fun DesktopSupportDonationCard(
    languageTag: String,
    repository: DonationGoalRepository,
    modifier: Modifier = Modifier
) {
    val copy = remember(languageTag) { supportDonationCopy(languageTag) }
    var dialogOpen by remember { mutableStateOf(false) }
    LaunchedEffect(repository) { repository.keepFresh() }
    val goal by repository.goal.collectAsState()
    val current = goal
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(DesktopDonationCardShape)
            .background(DonationHeart.copy(alpha = 0.10f))
            .clickable(role = Role.Button, onClickLabel = copy.title) {
                repository.requestRefresh()
                dialogOpen = true
            }
            .heightIn(min = 76.dp)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(DonationHeart.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(LevyraIcons.HeartFilled, contentDescription = null, tint = DonationHeart, modifier = Modifier.size(24.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = copy.title,
                color = scheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = copy.subtitle,
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (current != null) {
                DonationGoalBar(current, languageTag, copy, Modifier.padding(top = 8.dp))
            }
        }
    }
    if (dialogOpen) {
        DesktopSupportDonationDialog(copy, languageTag, current) { dialogOpen = false }
    }
}

@Composable
private fun DesktopSupportDonationDialog(
    copy: SupportDonationCopy,
    languageTag: String,
    goal: DonationGoal?,
    badge: String? = null,
    laterLabel: String? = null,
    onDismiss: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val scheme = MaterialTheme.colorScheme
    val linkFailure = remember(languageTag) { LevyraStrings.forCode(languageTag).cannotOpenExternalLink }
    var linkFailed by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = DesktopDonationDialogShape,
            color = scheme.surfaceContainerHigh,
            modifier = Modifier.width(440.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(28.dp),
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
                if (goal != null) {
                    DonationGoalRing(goal, languageTag, copy)
                    Spacer(Modifier.height(20.dp))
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
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    desktopDonationChannels.forEach { channel ->
                        DesktopDonationChannelRow(channel, copy.oneTime) {
                            linkFailed = runCatching { uriHandler.openUri(channel.url) }.isFailure
                        }
                    }
                }
                if (linkFailed) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = linkFailure,
                        color = scheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
                if (laterLabel != null) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(laterLabel, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopDonationChannelRow(channel: DesktopDonationChannel, detail: String, onOpen: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(DesktopDonationRowShape)
            .background(scheme.surfaceContainerHighest)
            .clickable(role = Role.Button, onClickLabel = channel.name, onClick = onOpen)
            .heightIn(min = 60.dp)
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
            Icon(LevyraIcons.HeartFilled, contentDescription = null, tint = channel.accent, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(channel.name, color = scheme.onSurface, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(detail, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(LevyraIcons.ArrowRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

private val DesktopDonationCardShape = RoundedCornerShape(20.dp)
private val DesktopDonationDialogShape = RoundedCornerShape(28.dp)
private val DesktopDonationRowShape = RoundedCornerShape(18.dp)

@Composable
internal fun DesktopDonationUpdatePrompt(
    languageTag: String,
    repository: DonationGoalRepository,
    seenVersion: String,
    onSeen: (String) -> Unit
) {
    val current = remember { AppInfo.version() }
    var visible by remember {
        mutableStateOf(
            !current.endsWith(DEVELOPMENT_VERSION_SUFFIX) &&
                DonationUpdatePrompt.shouldShow(seenVersion, current, existingUser = true)
        )
    }
    LaunchedEffect(current) {
        if (seenVersion != current) withContext(Dispatchers.IO) { onSeen(current) }
    }
    if (!visible) return
    LaunchedEffect(repository) { repository.keepFresh() }
    val goal by repository.goal.collectAsState()
    val copy = remember(languageTag) { supportDonationCopy(languageTag) }
    val badge = remember(languageTag, current) { supportDonationUpdateBadge(languageTag, current) }
    val later = remember(languageTag) { LevyraStrings.forCode(languageTag).later }
    DesktopSupportDonationDialog(
        copy = copy,
        languageTag = languageTag,
        goal = goal,
        badge = badge,
        laterLabel = later,
        onDismiss = { visible = false }
    )
}

private const val DEVELOPMENT_VERSION_SUFFIX = "-dev"

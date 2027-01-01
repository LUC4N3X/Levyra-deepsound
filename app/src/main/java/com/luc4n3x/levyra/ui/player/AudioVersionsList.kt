package com.luc4n3x.levyra.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.luc4n3x.levyra.domain.AudioVersion
import com.luc4n3x.levyra.domain.AudioVersionUiState
import com.luc4n3x.levyra.ui.i18n.AudioVersionCopy
import java.util.Locale

@Composable
internal fun AudioVersionsList(
    state: AudioVersionUiState,
    copy: AudioVersionCopy,
    onSelect: (String) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    LazyColumn(
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        item(key = "title") {
            Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(copy.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = scheme.onSurface, modifier = Modifier.semantics { heading() })
                Text(copy.explanation, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
        state.official?.let { official ->
            item(key = "official") {
                AudioVersionRow(official, official.videoId == state.selectedVideoId, copy.official) { onSelect(official.videoId) }
            }
        }
        items(state.versions, key = { it.videoId }) { version ->
            AudioVersionRow(
                version = version,
                selected = version.videoId == state.selectedVideoId,
                badge = copy.uncensored.takeIf { version.uncensored },
                onSelect = { onSelect(version.videoId) }
            )
        }
        if (state.loading) {
            item(key = "loading") { LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 16.dp)) }
        } else if (state.versions.isEmpty()) {
            item(key = "empty") {
                Text(
                    copy.empty,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun AudioVersionRow(version: AudioVersion, selected: Boolean, badge: String?, onSelect: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) scheme.secondaryContainer else scheme.surfaceContainer)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = 72.dp)
            .padding(10.dp)
    ) {
        Box(Modifier.width(92.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp)).background(scheme.surfaceContainerHighest)) {
            AsyncImage(
                model = version.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                version.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (badge != null) {
                Surface(shape = RoundedCornerShape(50), color = scheme.tertiaryContainer) {
                    Text(
                        badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                audioVersionDetails(version),
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        RadioButton(selected = selected, onClick = null)
    }
}

internal fun audioVersionDetails(version: AudioVersion): String = listOfNotNull(
    version.year?.let { "~$it" },
    version.durationMs.takeIf { it > 0L }?.let { String.format(Locale.ROOT, "%d:%02d", it / 60_000L, it / 1_000L % 60L) },
    version.channel.takeIf(String::isNotBlank)
).joinToString(" · ")

package com.luc4n3x.levyra.ui.settings

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luc4n3x.levyra.data.locallibrary.LocalLibraryRepository
import com.luc4n3x.levyra.data.locallibrary.LocalMediaStoreScanner
import com.luc4n3x.levyra.data.locallibrary.LocalModePolicy
import com.luc4n3x.levyra.ui.SettingsToggle
import com.luc4n3x.levyra.ui.i18n.LocalLevyraStrings
import com.luc4n3x.levyra.ui.i18n.localModeCopy
import com.luc4n3x.levyra.ui.theme.LevyraCyan
import com.luc4n3x.levyra.ui.theme.LevyraMuted
import com.luc4n3x.levyra.ui.theme.LevyraText
import com.luc4n3x.levyra.ui.theme.PrismDesign

@Composable
internal fun LocalModeSettingsPanel(
    onToggle: (Boolean) -> Unit = com.luc4n3x.levyra.ui.localmode.LocalLevyraLocalModeToggle.current
) {
    val context = LocalContext.current
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    val enabled by LocalModePolicy.enabled.collectAsStateWithLifecycle()
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            LocalLibraryRepository.get(context).refreshPermission()
        }
        onToggle(true)
    }
    SettingsToggle(
        icon = Icons.Rounded.PhoneAndroid,
        title = copy.title,
        subtitle = copy.subtitle,
        checked = enabled,
        onCheckedChange = { checked ->
            if (checked) {
                val permission = LocalMediaStoreScanner.requiredPermission()
                val granted = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    permissionLauncher.launch(permission)
                } else {
                    onToggle(true)
                }
            } else {
                onToggle(false)
            }
        }
    )
}

@Composable
internal fun LocalModeActiveSettingsBanner(
    onExitLocalMode: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val toggleLocalMode = com.luc4n3x.levyra.ui.localmode.LocalLevyraLocalModeToggle.current
    val exitAction = onExitLocalMode ?: { toggleLocalMode(false) }
    val strings = LocalLevyraStrings.current
    val copy = remember(strings.code) { localModeCopy(strings.code) }
    val scheme = MaterialTheme.colorScheme
    val corner = PrismDesign.surfaceCorner
    Surface(
        color = scheme.secondaryContainer.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.22f)),
        shape = RoundedCornerShape(corner),
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .semantics(mergeDescendants = true) {}
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = scheme.primary.copy(alpha = 0.16f),
                shape = RoundedCornerShape(PrismDesign.controlCorner),
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhoneAndroid,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.padding(9.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = copy.activeBannerTitle,
                    color = LevyraText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = copy.activeBannerSubtitle,
                    color = LevyraMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
            Switch(
                checked = true,
                onCheckedChange = { checked -> if (!checked) exitAction() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = scheme.onPrimary,
                    checkedTrackColor = LevyraCyan
                )
            )
        }
    }
}

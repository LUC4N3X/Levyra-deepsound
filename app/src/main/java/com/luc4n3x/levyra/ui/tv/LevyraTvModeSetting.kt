package com.luc4n3x.levyra.ui.tv

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tv
import com.luc4n3x.levyra.domain.LevyraInterfaceSettings
import com.luc4n3x.levyra.domain.LevyraTvMode
import com.luc4n3x.levyra.ui.SettingsChoiceRow
import com.luc4n3x.levyra.ui.i18n.LevyraL10n
import com.luc4n3x.levyra.ui.i18n.LevyraStrings

@Composable
internal fun tvModeSettingAvailable(interfaceSettings: LevyraInterfaceSettings): Boolean =
    LocalLevyraTvMode.current || interfaceSettings.tvMode != LevyraTvMode.Auto

internal fun LazyListScope.tvModeSettingItem(
    strings: LevyraStrings,
    interfaceSettings: LevyraInterfaceSettings,
    available: Boolean,
    onInterfaceSettings: (LevyraInterfaceSettings) -> Unit
) {
    if (!available) return
    item {
        val text = LevyraL10n.app(strings.code)
        SettingsChoiceRow(
            icon = Icons.Rounded.Tv,
            title = text["tv_mode_title"],
            subtitle = text["tv_mode_subtitle"],
            options = LevyraTvMode.entries.map { it.storageId to text["tv_mode_${it.storageId}"] },
            selected = interfaceSettings.tvMode.storageId,
            onSelect = { value -> onInterfaceSettings(interfaceSettings.copy(tvMode = LevyraTvMode.from(value))) }
        )
    }
}

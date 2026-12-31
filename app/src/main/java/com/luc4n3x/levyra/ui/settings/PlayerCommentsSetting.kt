package com.luc4n3x.levyra.ui.settings

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import com.luc4n3x.levyra.domain.LevyraInterfaceSettings
import com.luc4n3x.levyra.ui.SettingsToggle
import com.luc4n3x.levyra.ui.i18n.LevyraStrings
import com.luc4n3x.levyra.ui.i18n.playerCommentsSubtitle

internal fun LazyListScope.playerCommentsSettingItem(
    strings: LevyraStrings,
    interfaceSettings: LevyraInterfaceSettings,
    onInterfaceSettings: (LevyraInterfaceSettings) -> Unit
) {
    item {
        SettingsToggle(
            icon = Icons.Rounded.ChatBubbleOutline,
            title = strings.commentsLabel,
            subtitle = playerCommentsSubtitle(strings.code),
            checked = interfaceSettings.playerComments,
            onCheckedChange = { onInterfaceSettings(interfaceSettings.copy(playerComments = it)) }
        )
    }
}

package com.luc4n3x.levyra.desktop.app.ui.screens

import com.luc4n3x.levyra.desktop.core.storage.ContentFilterStore
import com.luc4n3x.levyra.domain.ListEntranceStyle
import com.luc4n3x.levyra.desktop.core.account.BrowserCookieImport
import com.luc4n3x.levyra.desktop.core.account.DesktopYoutubeMusicAccounts
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import com.luc4n3x.levyra.desktop.app.WindowsCaption
import com.luc4n3x.levyra.desktop.app.ui.components.CountryPicker
import com.luc4n3x.levyra.desktop.app.ui.components.EqualizerBars
import com.luc4n3x.levyra.desktop.app.ui.components.LanguagePicker
import com.luc4n3x.levyra.desktop.app.ui.components.LevyraChip
import com.luc4n3x.levyra.desktop.app.ui.components.LevyraOption
import com.luc4n3x.levyra.desktop.app.ui.components.LevyraOptionPicker
import com.luc4n3x.levyra.desktop.app.ui.components.ScrollableColumn
import com.luc4n3x.levyra.desktop.app.ui.components.tracksTextInputFocus
import com.luc4n3x.levyra.desktop.app.state.RelayController
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.collectAsState
import com.luc4n3x.levyra.desktop.app.ui.player.icon
import com.luc4n3x.levyra.feature.relay.RelayProtocol
import com.luc4n3x.levyra.ui.i18n.relayDeviceName
import com.luc4n3x.levyra.ui.i18n.relayNoTrusted
import com.luc4n3x.levyra.ui.i18n.relayRevoke
import com.luc4n3x.levyra.ui.i18n.relaySubtitle
import com.luc4n3x.levyra.ui.i18n.relayTitle
import com.luc4n3x.levyra.ui.i18n.relayTrusted
import com.luc4n3x.levyra.ui.i18n.relayVisible
import com.luc4n3x.levyra.ui.i18n.relayVisibleBody
import com.luc4n3x.levyra.desktop.app.ui.HiddenHomePlaylistsSettings
import com.luc4n3x.levyra.desktop.app.ui.i18n.LocalStrings
import com.luc4n3x.levyra.desktop.app.ui.theme.LocalAccentColor
import com.luc4n3x.levyra.desktop.app.util.Format
import com.luc4n3x.levyra.desktop.core.model.AppLanguage
import com.luc4n3x.levyra.desktop.core.model.AudioQuality
import com.luc4n3x.levyra.desktop.core.model.CollectionRef
import com.luc4n3x.levyra.desktop.core.model.DesktopSettings
import com.luc4n3x.levyra.desktop.core.model.EqualizerPreset
import com.luc4n3x.levyra.desktop.core.model.EqualizerSettings
import com.luc4n3x.levyra.desktop.core.model.PreferredCodec
import com.luc4n3x.levyra.desktop.core.model.ThemeMode
import com.luc4n3x.levyra.desktop.player.AudioOutputDevice
import com.luc4n3x.levyra.domain.HighQualityAudioMode
import com.luc4n3x.levyra.domain.LevyraAppIcon
import com.luc4n3x.levyra.ui.i18n.LevyraStrings as SharedStrings

@Composable
fun SettingsScreen(
    settings: DesktopSettings,
    spotifyLibrary: @Composable () -> Unit,
    dataDirectory: String,
    vlcStatus: String,
    appVersion: String,
    audioOutputDevices: List<AudioOutputDevice>,
    audioOutputDeviceMissing: Boolean,
    onUpdate: ((DesktopSettings) -> DesktopSettings) -> Unit,
    onBrowseVlc: () -> Unit,
    onVerifyVlc: () -> Unit,
    onOpenDataFolder: () -> Unit,
    onRefreshAudioOutputDevices: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onImportPhoneBackup: () -> Unit = {},
    youtubeMusicAccounts: DesktopYoutubeMusicAccounts? = null,
    browserCookieImport: BrowserCookieImport? = null,
    playlistSync: com.luc4n3x.levyra.desktop.core.account.DesktopPlaylistSync? = null,
    relayController: RelayController? = null,
    donationGoal: com.luc4n3x.levyra.data.donation.DonationGoalRepository? = null,
    contentFilter: ContentFilterStore? = null,
    hiddenHomePlaylists: List<CollectionRef> = emptyList(),
    onShowHomePlaylist: (CollectionRef) -> Unit = {}
) {
    val strings = LocalStrings.current

    LaunchedEffect(Unit) {
        onRefreshAudioOutputDevices(false)
    }

    var page by remember { mutableStateOf(SettingsPage.INTERFACE) }
    Row(
        modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.radialGradient(
                        listOf(SettingsGlow.copy(alpha = 0.55f), SettingsGlow.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(0f, 0f),
                        radius = size.maxDimension * 0.72f
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(SettingsGlowWarm.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width, size.height),
                        radius = size.maxDimension * 0.6f
                    )
                )
            }
    ) {
    SettingsHubList(strings = strings, selected = page, appVersion = appVersion, onSelect = { page = it })
    ScrollableColumn(
        modifier = Modifier.weight(1f).fillMaxHeight(),
        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        if (page == SettingsPage.PROFILE) {
            item(key = "settings-spotify-library") {
                SettingsSection(com.luc4n3x.levyra.ui.i18n.LevyraL10n.app(strings.languageCode)["core_integrations"]) {
                    spotifyLibrary()
                }
            }
        }
        if (page == SettingsPage.YOUTUBE_MUSIC && youtubeMusicAccounts != null && browserCookieImport != null) {
            item(key = "settings-youtube-music") {
                YoutubeMusicAccountPage(youtubeMusicAccounts, browserCookieImport, strings.languageCode, playlistSync)
            }
        }
        if (page == SettingsPage.APP_ICON) {
            item(key = "settings-app-icon") {
                IconStudioPage(
                    languageTag = strings.languageCode,
                    appName = strings.appName,
                    selected = LevyraAppIcon.fromId(settings.appIcon),
                    onApply = { icon -> onUpdate { it.copy(appIcon = icon.id) } }
                )
            }
        }
        item(key = "settings-primary-$page") {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) { SettingsPrimaryPages(page, strings, settings, dataDirectory, vlcStatus, appVersion, audioOutputDevices, audioOutputDeviceMissing, onUpdate, onBrowseVlc, onVerifyVlc, onOpenDataFolder, onRefreshAudioOutputDevices, onImportPhoneBackup) }
        }
        if (page == SettingsPage.INTERFACE && hiddenHomePlaylists.isNotEmpty()) {
            item(key = "settings-hidden-home-playlists") {
                HiddenHomePlaylistsSettings(hiddenHomePlaylists, strings.languageCode, onShowHomePlaylist)
            }
        }
        if (page == SettingsPage.PLAYBACK && contentFilter != null) {
            item(key = "settings-ai-music-filter") {
                AiMusicFilterSettingsSection(contentFilter, strings.languageCode)
            }
        }
        if (page == SettingsPage.PLAYBACK && relayController != null) {
            item(key = "settings-relay") {
                RelaySettingsSection(relayController, strings.languageCode)
            }
        }
        item(key = "settings-system-$page") {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) { SettingsSystemPages(page, strings, settings, dataDirectory, vlcStatus, appVersion, audioOutputDevices, audioOutputDeviceMissing, onUpdate, onBrowseVlc, onVerifyVlc, onOpenDataFolder, onRefreshAudioOutputDevices, onImportPhoneBackup) }
        }
        if (page == SettingsPage.ABOUT && donationGoal != null) {
            item(key = "settings-donations") {
                DesktopSupportDonationCard(strings.languageCode, donationGoal)
            }
        }
    }
    }
}

@Composable
private fun RelaySettingsSection(controller: RelayController, languageCode: String) {
    val shared = com.luc4n3x.levyra.ui.i18n.LevyraStrings.forCode(languageCode)
    val relay by controller.state.collectAsState()
    var name by remember(relay.selfName) { mutableStateOf(relay.selfName) }
    SettingsSection(title = shared.relayTitle) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                shared.relaySubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            com.luc4n3x.levyra.desktop.app.ui.player.RelayButton(
                controller = controller,
                strings = shared,
                localHasQueue = controller.hasLocalQueue()
            )
        }
        SettingsToggle(
            title = shared.relayVisible,
            body = shared.relayVisibleBody,
            checked = relay.visible,
            onCheckedChange = controller::setVisible
        )
        SettingsRow(title = shared.relayDeviceName) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(RelayProtocol.MAX_NAME_LENGTH) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .tracksTextInputFocus()
                    .onFocusChanged { focus ->
                        if (!focus.isFocused && name.trim() != relay.selfName) controller.setDeviceName(name)
                    }
            )
        }
        SettingsRow(title = shared.relayTrusted) {
            if (relay.trusted.isEmpty()) {
                Text(shared.relayNoTrusted, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            relay.trusted.forEach { device ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(
                        device.platform.icon(),
                        null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        device.name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                    )
                    OutlinedButton(onClick = { controller.revoke(device.deviceId) }) {
                        Text(shared.relayRevoke)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.74f))
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceRow(
    title: String,
    selected: T,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    body: String = ""
) {
    SettingsRow(title = title, body = body) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (value, label) ->
                LevyraChip(
                    label = label,
                    selected = value == selected,
                    onClick = { onSelect(value) }
                )
            }
        }
    }
}

@Composable
internal fun ListEntranceChoice(
    settings: DesktopSettings,
    onUpdate: ((DesktopSettings) -> DesktopSettings) -> Unit
) {
    val craft = com.luc4n3x.levyra.ui.i18n.LevyraL10n.app(settings.language.tag)
    val style = ListEntranceStyle.fromStorage(settings.listEntrance)
    ChoiceRow(
        title = craft["visual_craft_list_animation"],
        body = craft["visual_craft_list_animation_subtitle"],
        selected = style,
        options = ListEntranceStyle.entries.map { it to craft["visual_craft_list_animation_${it.storageValue}"] },
        onSelect = { value -> onUpdate { it.copy(listEntrance = value.storageValue) } }
    )
    if (style.custom) {
        SettingsToggle(
            title = craft["visual_craft_list_animation_only_first"],
            body = craft["visual_craft_list_animation_only_first_subtitle"],
            checked = settings.listEntranceOnlyFirst,
            onCheckedChange = { value -> onUpdate { it.copy(listEntranceOnlyFirst = value) } }
        )
    }
}

@Composable
internal fun SettingsRow(
    title: String,
    body: String = "",
    control: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
        if (body.isNotBlank()) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        control()
    }
}

@Composable
private fun ShortcutRow(keys: String, label: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = keys,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
internal fun SettingsToggle(
    title: String,
    body: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (body.isNotBlank()) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
internal fun equalizerPresetLabel(preset: EqualizerPreset): String {
    val strings = LocalStrings.current
    return when (preset) {
        EqualizerPreset.FLAT -> strings.equalizerPresetFlat
        EqualizerPreset.BASS_BOOST -> strings.equalizerPresetBassBoost
        EqualizerPreset.VOCAL -> strings.equalizerPresetVocal
        EqualizerPreset.ROCK -> strings.equalizerPresetRock
        EqualizerPreset.POP -> strings.equalizerPresetPop
        EqualizerPreset.ELECTRONIC -> strings.equalizerPresetElectronic
        EqualizerPreset.HIP_HOP -> strings.equalizerPresetHipHop
        EqualizerPreset.CLASSICAL -> strings.equalizerPresetClassical
        EqualizerPreset.ACOUSTIC -> strings.equalizerPresetAcoustic
        EqualizerPreset.NIGHT -> strings.equalizerPresetNight
    }
}

private val SettingsGlow = Color(0xFF6E7F9E)
private val SettingsGlowWarm = Color(0xFF9E7F8E)


@Suppress("UNUSED_PARAMETER", "UnusedParameter")
@Composable
private fun DesktopWindowToggles(
    strings: com.luc4n3x.levyra.desktop.app.ui.i18n.LevyraStrings,
    settings: DesktopSettings,
    onUpdate: ((DesktopSettings) -> DesktopSettings) -> Unit
) {
    if (WindowsCaption.isSupported) {
        SettingsToggle(
            title = strings.customTitleBar,
            body = strings.customTitleBarBody,
            checked = settings.customTitleBar,
            onCheckedChange = { value -> onUpdate { it.copy(customTitleBar = value) } }
        )
    }
    SettingsToggle(
        title = strings.waveformSeekBar,
        body = strings.waveformSeekBarBody,
        checked = settings.waveformSeekBar,
        onCheckedChange = { value -> onUpdate { it.copy(waveformSeekBar = value) } }
    )
}

@Composable
private fun SettingsPrimaryPages(
    page: SettingsPage,
    strings: com.luc4n3x.levyra.desktop.app.ui.i18n.LevyraStrings,
    settings: DesktopSettings,
    dataDirectory: String,
    vlcStatus: String,
    appVersion: String,
    audioOutputDevices: List<AudioOutputDevice>,
    audioOutputDeviceMissing: Boolean,
    onUpdate: ((DesktopSettings) -> DesktopSettings) -> Unit,
    onBrowseVlc: () -> Unit,
    onVerifyVlc: () -> Unit,
    onOpenDataFolder: () -> Unit,
    onRefreshAudioOutputDevices: (Boolean) -> Unit,
    onImportPhoneBackup: () -> Unit
) {
    if (page == SettingsPage.PROFILE) {
        SettingsSection(title = strings.settingsProfile) {
            var nameDraft by remember(settings.displayName) {
                mutableStateOf(settings.displayName)
            }
            fun commitName() {
                val clean = nameDraft.trim().take(DesktopSettings.MAX_DISPLAY_NAME_LENGTH)
                if (clean != settings.displayName) {
                    onUpdate { it.copy(displayName = clean) }
                }
            }
            SettingsRow(
                title = strings.settingsProfileName,
                body = strings.onboardingNameQuestion
            ) {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = {
                        nameDraft = it.take(DesktopSettings.MAX_DISPLAY_NAME_LENGTH)
                    },
                    placeholder = { Text(strings.onboardingNamePlaceholder) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 480.dp)
                        .tracksTextInputFocus()
                        .onFocusChanged { state ->
                            if (!state.isFocused) commitName()
                        }
                )
            }
            OutlinedButton(
                onClick = {
                    commitName()
                    onUpdate { it.copy(onboardingCompleted = false) }
                }
            ) {
                Text(strings.settingsRedoOnboarding)
            }
            Text(
                text = strings.settingsRedoOnboardingBody,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (page == SettingsPage.INTERFACE) {
        SettingsSection(title = strings.settingsInterface) {
            ChoiceRow(
                title = strings.settingsTheme,
                selected = settings.themeMode,
                options = listOf(
                    ThemeMode.SYSTEM to strings.settingsThemeSystem,
                    ThemeMode.LIGHT to strings.settingsThemeLight,
                    ThemeMode.DARK to strings.settingsThemeDark
                ),
                onSelect = { value -> onUpdate { it.copy(themeMode = value) } }
            )
            MotionSettings(settings, onUpdate)
            SettingsRow(
                title = strings.settingsLanguage,
                body = strings.onboardingLanguageQuestion
            ) {
                LanguagePicker(
                    selected = settings.language,
                    label = strings.settingsLanguage,
                    contentDescription = strings.onboardingLanguageQuestion,
                    onSelected = { language -> onUpdate { it.withLanguage(language) } }
                )
            }
            SettingsRow(
                title = strings.settingsCountry,
                body = strings.settingsCountryBody
            ) {
                CountryPicker(
                    selectedCode = settings.contentCountry,
                    label = strings.settingsCountry,
                    contentDescription = strings.settingsCountryBody,
                    onSelected = { country -> onUpdate { it.copy(contentCountry = country) } }
                )
            }
            SettingsRow(title = SharedStrings.forCode(settings.language.tag).top50Charts) {
                CountryPicker(
                    selectedCode = settings.effectiveChartCountry,
                    label = strings.chartsCountry,
                    contentDescription = strings.chartsSelectCountry,
                    onSelected = { country -> onUpdate { it.copy(chartCountry = country) } }
                )
            }
        }
    }

    if (page == SettingsPage.AUDIO) {
        SettingsSection(title = strings.settingsAudio) {
            val shared = SharedStrings.forCode(settings.language.tag)
            SettingsToggle(
                title = com.luc4n3x.levyra.ui.i18n.HeadphoneAudioStrings.title(settings.language.tag),
                body = com.luc4n3x.levyra.ui.i18n.HeadphoneAudioStrings.subtitle(settings.language.tag),
                checked = settings.headphoneSpatializationEnabled,
                onCheckedChange = { value -> onUpdate { it.copy(headphoneSpatializationEnabled = value) } }
            )
            ChoiceRow(
                title = shared.alternativeAudioTitle,
                selected = settings.highQualityAudioMode,
                options = listOf(
                    HighQualityAudioMode.PREFER_320.storageValue to shared.alternativeAudioPrefer320,
                    HighQualityAudioMode.PREFER_LOSSLESS.storageValue to shared.alternativeAudioPreferLossless,
                    HighQualityAudioMode.AUTOMATIC.storageValue to shared.alternativeAudioAutomatic,
                    HighQualityAudioMode.OFF.storageValue to shared.alternativeAudioOff
                ),
                onSelect = { value -> onUpdate { it.copy(highQualityAudioMode = value) } }
            )
            ChoiceRow(
                title = strings.settingsAudioQuality,
                selected = settings.audioQuality,
                options = listOf(
                    AudioQuality.LOW to strings.settingsQualityLow,
                    AudioQuality.BALANCED to strings.settingsQualityBalanced,
                    AudioQuality.HIGH to strings.settingsQualityHigh
                ),
                onSelect = { value -> onUpdate { it.copy(audioQuality = value) } }
            )
            ChoiceRow(
                title = strings.settingsCodec,
                selected = settings.preferredCodec,
                options = listOf(
                    PreferredCodec.AUTO to strings.settingsCodecAuto,
                    PreferredCodec.OPUS to strings.settingsCodecOpus,
                    PreferredCodec.AAC to strings.settingsCodecAac
                ),
                onSelect = { value -> onUpdate { it.copy(preferredCodec = value) } }
            )
            SettingsToggle(
                title = strings.settingsAutoplayRadio,
                body = strings.settingsAutoplayRadioBody,
                checked = settings.autoplayRadio,
                onCheckedChange = { value -> onUpdate { it.copy(autoplayRadio = value) } }
            )
            SettingsRow(
                title = strings.settingsAudioOutput,
                body = strings.settingsAudioOutputBody
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val options = buildList {
                        add(
                            LevyraOption(
                                id = AudioOutputDevice.SYSTEM_DEFAULT_ID,
                                label = strings.audioOutputSystemDefault
                            )
                        )
                        audioOutputDevices.forEach { device ->
                            add(LevyraOption(id = device.id, label = device.label))
                        }
                        if (
                            settings.audioOutputDeviceId.isNotEmpty() &&
                            audioOutputDevices.none { it.id == settings.audioOutputDeviceId }
                        ) {
                            add(
                                LevyraOption(
                                    id = settings.audioOutputDeviceId,
                                    label = settings.audioOutputDeviceId,
                                    supporting = strings.audioOutputEmpty
                                )
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LevyraOptionPicker(
                            label = strings.settingsAudioOutput,
                            options = options,
                            selectedId = settings.audioOutputDeviceId,
                            contentDescription = strings.settingsAudioOutputBody,
                            onSelect = { value ->
                                onUpdate { it.copy(audioOutputDeviceId = value) }
                            }
                        )
                        OutlinedButton(onClick = { onRefreshAudioOutputDevices(true) }) {
                            Text(strings.audioOutputRefresh)
                        }
                    }
                    if (audioOutputDeviceMissing) {
                        Text(
                            text = strings.audioOutputUnavailable,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else if (audioOutputDevices.isEmpty()) {
                        Text(
                            text = strings.audioOutputEmpty,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (page == SettingsPage.AUDIO) {
        SettingsSection(title = strings.settingsEqualizer) {
            Text(
                text = strings.settingsEqualizerBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SettingsToggle(
                title = strings.settingsEqualizerEnable,
                body = "",
                checked = settings.equalizer.enabled,
                onCheckedChange = { value ->
                    onUpdate { it.copy(equalizer = it.equalizer.copy(enabled = value)) }
                }
            )
            SettingsRow(title = strings.equalizerPreset) {
                val activeId = EqualizerPreset.selectedId(settings.equalizer)
                val options = buildList {
                    EqualizerPreset.entries.forEach { preset ->
                        add(
                            LevyraOption(
                                id = preset.id,
                                label = equalizerPresetLabel(preset)
                            )
                        )
                    }
                    if (activeId == EqualizerPreset.CUSTOM_ID) {
                        add(
                            LevyraOption(
                                id = EqualizerPreset.CUSTOM_ID,
                                label = strings.equalizerPresetCustom
                            )
                        )
                    }
                }
                LevyraOptionPicker(
                    label = strings.equalizerPreset,
                    options = options,
                    selectedId = activeId,
                    contentDescription = strings.settingsEqualizerBody,
                    onSelect = { value ->
                        val preset = EqualizerPreset.fromId(value) ?: return@LevyraOptionPicker
                        onUpdate { it.copy(equalizer = preset.applyTo(it.equalizer)) }
                    }
                )
            }
            EqualizerBars(
                amps = settings.equalizer.amps,
                accent = LocalAccentColor.current,
                onChange = { index, gain ->
                    onUpdate { it.copy(equalizer = it.equalizer.withAmp(index, gain)) }
                }
            )
            SettingsRow(title = strings.settingsEqualizerPreamp) {
                Slider(
                    value = settings.equalizer.preamp,
                    onValueChange = { value ->
                        onUpdate { it.copy(equalizer = it.equalizer.copy(preamp = value)) }
                    },
                    valueRange = EqualizerSettings.MIN_GAIN..EqualizerSettings.MAX_GAIN,
                    modifier = Modifier.widthIn(max = 320.dp)
                )
            }
            OutlinedButton(
                onClick = { onUpdate { it.copy(equalizer = it.equalizer.flattened()) } }
            ) {
                Text(strings.settingsEqualizerReset)
            }
        }
    }

    if (page == SettingsPage.PLAYBACK) {
        SettingsSection(title = strings.settingsPlayback) {
            ChoiceRow(
                title = strings.settingsSpeed,
                selected = DesktopSettings.normalizeSpeed(settings.playbackSpeed),
                options = DesktopSettings.SPEED_STEPS.map { step -> step to Format.speed(step) },
                onSelect = { value -> onUpdate { it.copy(playbackSpeed = value) } }
            )
            ChoiceRow(
                title = strings.crossfade,
                body = strings.crossfadeBody,
                selected = DesktopSettings.normalizeCrossfade(settings.crossfadeMs),
                options = DesktopSettings.CROSSFADE_STEPS_MS.map { step ->
                    step to if (step == 0) strings.sleepTimerOff else "${step / 1_000}s"
                },
                onSelect = { value -> onUpdate { it.copy(crossfadeMs = value) } }
            )
            SettingsToggle(
                title = strings.smartCrossfade,
                body = strings.smartCrossfadeBody,
                checked = settings.smartCrossfade,
                onCheckedChange = { value -> onUpdate { it.copy(smartCrossfade = value) } }
            )
            SettingsToggle(
                title = strings.settingsPreloadNext,
                body = strings.settingsPreloadNextBody,
                checked = settings.preloadNextTrack,
                onCheckedChange = { value -> onUpdate { it.copy(preloadNextTrack = value) } }
            )
            val preferLocalAudio = com.luc4n3x.levyra.ui.i18n.preferLocalAudioCopy(strings.languageCode)
            SettingsToggle(
                title = preferLocalAudio.title,
                body = preferLocalAudio.subtitle,
                checked = settings.preferLocalAudio,
                onCheckedChange = { value -> onUpdate { it.copy(preferLocalAudio = value) } }
            )
            SettingsToggle(
                title = preferLocalAudio.onlineTitle,
                body = preferLocalAudio.onlineSubtitle,
                checked = settings.preferOnlineAudio,
                onCheckedChange = { value -> onUpdate { it.copy(preferOnlineAudio = value) } }
            )
            SettingsToggle(
                title = preferLocalAudio.highestQualityTitle,
                body = preferLocalAudio.highestQualitySubtitle,
                checked = settings.highestQualityAudio,
                onCheckedChange = { value -> onUpdate { it.copy(highestQualityAudio = value) } }
            )
            SettingsToggle(
                title = strings.settingsSponsorBlock,
                body = strings.settingsSponsorBlockBody,
                checked = settings.sponsorBlock,
                onCheckedChange = { value -> onUpdate { it.copy(sponsorBlock = value) } }
            )
            SettingsToggle(
                title = strings.settingsMediaKeys,
                body = strings.settingsMediaKeysBody,
                checked = settings.globalMediaKeys,
                onCheckedChange = { value -> onUpdate { it.copy(globalMediaKeys = value) } }
            )
            DesktopWindowToggles(strings, settings, onUpdate)
            SettingsToggle(
                title = strings.settingsResume,
                body = strings.settingsResumeBody,
                checked = settings.resumeOnStartup,
                onCheckedChange = { value -> onUpdate { it.copy(resumeOnStartup = value) } }
            )
            SettingsToggle(
                title = strings.settingsTray,
                body = strings.settingsTrayBody,
                checked = settings.minimizeToTray,
                onCheckedChange = { value -> onUpdate { it.copy(minimizeToTray = value) } }
            )
        }
    }

}

@Suppress("UNUSED_PARAMETER", "UnusedParameter")
@Composable
private fun SettingsSystemPages(
    page: SettingsPage,
    strings: com.luc4n3x.levyra.desktop.app.ui.i18n.LevyraStrings,
    settings: DesktopSettings,
    dataDirectory: String,
    vlcStatus: String,
    appVersion: String,
    audioOutputDevices: List<AudioOutputDevice>,
    audioOutputDeviceMissing: Boolean,
    onUpdate: ((DesktopSettings) -> DesktopSettings) -> Unit,
    onBrowseVlc: () -> Unit,
    onVerifyVlc: () -> Unit,
    onOpenDataFolder: () -> Unit,
    onRefreshAudioOutputDevices: (Boolean) -> Unit,
    onImportPhoneBackup: () -> Unit
) {
    if (page == SettingsPage.SHORTCUTS) {
        SettingsSection(title = strings.settingsShortcuts) {
            val shortcuts = listOf(
                "Space" to "${strings.playbackPlay} / ${strings.playbackPause}",
                "Ctrl + ← / →" to "${strings.playbackPrevious} / ${strings.playbackNext}",
                "← / →" to strings.shortcutSeek,
                "Ctrl + ↑ / ↓" to strings.shortcutVolume,
                "Ctrl + M" to strings.playbackMute,
                "Ctrl + Shift + M" to strings.miniPlayer,
                "Ctrl + S" to strings.playbackShuffle,
                "Ctrl + R" to strings.playbackRepeat,
                "Ctrl + Q" to strings.queueTitle,
                "Ctrl + P" to strings.navNowPlaying,
                "Ctrl + F / K" to strings.navSearch
            )
            shortcuts.forEach { (keys, label) -> ShortcutRow(keys = keys, label = label) }
        }
    }

    if (page == SettingsPage.VLC) {
        SettingsSection(title = strings.settingsVlc) {
            Text(
                text = strings.settingsVlcBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                var vlcDraft by remember(settings.vlcDirectory) {
                    mutableStateOf(settings.vlcDirectory)
                }
                fun commitVlcDirectory() {
                    val trimmed = vlcDraft.trim()
                    if (trimmed != settings.vlcDirectory) {
                        onUpdate { it.copy(vlcDirectory = trimmed) }
                    }
                }
                OutlinedTextField(
                    value = vlcDraft,
                    onValueChange = { value -> vlcDraft = value },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .tracksTextInputFocus()
                        .onFocusChanged { focus ->
                            if (!focus.isFocused) commitVlcDirectory()
                        }
                )
                OutlinedButton(onClick = onBrowseVlc) {
                    Text(strings.settingsVlcBrowse)
                }
                Button(
                    onClick = {
                        commitVlcDirectory()
                        onVerifyVlc()
                    }
                ) {
                    Text(strings.settingsVlcVerify)
                }
            }
            if (vlcStatus.isNotBlank()) {
                Text(
                    text = vlcStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }

    if (page == SettingsPage.STORAGE) {
        SettingsSection(title = strings.settingsStorage) {
            Text(
                text = strings.settingsStorageBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = dataDirectory,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            OutlinedButton(onClick = onOpenDataFolder) {
                Text(strings.settingsOpenFolder)
            }
        }
    }

    if (page == SettingsPage.STORAGE) {
        val shared = com.luc4n3x.levyra.ui.i18n.LevyraStrings.forCode(strings.languageCode)
        SettingsSection(title = shared.backupRestoreSection) {
            Text(
                text = shared.restoreBackupSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            androidx.compose.material3.Button(onClick = onImportPhoneBackup) {
                Text(shared.restoreBackup)
            }
        }
    }

    if (page == SettingsPage.ABOUT) {
        SettingsSection(title = strings.settingsAbout) {
            Text(
                text = strings.settingsAboutBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = appVersion,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

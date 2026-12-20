package com.novanex.novakey.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.novanex.novakey.BuildConfig
import com.novanex.novakey.R
import com.novanex.novakey.data.models.AppThemeMode
import com.novanex.novakey.data.models.KeyboardSettings
import com.novanex.novakey.data.models.MyanmarInputStyle
import com.novanex.novakey.data.models.OneHandedMode
import com.novanex.novakey.data.models.ToolbarItem
import com.novanex.novakey.ui.themes.SliderSettingCard
import com.novanex.novakey.ui.update.TelegramChannelIconButton
import com.novanex.novakey.ui.update.UpdateBadgePill
import com.novanex.novakey.ui.voiceai.OfflineVoiceTypingCard
import com.novanex.novakey.update.ApkDownloadState
import com.novanex.novakey.update.UpdateCheckState
import com.novanex.novakey.data.models.VoiceTypingEngine
import com.novanex.novakey.voiceai.DownloadState
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: KeyboardSettings,
    onUpdateSettings: ((KeyboardSettings) -> KeyboardSettings) -> Unit,
    onMoveToolbarItem: (String, Int) -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenAbout: () -> Unit,
    updateCheckState: UpdateCheckState = UpdateCheckState.Idle,
    downloadState: ApkDownloadState = ApkDownloadState.Idle,
    onAutoCheckForUpdates: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onOpenUpdateDetails: () -> Unit = {},
    onOpenTelegramContact: () -> Unit = {},
    onOpenTelegramChannel: () -> Unit = {},
    voiceDownloadState: DownloadState = DownloadState.NotInstalled,
    hasVoiceMicPermission: Boolean = false,
    isSystemSpeechAvailable: Boolean = true,
    onSelectVoiceEngine: (VoiceTypingEngine) -> Unit = {},
    onStartVoiceDownload: () -> Unit = {},
    onCancelVoiceDownload: () -> Unit = {},
    onRetryVoiceDownload: () -> Unit = {},
    onDeleteVoicePackage: () -> Unit = {},
    onVoiceMicPermissionUpdated: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        onAutoCheckForUpdates()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header with NOVAKEY logo + optional Update badge + ALWAYS-VISIBLE Telegram Channel icon
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_novakey_logo_1794809492287),
                    contentDescription = "NOVAKEY icon",
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                )
                Spacer(Modifier.width(10.dp))
                Text("Settings", style = MaterialTheme.typography.headlineSmall)
                if (updateCheckState is UpdateCheckState.UpdateAvailable) {
                    Spacer(Modifier.width(8.dp))
                    UpdateBadgePill(onClick = onOpenUpdateDetails)
                }
                Spacer(Modifier.weight(1f))
                TelegramChannelIconButton(onClick = onOpenTelegramChannel)
            }
        }

        // App Updates & NOVANEX Telegram Support
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("App Updates & Support", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Installed: v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    when (updateCheckState) {
                        is UpdateCheckState.Checking -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text("Checking for updates...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        is UpdateCheckState.UpdateAvailable -> {
                            val info = updateCheckState.info
                            val actionLabel = when (downloadState) {
                                is ApkDownloadState.Downloading -> "Downloading ${downloadState.progressPercent}% · View Progress"
                                is ApkDownloadState.ReadyToInstall -> "Install v${info.latestVersion}"
                                else -> "Update Available: v${info.latestVersion}"
                            }
                            Button(
                                onClick = onOpenUpdateDetails,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_view_update_btn")
                            ) {
                                Icon(Icons.Default.SystemUpdate, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(actionLabel)
                            }
                        }
                        is UpdateCheckState.UpToDate -> {
                            Text(
                                text = "NOVAKEY is up to date.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF10B981)
                            )
                        }
                        is UpdateCheckState.Error -> {
                            Text(
                                text = updateCheckState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        UpdateCheckState.Idle -> Unit
                    }

                    OutlinedButton(
                        onClick = onCheckForUpdates,
                        enabled = updateCheckState !is UpdateCheckState.Checking,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_check_updates_btn")
                    ) {
                        Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Check for Updates")
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    OutlinedButton(
                        onClick = onOpenTelegramContact,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_telegram_contact_btn")
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_telegram),
                            contentDescription = "Telegram contact",
                            tint = Color(0xFF29B6F6),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Novanex ကို တိုက်ရိုက်ဆက်သွယ်ရန်")
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenTelegramChannel)
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                            .testTag("settings_telegram_channel_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_telegram),
                            contentDescription = "NOVAKEY Telegram Channel",
                            tint = Color(0xFF29B6F6),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("NOVAKEY Official Telegram Channel", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Release announcements & community updates",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                    }
                }
            }
        }

        // Offline Voice Typing (Nara SAR v2.0)
        item {
            OfflineVoiceTypingCard(
                downloadState = voiceDownloadState,
                hasMicPermission = hasVoiceMicPermission,
                selectedEngine = settings.voiceTypingEngine,
                isSystemSpeechAvailable = isSystemSpeechAvailable,
                onSelectEngine = onSelectVoiceEngine,
                onStartDownload = onStartVoiceDownload,
                onCancelDownload = onCancelVoiceDownload,
                onRetryDownload = onRetryVoiceDownload,
                onDeletePackage = onDeleteVoicePackage,
                onMicPermissionUpdated = onVoiceMicPermissionUpdated
            )
        }

        // App Appearance
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("App Appearance", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.appThemeMode == mode,
                                onClick = { onUpdateSettings { it.copy(appThemeMode = mode) } },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }
            }
        }

        // Keyboard Dimensions & Handedness
        item {
            SliderSettingCard("Keyboard Height", settings.keyboardHeightScale, 0.78f..1.30f, "${(settings.keyboardHeightScale * 100).roundToInt()}%") { v ->
                onUpdateSettings { it.copy(keyboardHeightScale = v) }
            }
        }
        item {
            SliderSettingCard("Keyboard Width", settings.keyboardWidthScale, 0.78f..1.0f, "${(settings.keyboardWidthScale * 100).roundToInt()}%") { v ->
                onUpdateSettings { it.copy(keyboardWidthScale = v) }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("One-Handed Layout", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OneHandedMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.oneHandedMode == mode,
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(
                                            oneHandedMode = mode,
                                            keyboardWidthScale = if (mode == OneHandedMode.OFF) 1.0f else 0.85f
                                        )
                                    }
                                },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }
            }
        }

        // Keys & Interaction Toggles
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Keys & Feedback", style = MaterialTheme.typography.titleMedium)
                    ToggleRow("Always Show Number Row", settings.numberRowEnabled) { c -> onUpdateSettings { it.copy(numberRowEnabled = c) } }
                    ToggleRow("Dedicated Emoji Key", settings.showEmojiKey) { c -> onUpdateSettings { it.copy(showEmojiKey = c) } }
                    ToggleRow("Language Switch Key (🌐)", settings.showLanguageSwitchKey) { c -> onUpdateSettings { it.copy(showLanguageSwitchKey = c) } }
                    ToggleRow("Key Popup Previews", settings.keyPopupEnabled) { c -> onUpdateSettings { it.copy(keyPopupEnabled = c) } }
                    ToggleRow("Long-Press Shortcuts", settings.longPressShortcutsEnabled) { c -> onUpdateSettings { it.copy(longPressShortcutsEnabled = c) } }
                    ToggleRow("Key Press Vibration", settings.vibrationEnabled) { c -> onUpdateSettings { it.copy(vibrationEnabled = c) } }
                    ToggleRow("Key Press Sounds", settings.soundEnabled) { c -> onUpdateSettings { it.copy(soundEnabled = c) } }
                }
            }
        }

        if (settings.vibrationEnabled) {
            item {
                SliderSettingCard("Vibration Intensity", settings.vibrationIntensity.toFloat(), 1f..100f, "${settings.vibrationIntensity}%") { v ->
                    onUpdateSettings { it.copy(vibrationIntensity = v.roundToInt()) }
                }
            }
        }
        if (settings.soundEnabled) {
            item {
                SliderSettingCard("Key Sound Volume", settings.soundVolume, 0.05f..1.0f, "${(settings.soundVolume * 100).roundToInt()}%") { v ->
                    onUpdateSettings { it.copy(soundVolume = v) }
                }
            }
        }

        // Myanmar Input Style
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    Modifier.padding(14.dp).selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Myanmar Input Style", style = MaterialTheme.typography.titleMedium)
                    MyanmarInputStyle.entries.forEach { style ->
                        val selected = settings.myanmarInputStyle == style
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = {
                                        onUpdateSettings { it.copy(myanmarInputStyle = style) }
                                    }
                                )
                                .padding(vertical = 6.dp)
                                .testTag("myanmar_style_${style.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = null
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(style.displayName, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    style.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Smart Typing
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Smart Typing (100% Offline)", style = MaterialTheme.typography.titleMedium)
                    ToggleRow("Next-Word Prediction & Suggestions", settings.nextWordPrediction) { c -> onUpdateSettings { it.copy(nextWordPrediction = c) } }
                    ToggleRow("Auto-Capitalization (English)", settings.autoCapitalization) { c -> onUpdateSettings { it.copy(autoCapitalization = c) } }
                    ToggleRow("Double-Space Period Shortcut", settings.doubleSpacePeriod) { c -> onUpdateSettings { it.copy(doubleSpacePeriod = c) } }
                    ToggleRow("Auto-Correction (English)", settings.autoCorrect) { c -> onUpdateSettings { it.copy(autoCorrect = c) } }
                    ToggleRow("Clipboard History (Excludes Passwords)", settings.clipboardHistoryEnabled) { c -> onUpdateSettings { it.copy(clipboardHistoryEnabled = c) } }
                }
            }
        }

        // Toolbar Shortcut Order
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Toolbar Shortcut Order", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Arrange which tools appear first on the keyboard toolbar.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    settings.toolbarOrder.forEachIndexed { idx, id ->
                        val item = ToolbarItem.entries.firstOrNull { it.id == id } ?: return@forEachIndexed
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${idx + 1}. ${item.label}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            IconButton(onClick = { onMoveToolbarItem(id, -1) }, enabled = idx > 0) {
                                Icon(Icons.Default.ArrowUpward, "Move up", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onMoveToolbarItem(id, 1) }, enabled = idx < settings.toolbarOrder.lastIndex) {
                                Icon(Icons.Default.ArrowDownward, "Move down", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Optional Network Features
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Optional Online Features", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Disabled by default. NOVAKEY works completely offline unless you explicitly enable these optional providers.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ToggleRow("Online GIF Search via Giphy (Requires Internet)", settings.onlineGifSearchEnabled) { c ->
                        onUpdateSettings { it.copy(onlineGifSearchEnabled = c) }
                    }
                    if (settings.onlineGifSearchEnabled) {
                        OutlinedTextField(
                            value = settings.giphyApiKey,
                            onValueChange = { k -> onUpdateSettings { it.copy(giphyApiKey = k) } },
                            label = { Text("Optional Giphy API Key") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Privacy & About links
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenPrivacy)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Security, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Privacy Policy & Security", style = MaterialTheme.typography.titleMedium)
                        Text("Offline guarantees & zero-tracking architecture", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenAbout)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("About NOVANEX & Setup Guide", style = MaterialTheme.typography.titleMedium)
                        Text("Brand info, keyboard tips & APK build notes", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

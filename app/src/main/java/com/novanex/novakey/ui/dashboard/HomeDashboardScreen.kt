package com.novanex.novakey.ui.dashboard

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novanex.novakey.R
import com.novanex.novakey.ui.theme.MyanmarKeyboardFontFamily
import com.novanex.novakey.ui.update.UpdateBadgePill
import com.novanex.novakey.ui.voiceai.OfflineVoiceTypingCard
import com.novanex.novakey.data.models.KeyboardLanguage
import com.novanex.novakey.data.models.KeyboardSettings
import com.novanex.novakey.data.models.VoiceTypingEngine
import com.novanex.novakey.multilang.LanguageSelectorManager
import com.novanex.novakey.themes.KeyboardThemeConfig
import com.novanex.novakey.utils.ImeStatus
import com.novanex.novakey.utils.ImeSystemUtils
import com.novanex.novakey.voiceai.DownloadState

@Composable
fun HomeDashboardScreen(
    settings: KeyboardSettings,
    activeTheme: KeyboardThemeConfig,
    allThemes: List<KeyboardThemeConfig>,
    imeStatus: ImeStatus,
    onApplyTheme: (String) -> Unit,
    onOpenThemes: () -> Unit,
    onOpenBackgrounds: () -> Unit,
    onOpenLanguages: () -> Unit,
    onOpenEmotes: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenZawgyiTool: () -> Unit,
    onRerunWizard: () -> Unit,
    hasUpdateAvailable: Boolean = false,
    onOpenUpdate: () -> Unit = {},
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
    val context = LocalContext.current
    var liveTestText by remember { mutableStateOf("") }
    val activeLang = LanguageSelectorManager.resolveFallbackProfile(settings.activeLanguageId)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. NOVAKEY Hero Branding Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_novakey_hero_banner_1794809492659),
                    contentDescription = "NOVAKEY Hero Banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xE6090D16),
                                    Color(0x99090D16),
                                    Color(0x33090D16)
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.CenterStart),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_novakey_logo_1794809492287),
                                contentDescription = "NOVAKEY logo",
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "NOVAKEY",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = "Powered by NOVANEX",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF22D3EE)
                                )
                            }
                            if (hasUpdateAvailable) {
                                Spacer(Modifier.width(10.dp))
                                UpdateBadgePill(onClick = onOpenUpdate)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Type Smarter. Express Freely.",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFE2E8F0)
                        )
                        Surface(
                            color = Color(0x3322D3EE),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Active: ${activeLang.displayName} · ${activeTheme.name}",
                                color = Color(0xFFBAE6FD),
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Keyboard Activation & Default Status Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (imeStatus.isEnabled && imeStatus.isSelectedAsDefault) {
                                Icons.Default.CheckCircle
                            } else {
                                Icons.Default.Warning
                            },
                            contentDescription = null,
                            tint = if (imeStatus.isEnabled && imeStatus.isSelectedAsDefault) {
                                Color(0xFF10B981)
                            } else {
                                Color(0xFFF59E0B)
                            }
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("System Keyboard Status", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = when {
                                    imeStatus.isEnabled && imeStatus.isSelectedAsDefault ->
                                        "NOVAKEY is enabled and active across all apps."
                                    imeStatus.isEnabled ->
                                        "Enabled, but not selected as default keyboard."
                                    else ->
                                        "Not yet enabled in Android Keyboard Settings."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (!imeStatus.isEnabled) {
                            Button(
                                onClick = { ImeSystemUtils.openEnableKeyboardSettings(context) },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("home_enable_ime_btn")
                            ) {
                                Text("1. Enable NOVAKEY")
                            }
                        }
                        if (!imeStatus.isSelectedAsDefault) {
                            OutlinedButton(
                                onClick = { ImeSystemUtils.showKeyboardPicker(context) },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("home_select_ime_btn")
                            ) {
                                Text(if (imeStatus.isEnabled) "Select Keyboard" else "2. Switch IME")
                            }
                        } else {
                            OutlinedButton(
                                onClick = { ImeSystemUtils.showKeyboardPicker(context) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("Switch Input Method")
                            }
                        }
                    }
                    Text(
                        text = "Re-run Setup Wizard →",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .clickable(onClick = onRerunWizard)
                            .padding(vertical = 2.dp)
                    )
                }
            }
        }

        // 3. Current Keyboard Visual Preview + Real Test Box
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Live Keyboard Preview", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = activeTheme.name,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    MiniKeyboardPreviewCard(theme = activeTheme, settings = settings)

                    OutlinedTextField(
                        value = liveTestText,
                        onValueChange = { liveTestText = it },
                        label = { Text("Test System Keyboard (e.g. မင်္ဂလာပါ)") },
                        textStyle = androidx.compose.ui.text.TextStyle(
                            fontFamily = MyanmarKeyboardFontFamily,
                            fontSize = 16.sp
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_live_test_input")
                    )
                }
            }
        }

        // 4. Quick Theme Selector
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Quick Theme Selector", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "See All →",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.clickable(onClick = onOpenThemes)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(allThemes, key = { it.id }) { theme ->
                        val selected = theme.id == activeTheme.id
                        Column(
                            modifier = Modifier
                                .width(124.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Brush.linearGradient(listOf(theme.bgStart(), theme.bgEnd())))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) theme.accent() else theme.border(),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { onApplyTheme(theme.id) }
                                .padding(12.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(Modifier.size(14.dp).clip(CircleShape).background(theme.keyBg()))
                                Box(Modifier.size(14.dp).clip(CircleShape).background(theme.accent()))
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = theme.name,
                                color = theme.keyText(),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 5. Feature Hub Grid (Languages, Emotes, Backgrounds, Typing, Zawgyi, Privacy, About)
        item {
            Text("NOVAKEY Studio & Tools", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            val tiles = listOf(
                Triple("Myanmar & Languages", Icons.Default.Language, onOpenLanguages),
                Triple("Emoji & Emote Studio", Icons.Default.EmojiEmotions, onOpenEmotes),
                Triple("Custom Backgrounds", Icons.Default.Image, onOpenBackgrounds),
                Triple("Typing & Layout", Icons.Default.Settings, onOpenSettings),
                Triple("Zawgyi → Unicode", Icons.Default.SwapHoriz, onOpenZawgyiTool),
                Triple("Themes & Colors", Icons.Default.Palette, onOpenThemes),
                Triple("Privacy & Security", Icons.Default.Security, onOpenPrivacy),
                Triple("About NOVANEX", Icons.Default.Info, onOpenAbout)
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tiles.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { (title, icon, onClick) ->
                            DashboardTile(
                                title = title,
                                icon = icon,
                                onClick = onClick,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 6. Offline Voice Typing (Nara SAR v2.0)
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
    }
}

@Composable
private fun DashboardTile(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .height(74.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.labelLarge, maxLines = 2)
        }
    }
}

@Composable
fun MiniKeyboardPreviewCard(
    theme: KeyboardThemeConfig,
    settings: KeyboardSettings,
    modifier: Modifier = Modifier
) {
    val isMm = LanguageSelectorManager.resolveIsMyanmar(settings.activeLanguageId)
    val row1 = if (isMm) listOf("ဆ", "တ", "န", "မ", "အ", "ပ", "က", "င", "သ", "စ") else listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
    val row2 = if (isMm) listOf("◌ေ", "◌ျ", "◌ိ", "◌်", "◌့", "◌ြ", "◌ု", "◌ူ", "◌း") else listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
    val radius = settings.keyCornerRadiusDp.dp
    val spacing = settings.keySpacingDp.dp
    val spaceLabel = LanguageSelectorManager.resolveSpacebarLabel(settings.activeLanguageId)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(theme.bgStart(), theme.bgEnd())))
            .border(1.dp, theme.border(), RoundedCornerShape(16.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
            row1.forEach { ch ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(radius))
                        .background(theme.keyBg())
                        .let { if (settings.keyBordersEnabled) it.border(0.7.dp, theme.border(), RoundedCornerShape(radius)) else it },
                    contentAlignment = Alignment.Center
                ) {
                    Text(ch, color = theme.keyText(), fontFamily = MyanmarKeyboardFontFamily, fontSize = 13.sp)
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
            Spacer(Modifier.weight(0.5f))
            row2.forEach { ch ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(radius))
                        .background(theme.keyBg())
                        .let { if (settings.keyBordersEnabled) it.border(0.7.dp, theme.border(), RoundedCornerShape(radius)) else it },
                    contentAlignment = Alignment.Center
                ) {
                    Text(ch, color = theme.keyText(), fontFamily = MyanmarKeyboardFontFamily, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.weight(0.5f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
            Box(
                modifier = Modifier
                    .weight(1.3f)
                    .height(30.dp)
                    .clip(RoundedCornerShape(radius))
                    .background(theme.specialKeyBg()),
                contentAlignment = Alignment.Center
            ) {
                Text(if (isMm) "◌+" else "#12", color = theme.specialKeyText(), fontFamily = MyanmarKeyboardFontFamily, fontSize = 11.sp)
            }
            Box(
                modifier = Modifier
                    .weight(3.8f)
                    .height(30.dp)
                    .clip(RoundedCornerShape(radius))
                    .background(theme.keyBg()),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = spaceLabel,
                    color = theme.keyText().copy(alpha = 0.88f),
                    fontFamily = MyanmarKeyboardFontFamily,
                    fontSize = 11.sp
                )
            }
            Box(
                modifier = Modifier
                    .weight(1.4f)
                    .height(30.dp)
                    .clip(RoundedCornerShape(radius))
                    .background(if (theme.id == "midnight_black") theme.specialKeyBg() else theme.accent()),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "↵",
                    color = if (theme.id == "midnight_black") theme.specialKeyText() else theme.popupText(),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

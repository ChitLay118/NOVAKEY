package com.novanex.novakey.ui.themes

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.novanex.novakey.ui.theme.MyanmarKeyboardFontFamily
import com.novanex.novakey.data.models.KeyboardLanguage
import com.novanex.novakey.data.models.KeyboardSettings
import com.novanex.novakey.themes.KeyboardThemeConfig
import java.io.File
import kotlin.math.roundToInt

@Composable
fun ThemesStudioScreen(
    settings: KeyboardSettings,
    activeTheme: KeyboardThemeConfig,
    allThemes: List<KeyboardThemeConfig>,
    onApplyTheme: (String) -> Unit,
    onDuplicateTheme: (KeyboardThemeConfig, String) -> Unit,
    onRenameTheme: (KeyboardThemeConfig, String) -> Unit,
    onDeleteTheme: (String) -> Unit,
    onSaveCustomTheme: (String) -> Unit,
    onImportThemeJson: (String) -> Unit,
    onResetDefault: () -> Unit,
    onUpdateSettings: ((KeyboardSettings) -> KeyboardSettings) -> Unit,
    onPickBackgroundUri: (Uri) -> Unit,
    onClearBackground: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var themeToRename by remember { mutableStateOf<KeyboardThemeConfig?>(null) }
    var renameText by remember { mutableStateOf("") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var newThemeName by remember { mutableStateOf("") }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(onPickBackgroundUri)
    }
    val exportThemeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val json = pendingExportJson
        if (uri != null && json != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
            }
            onNotify("Theme exported successfully")
        }
        pendingExportJson = null
    }
    val importThemeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val json = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (!json.isNullOrBlank()) onImportThemeJson(json)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Real-time Live Preview Header
        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            LiveStudioKeyboardPreview(theme = activeTheme, settings = settings)
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Themes (${allThemes.size})") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Background") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Keys & Style") })
        }

        when (selectedTab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { importThemeLauncher.launch(arrayOf("application/json", "text/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Upload, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Import")
                        }
                        OutlinedButton(
                            onClick = { showSaveDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save Current")
                        }
                        IconButton(onClick = onResetDefault) {
                            Icon(Icons.Default.Refresh, "Reset to default")
                        }
                    }
                }
                items(allThemes, key = { it.id }) { theme ->
                    val isSelected = theme.id == activeTheme.id
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onApplyTheme(theme.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Brush.linearGradient(listOf(theme.bgStart(), theme.bgEnd())))
                                    .border(1.dp, theme.border(), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(theme.accent())
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(theme.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (theme.isBuiltIn) "Built-in Theme" else "Custom Theme",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(Icons.Default.Check, "Active", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { onDuplicateTheme(theme, "${theme.name} Copy") }) {
                                Icon(Icons.Default.ContentCopy, "Duplicate", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = {
                                pendingExportJson = theme.toJson()
                                exportThemeLauncher.launch("${theme.name.lowercase().replace(" ", "_")}.novakey.json")
                            }) {
                                Icon(Icons.Default.Download, "Export", modifier = Modifier.size(18.dp))
                            }
                            if (!theme.isBuiltIn) {
                                IconButton(onClick = {
                                    themeToRename = theme
                                    renameText = theme.name
                                }) {
                                    Icon(Icons.Default.Edit, "Rename", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteTheme(theme.id) }) {
                                    Icon(Icons.Default.Delete, "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                bgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.Image, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Choose Photo")
                        }
                        OutlinedButton(
                            onClick = onClearBackground,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Restore")
                        }
                    }
                }
                item {
                    SliderSettingCard("Image Brightness", settings.customBgBrightness, 0.25f..1.4f, "${(settings.customBgBrightness * 100).roundToInt()}%") { v ->
                        onUpdateSettings { it.copy(customBgBrightness = v) }
                    }
                }
                item {
                    SliderSettingCard("Image Opacity", settings.customBgOpacity, 0.1f..1.0f, "${(settings.customBgOpacity * 100).roundToInt()}%") { v ->
                        onUpdateSettings { it.copy(customBgOpacity = v) }
                    }
                }
                item {
                    SliderSettingCard("Background Blur", settings.customBgBlurDp, 0f..20f, "${settings.customBgBlurDp.roundToInt()} dp") { v ->
                        onUpdateSettings { it.copy(customBgBlurDp = v) }
                    }
                }
                item {
                    SliderSettingCard("Overlay Darkness", settings.customBgOverlayAlpha, 0f..0.85f, "${(settings.customBgOverlayAlpha * 100).roundToInt()}%") { v ->
                        onUpdateSettings { it.copy(customBgOverlayAlpha = v) }
                    }
                }
                item {
                    ColorSwatchRow(
                        title = "Background Overlay Tint",
                        selectedHex = settings.customBgOverlayHex,
                        options = listOf(0xFF090D16, 0xFF1E1B4B, 0xFF064E3B, 0xFF4C0519, 0xFF3F2E05, 0xFFFFFFFF),
                        onSelect = { hex -> onUpdateSettings { it.copy(customBgOverlayHex = hex) } }
                    )
                }
            }

            2 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    ColorSwatchRow(
                        title = "Key Background Color",
                        selectedHex = settings.overrideKeyBgColor ?: activeTheme.keyBgColor,
                        options = listOf(0xFF1E2638, 0xFF2E1757, 0xFF113154, 0xFF121212, 0xFFFFFFFF, 0xFF5D1D1E, 0x38FFFFFF),
                        onSelect = { hex -> onUpdateSettings { it.copy(overrideKeyBgColor = hex) } }
                    )
                }
                item {
                    ColorSwatchRow(
                        title = "Key Text Color",
                        selectedHex = settings.overrideKeyTextColor ?: activeTheme.keyTextColor,
                        options = listOf(0xFFF8FAFC, 0xFF22D3EE, 0xFFFDE68A, 0xFFFBCFE8, 0xFF34D399, 0xFF0F172A),
                        onSelect = { hex -> onUpdateSettings { it.copy(overrideKeyTextColor = hex) } }
                    )
                }
                item {
                    ColorSwatchRow(
                        title = "Special Key Color",
                        selectedHex = settings.overrideSpecialKeyBgColor ?: activeTheme.specialKeyBgColor,
                        options = listOf(0xFF151C2C, 0xFF200F3D, 0xFF0B2038, 0xFF0A0A0A, 0xFFD9E2EC, 0xFF3D1013),
                        onSelect = { hex -> onUpdateSettings { it.copy(overrideSpecialKeyBgColor = hex) } }
                    )
                }
                item {
                    SliderSettingCard("Key Corner Radius", settings.keyCornerRadiusDp, 0f..20f, "${settings.keyCornerRadiusDp.roundToInt()} dp") { v ->
                        onUpdateSettings { it.copy(keyCornerRadiusDp = v) }
                    }
                }
                item {
                    SliderSettingCard("Key Spacing", settings.keySpacingDp, 1.5f..9f, "${"%.1f".format(settings.keySpacingDp)} dp") { v ->
                        onUpdateSettings { it.copy(keySpacingDp = v) }
                    }
                }
                item {
                    SliderSettingCard("Keyboard Height", settings.keyboardHeightScale, 0.78f..1.30f, "${(settings.keyboardHeightScale * 100).roundToInt()}%") { v ->
                        onUpdateSettings { it.copy(keyboardHeightScale = v) }
                    }
                }
                item {
                    SliderSettingCard("Key Font Size", settings.keyFontSizeSp, 13f..23f, "${settings.keyFontSizeSp.roundToInt()} sp") { v ->
                        onUpdateSettings { it.copy(keyFontSizeSp = v) }
                    }
                }
                item {
                    SliderSettingCard("Keyboard Transparency", settings.keyboardAlpha, 0.50f..1.0f, "${(settings.keyboardAlpha * 100).roundToInt()}%") { v ->
                        onUpdateSettings { it.copy(keyboardAlpha = v) }
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Key Borders", style = MaterialTheme.typography.bodyLarge)
                                Switch(checked = settings.keyBordersEnabled, onCheckedChange = { c -> onUpdateSettings { it.copy(keyBordersEnabled = c) } })
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Key Shadows", style = MaterialTheme.typography.bodyLarge)
                                Switch(checked = settings.keyShadowsEnabled, onCheckedChange = { c -> onUpdateSettings { it.copy(keyShadowsEnabled = c) } })
                            }
                        }
                    }
                }
                item {
                    Button(
                        onClick = { showSaveDialog = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Save Styling as Custom Theme")
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Custom Theme") },
            text = {
                OutlinedTextField(
                    value = newThemeName,
                    onValueChange = { newThemeName = it },
                    label = { Text("Theme Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSaveCustomTheme(newThemeName)
                    newThemeName = ""
                    showSaveDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") } }
        )
    }

    themeToRename?.let { target ->
        AlertDialog(
            onDismissRequest = { themeToRename = null },
            title = { Text("Rename Theme") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("New Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameTheme(target, renameText)
                    themeToRename = null
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { themeToRename = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun LiveStudioKeyboardPreview(
    theme: KeyboardThemeConfig,
    settings: KeyboardSettings
) {
    val isMm = KeyboardLanguage.fromId(settings.activeLanguageId).isMyanmar
    val row1 = if (isMm) listOf("ဆ", "တ", "န", "မ", "အ", "ပ", "က", "င", "သ", "စ") else listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
    val row2 = if (isMm) listOf("◌ေ", "◌ျ", "◌ိ", "◌်", "◌့", "◌ြ", "◌ု", "◌ူ", "◌း") else listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
    val radius = settings.keyCornerRadiusDp.dp
    val spacing = settings.keySpacingDp.dp
    val keyH = (30f * settings.keyboardHeightScale).dp
    val spaceLabel = when (settings.activeLanguageId) {
        KeyboardLanguage.MYANMAR_STANDARD.id -> "◀  Unicode  ▶"
        KeyboardLanguage.MYANMAR_PHONETIC.id -> "◀  Phonetic  ▶"
        KeyboardLanguage.ENGLISH_US.id -> "◀  English  ▶"
        else -> "◀  ${KeyboardLanguage.fromId(settings.activeLanguageId).shortBadge}  ▶"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(settings.keyboardAlpha)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(theme.bgStart(), theme.bgEnd())))
            .border(1.dp, theme.border(), RoundedCornerShape(16.dp))
    ) {
        val bgPath = settings.customBgImagePath
        if (!bgPath.isNullOrBlank() && File(bgPath).exists()) {
            val b = settings.customBgBrightness
            val matrix = ColorMatrix().apply { setToScale(b, b, b, 1f) }
            AsyncImage(
                model = File(bgPath),
                contentDescription = "Preview background",
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.colorMatrix(matrix),
                modifier = Modifier
                    .matchParentSize()
                    .alpha(settings.customBgOpacity)
                    .let { if (settings.customBgBlurDp > 0.5f) it.blur(settings.customBgBlurDp.dp) else it }
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color(settings.customBgOverlayHex).copy(alpha = settings.customBgOverlayAlpha))
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                row1.forEach { ch ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(keyH)
                            .clip(RoundedCornerShape(radius))
                            .background(theme.keyBg())
                            .let { if (settings.keyBordersEnabled) it.border(0.8.dp, theme.border(), RoundedCornerShape(radius)) else it },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = ch,
                            color = theme.keyText(),
                            fontFamily = MyanmarKeyboardFontFamily,
                            fontSize = (settings.keyFontSizeSp * 0.78f).sp
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                Spacer(Modifier.weight(0.5f))
                row2.forEach { ch ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(keyH)
                            .clip(RoundedCornerShape(radius))
                            .background(theme.keyBg())
                            .let { if (settings.keyBordersEnabled) it.border(0.8.dp, theme.border(), RoundedCornerShape(radius)) else it },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = ch,
                            color = theme.keyText(),
                            fontFamily = MyanmarKeyboardFontFamily,
                            fontSize = (settings.keyFontSizeSp * 0.78f).sp
                        )
                    }
                }
                Spacer(Modifier.weight(0.5f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                Box(
                    modifier = Modifier.weight(1.3f).height(keyH).clip(RoundedCornerShape(radius)).background(theme.specialKeyBg()),
                    contentAlignment = Alignment.Center
                ) { Text(if (isMm) "◌+" else "#12", color = theme.specialKeyText(), fontFamily = MyanmarKeyboardFontFamily, fontSize = 11.sp) }
                Box(
                    modifier = Modifier.weight(3.8f).height(keyH).clip(RoundedCornerShape(radius)).background(theme.keyBg()),
                    contentAlignment = Alignment.Center
                ) { Text(spaceLabel, color = theme.keyText().copy(alpha = 0.88f), fontFamily = MyanmarKeyboardFontFamily, fontSize = 11.sp) }
                Box(
                    modifier = Modifier
                        .weight(1.4f)
                        .height(keyH)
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
}

@Composable
fun SliderSettingCard(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    displayValue: String,
    onValueChange: (Float) -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(displayValue, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Slider(value = value, onValueChange = onValueChange, valueRange = range)
        }
    }
}

@Composable
private fun ColorSwatchRow(
    title: String,
    selectedHex: Long,
    options: List<Long>,
    onSelect: (Long) -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                options.forEach { hex ->
                    val selected = hex == selectedHex
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .clickable { onSelect(hex) }
                    )
                }
            }
        }
    }
}

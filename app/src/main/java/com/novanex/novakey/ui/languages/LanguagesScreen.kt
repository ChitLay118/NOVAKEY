package com.novanex.novakey.ui.languages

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novanex.novakey.ui.theme.MyanmarKeyboardFontFamily
import com.novanex.novakey.data.local.PersonalWordEntity
import com.novanex.novakey.data.models.KeyboardSettings
import com.novanex.novakey.multilang.LanguageProfile
import com.novanex.novakey.multilang.LanguageSelectorManager
import com.novanex.novakey.multilang.ScriptGroup
import com.novanex.novakey.myanmar.ZawgyiConverter

@Composable
fun LanguagesScreen(
    settings: KeyboardSettings,
    personalWords: List<PersonalWordEntity>,
    availableLanguages: List<LanguageProfile> = LanguageSelectorManager.BUILT_IN_PROFILES,
    onToggleLanguage: (String) -> Unit,
    onMoveLanguage: (String, Int) -> Unit,
    onSetActiveLanguage: (String) -> Unit,
    onAddShortcut: (String, String) -> Unit,
    onDeleteWord: (Long) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var zawgyiInput by remember { mutableStateOf("") }
    var convertedOutput by remember { mutableStateOf("") }
    var shortcutKey by remember { mutableStateOf("") }
    var shortcutExpansion by remember { mutableStateOf("") }
    val clipboardManager = LocalClipboardManager.current

    val profileById = remember(availableLanguages) {
        availableLanguages.associateBy { it.id }
    }
    val enabledProfiles = remember(settings.enabledLanguageIds, profileById) {
        settings.enabledLanguageIds.mapNotNull { id ->
            profileById[id] ?: LanguageSelectorManager.resolveFallbackProfile(id)
        }
    }
    val builtInDisabled = remember(settings.enabledLanguageIds, availableLanguages) {
        availableLanguages.filter {
            it.parsedScriptGroup == ScriptGroup.BUILT_IN && it.id !in settings.enabledLanguageIds
        }
    }
    val groupADisabled = remember(settings.enabledLanguageIds, availableLanguages) {
        availableLanguages.filter {
            it.parsedScriptGroup == ScriptGroup.GROUP_A_CORE && it.id !in settings.enabledLanguageIds
        }
    }
    val groupBDisabled = remember(settings.enabledLanguageIds, availableLanguages) {
        availableLanguages.filter {
            it.parsedScriptGroup == ScriptGroup.GROUP_B_EXTENDED && it.id !in settings.enabledLanguageIds
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Enabled Languages & Layout Order", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Reorder how languages cycle when tapping 🌐 on the keyboard. All language packs work 100% offline.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(enabledProfiles + builtInDisabled, key = { it.id }) { lang ->
            val enabled = lang.id in settings.enabledLanguageIds
            val active = lang.id == settings.activeLanguageId
            val enabledIdx = settings.enabledLanguageIds.indexOf(lang.id)

            LanguagePackCard(
                lang = lang,
                enabled = enabled,
                active = active,
                enabledIdx = enabledIdx,
                enabledCount = settings.enabledLanguageIds.size,
                onMoveLanguage = onMoveLanguage,
                onSetActiveLanguage = onSetActiveLanguage,
                onToggleLanguage = onToggleLanguage
            )
        }

        if (groupADisabled.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    ScriptGroup.GROUP_A_CORE.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(groupADisabled, key = { "ga_${it.id}" }) { lang ->
                LanguagePackCard(
                    lang = lang,
                    enabled = false,
                    active = false,
                    enabledIdx = -1,
                    enabledCount = settings.enabledLanguageIds.size,
                    onMoveLanguage = onMoveLanguage,
                    onSetActiveLanguage = onSetActiveLanguage,
                    onToggleLanguage = onToggleLanguage
                )
            }
        }

        if (groupBDisabled.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    ScriptGroup.GROUP_B_EXTENDED.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(groupBDisabled, key = { "gb_${it.id}" }) { lang ->
                LanguagePackCard(
                    lang = lang,
                    enabled = false,
                    active = false,
                    enabledIdx = -1,
                    enabledCount = settings.enabledLanguageIds.size,
                    onMoveLanguage = onMoveLanguage,
                    onSetActiveLanguage = onSetActiveLanguage,
                    onToggleLanguage = onToggleLanguage
                )
            }
        }

        // Zawgyi Detector & Converter Tool
        item {
            Spacer(Modifier.height(6.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Zawgyi → Myanmar Unicode Converter", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Unicode is always NOVAKEY's default. Paste legacy Zawgyi text below to detect and convert safely without altering other text.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = zawgyiInput,
                        onValueChange = { zawgyiInput = it },
                        label = { Text("Paste Zawgyi or Myanmar text") },
                        textStyle = TextStyle(fontFamily = MyanmarKeyboardFontFamily, fontSize = 15.sp),
                        modifier = Modifier.fillMaxWidth().testTag("zawgyi_input_field")
                    )
                    if (zawgyiInput.isNotBlank()) {
                        val detection = remember(zawgyiInput) { ZawgyiConverter.detect(zawgyiInput) }
                        Text(
                            text = "${detection.reason} (Confidence: ${(detection.confidence * 100).toInt()}%)",
                            color = if (detection.isLikelyZawgyi) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            zawgyiInput = "မဂၤလာပါ ေက်းဇူးတင္ပါတယ္"
                        }) {
                            Text("Load Sample")
                        }
                        Button(
                            onClick = { convertedOutput = ZawgyiConverter.zawgyiToUnicode(zawgyiInput) },
                            modifier = Modifier.weight(1f).testTag("zawgyi_convert_btn")
                        ) {
                            Icon(Icons.Default.SwapHoriz, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Convert to Unicode")
                        }
                    }
                    if (convertedOutput.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = convertedOutput,
                                    fontFamily = MyanmarKeyboardFontFamily,
                                    fontSize = 16.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = {
                                    clipboardManager.setText(AnnotatedString(convertedOutput))
                                    onNotify("Unicode text copied")
                                }) {
                                    Icon(Icons.Default.ContentCopy, "Copy Unicode")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Personal Dictionary & Text Shortcuts
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Personal Dictionary & Shortcuts", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Create custom shortcuts (e.g. 'mgb' → 'မင်္ဂလာပါ'). Stored locally; never synced or learned from password fields.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = shortcutKey,
                            onValueChange = { shortcutKey = it },
                            label = { Text("Shortcut") },
                            singleLine = true,
                            modifier = Modifier.weight(0.4f)
                        )
                        OutlinedTextField(
                            value = shortcutExpansion,
                            onValueChange = { shortcutExpansion = it },
                            label = { Text("Replacement") },
                            textStyle = TextStyle(fontFamily = MyanmarKeyboardFontFamily),
                            singleLine = true,
                            modifier = Modifier.weight(0.6f)
                        )
                    }
                    Button(
                        onClick = {
                            onAddShortcut(shortcutKey, shortcutExpansion)
                            shortcutKey = ""
                            shortcutExpansion = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Shortcut")
                    }
                }
            }
        }

        items(personalWords, key = { it.id }) { word ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(word.word, fontFamily = MyanmarKeyboardFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (word.isUserShortcut) "Shortcut: ${word.shortcut}" else "Learned · Used ${word.frequency}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteWord(word.id) }) {
                        Icon(Icons.Default.Delete, "Delete word", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguagePackCard(
    lang: LanguageProfile,
    enabled: Boolean,
    active: Boolean,
    enabledIdx: Int,
    enabledCount: Int,
    onMoveLanguage: (String, Int) -> Unit,
    onSetActiveLanguage: (String) -> Unit,
    onToggleLanguage: (String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lang_card_${lang.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(lang.displayName, style = MaterialTheme.typography.titleMedium)
                    if (active) {
                        Spacer(Modifier.width(8.dp))
                        Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                "ACTIVE",
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${lang.nativeLabel} · ${lang.unicodeRange}",
                    fontFamily = MyanmarKeyboardFontFamily,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (enabled) {
                IconButton(
                    onClick = { onMoveLanguage(lang.id, -1) },
                    enabled = enabledIdx > 0
                ) {
                    Icon(Icons.Default.ArrowUpward, "Move up", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { onMoveLanguage(lang.id, 1) },
                    enabled = enabledIdx in 0 until (enabledCount - 1)
                ) {
                    Icon(Icons.Default.ArrowDownward, "Move down", modifier = Modifier.size(18.dp))
                }
                if (!active) {
                    OutlinedButton(onClick = { onSetActiveLanguage(lang.id) }) {
                        Text("Use")
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            Switch(
                checked = enabled,
                onCheckedChange = { onToggleLanguage(lang.id) }
            )
        }
    }
}


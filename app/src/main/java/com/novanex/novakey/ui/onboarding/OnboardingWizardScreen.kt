package com.novanex.novakey.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novanex.novakey.R
import com.novanex.novakey.ui.theme.MyanmarKeyboardFontFamily
import com.novanex.novakey.data.models.KeyboardLanguage
import com.novanex.novakey.data.models.KeyboardSettings
import com.novanex.novakey.themes.BuiltInThemes
import com.novanex.novakey.utils.ImeStatus
import com.novanex.novakey.utils.ImeSystemUtils

@Composable
fun OnboardingWizardScreen(
    settings: KeyboardSettings,
    imeStatus: ImeStatus,
    onSelectLanguage: (String) -> Unit,
    onSelectTheme: (String) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    var step by remember { mutableIntStateOf(1) }
    var testInput by remember { mutableStateOf("") }
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 580.dp).fillMaxSize()) {
            // Top progress header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Step $step of 6",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(
                    onClick = onFinish,
                    modifier = Modifier.testTag("onboarding_skip_btn")
                ) {
                    Text("Skip Setup")
                }
            }
            LinearProgressIndicator(
                progress = { step / 6f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            Spacer(Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                AnimatedContent(targetState = step, label = "wizardStep") { currentStep ->
                    when (currentStep) {
                        1 -> StepWelcome()
                        2 -> StepEnableIme(imeStatus = imeStatus, onOpenSettings = {
                            ImeSystemUtils.openEnableKeyboardSettings(context)
                        })
                        3 -> StepSelectDefault(imeStatus = imeStatus, onShowPicker = {
                            ImeSystemUtils.showKeyboardPicker(context)
                        })
                        4 -> StepChooseLayout(
                            activeLangId = settings.activeLanguageId,
                            onSelect = onSelectLanguage
                        )
                        5 -> StepSelectTheme(
                            activeThemeId = settings.activeThemeId,
                            onSelect = onSelectTheme
                        )
                        6 -> StepStartTyping(
                            testInput = testInput,
                            onValueChange = { testInput = it },
                            imeStatus = imeStatus,
                            onPickKeyboard = { ImeSystemUtils.showKeyboardPicker(context) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Wizard Navigation Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (step > 1) {
                    OutlinedButton(
                        onClick = { step-- },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Back")
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }

                Button(
                    onClick = {
                        if (step < 6) step++ else onFinish()
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("onboarding_next_btn")
                ) {
                    Text(if (step == 6) "Enter NOVAKEY Dashboard" else "Continue")
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun StepWelcome() {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Image(
            painter = painterResource(id = R.drawable.img_onboarding_welcome_1794809493116),
            contentDescription = "NOVAKEY futuristic keyboard illustration",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(22.dp))
        )
        Text(
            text = "Welcome to NOVAKEY",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Powered by NOVANEX · Type Smarter. Express Freely.",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Experience precision Myanmar Unicode typing, intelligent Romanized phonetic input, personal custom emotes, and studio-grade themes — engineered 100% offline-first for your privacy.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StepEnableIme(imeStatus: ImeStatus, onOpenSettings: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(Icons.Default.Settings, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
        Text("Enable NOVAKEY in Android Settings", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Android requires you to toggle on third-party keyboards in System Settings before any app can use them.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        StatusCard(
            isReady = imeStatus.isEnabled,
            readyText = "NOVAKEY is enabled in Android Keyboard Settings!",
            pendingText = "Tap below, then switch ON 'NOVAKEY' in the system list."
        )
        Button(
            onClick = onOpenSettings,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("wizard_enable_ime_btn")
        ) {
            Icon(Icons.Default.Settings, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Open Keyboard Settings")
        }
    }
}

@Composable
private fun StepSelectDefault(imeStatus: ImeStatus, onShowPicker: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Icon(Icons.Default.Keyboard, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
        Text("Select NOVAKEY as Default Keyboard", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Choose NOVAKEY in the Android Input Method picker so it appears automatically in messaging, browser, and notes apps.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        StatusCard(
            isReady = imeStatus.isSelectedAsDefault,
            readyText = "NOVAKEY is your active default keyboard!",
            pendingText = if (imeStatus.isEnabled) {
                "Tap below and select 'NOVAKEY' from the picker."
            } else {
                "Enable NOVAKEY in Step 2 first, then select it here."
            }
        )
        Button(
            onClick = onShowPicker,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("wizard_select_ime_btn")
        ) {
            Icon(Icons.Default.Keyboard, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Select Default Keyboard")
        }
    }
}

@Composable
private fun StepChooseLayout(activeLangId: String, onSelect: (String) -> Unit) {
    val options = listOf(
        KeyboardLanguage.MYANMAR_STANDARD,
        KeyboardLanguage.MYANMAR_PHONETIC,
        KeyboardLanguage.ENGLISH_US
    )
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Default.Language, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
        Text("Choose Your Primary Layout", style = MaterialTheme.typography.headlineMedium)
        Text(
            "You can switch instantly anytime using the 🌐 key on the keyboard.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        options.forEach { lang ->
            val selected = lang.id == activeLangId
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (selected) 2.dp else 0.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable { onSelect(lang.id) }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(lang.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            lang.nativeLabel,
                            fontFamily = MyanmarKeyboardFontFamily,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StepSelectTheme(activeThemeId: String, onSelect: (String) -> Unit) {
    val starterThemes = BuiltInThemes.all.take(6)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Default.Palette, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
        Text("Pick a Starter Theme", style = MaterialTheme.typography.headlineMedium)
        Text(
            "12 built-in themes plus custom gallery backgrounds and key styling await in Theme Studio.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        starterThemes.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { theme ->
                    val selected = theme.id == activeThemeId
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(listOf(theme.bgStart(), theme.bgEnd())))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) theme.accent() else theme.border(),
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelect(theme.id) }
                            .padding(14.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(18.dp).clip(CircleShape).background(theme.keyBg()))
                            Box(Modifier.size(18.dp).clip(CircleShape).background(theme.accent()))
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(theme.name, color = theme.keyText(), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepStartTyping(
    testInput: String,
    onValueChange: (String) -> Unit,
    imeStatus: ImeStatus,
    onPickKeyboard: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Start Typing with NOVAKEY", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Tap the text box below to test NOVAKEY right now. Try typing Myanmar Unicode or Phonetic like 'mingalaba'!",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = testInput,
            onValueChange = onValueChange,
            label = { Text("Try typing here (မင်္ဂလာပါ)") },
            modifier = Modifier.fillMaxWidth().height(120.dp)
        )
        if (!imeStatus.isSelectedAsDefault) {
            OutlinedButton(
                onClick = onPickKeyboard,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Switch Keyboard to NOVAKEY")
            }
        }
    }
}

@Composable
private fun StatusCard(isReady: Boolean, readyText: String, pendingText: String) {
    Surface(
        color = if (isReady) Color(0xFF064E3B).copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (isReady) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (isReady) Color(0xFF34D399) else MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (isReady) readyText else pendingText,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

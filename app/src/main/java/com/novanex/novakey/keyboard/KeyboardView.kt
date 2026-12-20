package com.novanex.novakey.keyboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Gif
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardCapslock
import androidx.compose.material.icons.filled.KeyboardTab
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import coil.compose.AsyncImage
import com.novanex.novakey.R
import com.novanex.novakey.ui.theme.MyanmarKeyboardFontFamily
import com.novanex.novakey.NovaKeyApplication
import com.novanex.novakey.data.local.ClipboardEntryEntity
import com.novanex.novakey.data.local.CustomEmoteEntity
import com.novanex.novakey.data.local.EmojiStatEntity
import com.novanex.novakey.data.local.SavedGifEntity
import com.novanex.novakey.data.models.KeyboardLanguage
import com.novanex.novakey.data.models.KeyboardSettings
import com.novanex.novakey.data.models.OneHandedMode
import com.novanex.novakey.data.models.ToolbarItem
import com.novanex.novakey.data.models.VoiceTypingEngine
import com.novanex.novakey.themes.KeyboardThemeConfig
import com.novanex.novakey.ui.voiceai.VoiceDownloadPromptBar
import com.novanex.novakey.ui.voiceai.VoiceOverlayPanel
import com.novanex.novakey.voiceai.VoiceTypingCoordinator
import com.novanex.novakey.voiceai.VoiceUiState
import java.io.File
import kotlin.math.abs

@Composable
fun NovaKeyKeyboardRoot(
    state: KeyboardState,
    settings: KeyboardSettings,
    theme: KeyboardThemeConfig,
    allThemes: List<KeyboardThemeConfig>,
    emotes: List<CustomEmoteEntity>,
    clipboardEntries: List<ClipboardEntryEntity>,
    emojiStats: List<EmojiStatEntity>,
    savedGifs: List<SavedGifEntity>,
    isLandscape: Boolean,
    app: NovaKeyApplication,
    controller: KeyboardController,
    navBarBottomInsetDp: Dp = 0.dp,
    applyNavigationBarInsets: Boolean,
    hasUpdateAvailable: Boolean = false,
    voiceUiState: VoiceUiState = VoiceUiState.Idle,
    voiceRmsLevel: Float = 0f,
    voiceElapsedMs: Long = 0L,
    voiceEngine: VoiceTypingEngine = VoiceTypingEngine.SYSTEM_LITE,
    voicePartialText: String = "",
    voiceLiteLanguageTag: String = VoiceTypingCoordinator.LANG_MYANMAR
) {
    val baseRowHeight = if (isLandscape) 32.dp else 41.dp
    val scaledRowHeight = (baseRowHeight.value * settings.keyboardHeightScale).dp
    val rows = remember(state.activeLanguageId, state.layer, state.shiftState, settings) {
        KeyboardLayoutManager.getRows(state.activeLanguageId, state.layer, state.shiftState, settings)
    }
    val effectiveRowHeight = if (rows.size <= 4) {
        (scaledRowHeight.value * 1.18f).dp
    } else {
        scaledRowHeight
    }
    val numberStripKeys = remember(state.activeLanguageId) {
        KeyboardLayoutManager.getNumberStripKeys(state.activeLanguageId)
    }
    val keyboardFontFamily = remember(state.activeLanguageId) {
        app.extendedFontManager.fontFamilyFor(
            app.languageSelectorManager.findProfile(state.activeLanguageId)
        )
    }

    val rgbBorderColor = if (theme.isRgbAnimated) {
        val transition = rememberInfiniteTransition(label = "rgb")
        val animColor by transition.animateColor(
            initialValue = Color(0xFF00FFA3),
            targetValue = Color(0xFFEC4899),
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "rgbColor"
        )
        animColor
    } else {
        theme.border()
    }

    val composeNavBarBottom = if (applyNavigationBarInsets) {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    } else {
        0.dp
    }
    val effectiveBottomInset = if (applyNavigationBarInsets) {
        maxOf(composeNavBarBottom, navBarBottomInsetDp)
    } else {
        0.dp
    }

    val rootModifier = Modifier
        .fillMaxWidth()
        .alpha(settings.keyboardAlpha)

    Box(modifier = rootModifier) {
        // 1. Background gradient
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(listOf(theme.bgStart(), theme.bgEnd()))
                )
        )

        // 2. Optional user Gallery background photo with brightness, opacity, blur & overlay
        val bgPath = settings.customBgImagePath
        if (!bgPath.isNullOrBlank() && File(bgPath).exists()) {
            val b = settings.customBgBrightness
            val brightnessMatrix = ColorMatrix().apply { setToScale(b, b, b, 1f) }
            AsyncImage(
                model = File(bgPath),
                contentDescription = "Custom keyboard background",
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.colorMatrix(brightnessMatrix),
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

        // One-handed width & alignment wrapper — padded ABOVE the system navigation bar
        // while the theme background & custom photo above extend full-bleed behind the nav bar.
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = effectiveBottomInset)
        ) {
            val availableWidth = maxWidth
            val widthFraction = if (settings.oneHandedMode == OneHandedMode.OFF) {
                settings.keyboardWidthScale
            } else {
                settings.keyboardWidthScale.coerceAtMost(0.86f)
            }
            val align = when (settings.oneHandedMode) {
                OneHandedMode.LEFT -> Alignment.CenterStart
                OneHandedMode.RIGHT -> Alignment.CenterEnd
                OneHandedMode.OFF -> Alignment.Center
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth(widthFraction)
                    .align(align)
            ) {
                // Fixed-height Top Strip (Quick Symbols / Feature Bar / Number Row)
                // Single atomic TopStripMode prevents any height change or 1-frame jump.
                KeyboardHeaderBar(
                    state = state,
                    settings = settings,
                    theme = theme,
                    maxAvailableWidth = availableWidth,
                    numberStripKeys = numberStripKeys,
                    keyboardFontFamily = keyboardFontFamily,
                    controller = controller,
                    hasUpdateAvailable = hasUpdateAvailable,
                    voiceUiState = voiceUiState
                )

                AnimatedVisibility(
                    visible = voiceUiState is VoiceUiState.PromptDownload,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    VoiceDownloadPromptBar(
                        theme = theme,
                        onOpenDownload = { controller.openVoiceDownloadSettings() },
                        onUseLite = { controller.switchToVoiceLite() },
                        onDismiss = { controller.dismissVoicePrompt() }
                    )
                }

                val showVoiceOverlay = voiceUiState is VoiceUiState.Listening ||
                    voiceUiState is VoiceUiState.Transcribing ||
                    voiceUiState is VoiceUiState.Error

                if (showVoiceOverlay) {
                    val overlayHeight = (scaledRowHeight * 4) + (settings.keySpacingDp.dp * 5)
                    VoiceOverlayPanel(
                        voiceState = voiceUiState,
                        voiceEngine = voiceEngine,
                        partialText = voicePartialText,
                        liteLanguageTag = voiceLiteLanguageTag,
                        rmsLevel = voiceRmsLevel,
                        elapsedMs = voiceElapsedMs,
                        panelHeight = overlayHeight.coerceAtLeast(196.dp),
                        theme = theme,
                        onStopAndTranscribe = { controller.stopAndTranscribeVoice() },
                        onCancel = { controller.cancelVoiceTyping() },
                        onRetryMic = { controller.triggerVoiceMic() },
                        onToggleLiteLanguage = { controller.toggleVoiceLiteLanguage() }
                    )
                } else if (state.activePanel == KeyboardPanel.KEYS) {
                    val keySpacing = settings.keySpacingDp.dp

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(keySpacing)
                    ) {
                        rows.forEach { row ->
                            val centerNineKeyRow = row.size == 9 && row.all { it.weight == 1f }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(keySpacing)
                            ) {
                                if (centerNineKeyRow) {
                                    Spacer(Modifier.weight(0.5f))
                                }
                                row.forEach { key ->
                                    KeyboardKeyView(
                                        key = key,
                                        state = state,
                                        settings = settings,
                                        theme = theme,
                                        borderColor = rgbBorderColor,
                                        keyHeight = effectiveRowHeight,
                                        modifier = Modifier.weight(key.weight),
                                        controller = controller,
                                        fontFamily = keyboardFontFamily
                                    )
                                }
                                if (centerNineKeyRow) {
                                    Spacer(Modifier.weight(0.5f))
                                }
                            }
                        }
                    }
                } else {
                    val panelHeight = (scaledRowHeight * 5) + (settings.keySpacingDp.dp * 6)
                    KeyboardSubPanelHost(
                        panel = state.activePanel,
                        panelHeight = panelHeight.coerceAtLeast(220.dp),
                        state = state,
                        settings = settings,
                        theme = theme,
                        allThemes = allThemes,
                        emotes = emotes,
                        clipboardEntries = clipboardEntries,
                        emojiStats = emojiStats,
                        savedGifs = savedGifs,
                        app = app,
                        controller = controller
                    )
                }
            }
        }
    }
}

private val TopStripHeight = 38.dp

@Composable
private fun KeyboardHeaderBar(
    state: KeyboardState,
    settings: KeyboardSettings,
    theme: KeyboardThemeConfig,
    maxAvailableWidth: Dp,
    numberStripKeys: List<KeySpec>,
    keyboardFontFamily: FontFamily,
    controller: KeyboardController,
    hasUpdateAvailable: Boolean = false,
    voiceUiState: VoiceUiState = VoiceUiState.Idle
) {
    val isMmStandard = state.activeLanguageId == KeyboardLanguage.MYANMAR_STANDARD.id
    val effectiveMode = if (state.topStripMode == TopStripMode.NUMBERS && state.layer != KeyboardLayer.ALPHA) {
        TopStripMode.QUICK_SYMBOLS
    } else {
        state.topStripMode
    }

    // Single fixed-height container matching the tallest strip (38.dp) so IME height never changes.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(TopStripHeight)
            .background(theme.toolbarBg().copy(alpha = 0.94f))
            .testTag("top_strip_container"),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = effectiveMode,
            transitionSpec = {
                (fadeIn(tween(80)) togetherWith fadeOut(tween(60))) using null
            },
            label = "top_strip_mode"
        ) { mode ->
            when (mode) {
                TopStripMode.QUICK_SYMBOLS -> QuickSymbolsStripRow(
                    state = state,
                    theme = theme,
                    isMmStandard = isMmStandard,
                    hasUpdateAvailable = hasUpdateAvailable,
                    voiceUiState = voiceUiState,
                    controller = controller
                )
                TopStripMode.FEATURES -> FeatureBarStripRow(
                    state = state,
                    settings = settings,
                    theme = theme,
                    maxAvailableWidth = maxAvailableWidth,
                    controller = controller
                )
                TopStripMode.NUMBERS -> NumberStripRow(
                    numberStripKeys = numberStripKeys,
                    settings = settings,
                    theme = theme,
                    isMmStandard = isMmStandard,
                    keyboardFontFamily = keyboardFontFamily,
                    controller = controller
                )
            }
        }
    }
}

@Composable
private fun QuickSymbolsStripRow(
    state: KeyboardState,
    theme: KeyboardThemeConfig,
    isMmStandard: Boolean,
    hasUpdateAvailable: Boolean,
    voiceUiState: VoiceUiState,
    controller: KeyboardController
) {
    val showCandidates = !state.isPasswordField &&
        (state.composingPhonetic.isNotEmpty() || state.candidates.isNotEmpty())

    // Always-visible sleek compact bar:
    // [ NOVAKEY App Icon ] [ NOVAKEY / Suggestions ] [ Update? ] [ Telegram Channel ]   [ Mic ] [ 123 ] [ Features ]
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // 1. NOVAKEY App Icon (opens NOVAKEY Companion App / Settings)
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .border(1.dp, theme.accent().copy(alpha = 0.55f), CircleShape)
                .clickable { controller.openAppSettings() }
                .testTag("header_novakey_icon"),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_novakey_logo_1794809492287),
                contentDescription = "NOVAKEY",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(28.dp).clip(CircleShape)
            )
        }

        // 2. Live Phonetic / Suggestions, Private Mode, or NOVAKEY text
        when {
            showCandidates -> {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.composingPhonetic.isNotEmpty()) {
                            Surface(
                                color = theme.accent().copy(alpha = 0.22f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .clickable { controller.clearPhoneticBuffer() }
                            ) {
                                Text(
                                    text = state.composingPhonetic,
                                    color = theme.accent(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            state.candidates.forEachIndexed { idx, word ->
                                Surface(
                                    color = if (idx == 0 && state.composingPhonetic.isNotEmpty()) {
                                        theme.accent().copy(alpha = 0.18f)
                                    } else {
                                        Color.Transparent
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.clickable { controller.selectCandidate(word) }
                                ) {
                                    Text(
                                        text = word,
                                        color = theme.keyText(),
                                        fontFamily = MyanmarKeyboardFontFamily,
                                        fontSize = 14.sp,
                                        fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            state.isPasswordField -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, "Private input", tint = theme.accent(), modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Private Mode", color = theme.specialKeyText(), fontSize = 11.sp, maxLines = 1)
                }
            }
            else -> {
                Text(
                    text = "NOVAKEY",
                    color = theme.specialKeyText().copy(alpha = 0.55f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    maxLines = 1
                )
            }
        }

        // 3. Update indicator (shown beside NOVAKEY text when an update is available)
        if (hasUpdateAvailable) {
            Surface(
                color = Color(0xFF22D3EE),
                contentColor = Color(0xFF002026),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .height(26.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { controller.openAppUpdate() }
                    .testTag("header_update_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = "Update available",
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "UPDATE",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp,
                        maxLines = 1
                    )
                }
            }
        }

        // 4. Always-visible Telegram Channel icon right after NOVAKEY / Update, before 123 & Features
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color(0xFF0088CC).copy(alpha = 0.20f))
                .border(0.8.dp, Color(0xFF29B6F6).copy(alpha = 0.6f), CircleShape)
                .clickable { controller.openTelegramChannel() }
                .testTag("header_telegram_channel"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_telegram),
                contentDescription = "NOVAKEY Telegram Channel",
                tint = Color(0xFF29B6F6),
                modifier = Modifier.size(16.dp)
            )
        }

        if (!showCandidates) {
            Spacer(Modifier.weight(1f))
        }

        // 5. Offline Voice Typing Mic Toggle (Nara SAR)
        val micActive = voiceUiState is VoiceUiState.Listening || voiceUiState is VoiceUiState.Transcribing
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (micActive) theme.accent().copy(alpha = 0.24f) else theme.specialKeyBg()
                )
                .border(
                    width = 0.8.dp,
                    color = if (micActive) theme.accent() else theme.border(),
                    shape = RoundedCornerShape(8.dp)
                )
                .clickable { controller.triggerVoiceMic() }
                .testTag("header_voice_mic_btn"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = "Voice Typing",
                tint = if (micActive) theme.accent() else theme.toolbarIcon(),
                modifier = Modifier.size(16.dp)
            )
        }

        // 6. Dedicated Number Row Toggle Button
        val numActive = state.topStripMode == TopStripMode.NUMBERS
        Box(
            modifier = Modifier
                .height(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (numActive) theme.accent().copy(alpha = 0.24f) else theme.specialKeyBg()
                )
                .border(
                    width = 0.8.dp,
                    color = if (numActive) theme.accent() else theme.border(),
                    shape = RoundedCornerShape(8.dp)
                )
                .clickable { controller.toggleNumberRow() }
                .padding(horizontal = 8.dp)
                .testTag("header_toggle_number_row"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isMmStandard) "၁၂၃" else "123",
                color = if (numActive) theme.accent() else theme.toolbarIcon(),
                fontFamily = MyanmarKeyboardFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        // 7. Dedicated Feature Row Toggle Button
        val featureActive = state.topStripMode == TopStripMode.FEATURES || state.activePanel != KeyboardPanel.KEYS
        Box(
            modifier = Modifier
                .size(width = 34.dp, height = 28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (featureActive) theme.accent().copy(alpha = 0.24f) else theme.specialKeyBg()
                )
                .border(
                    width = 0.8.dp,
                    color = if (featureActive) theme.accent() else theme.border(),
                    shape = RoundedCornerShape(8.dp)
                )
                .clickable { controller.toggleFeatureBar() }
                .testTag("header_toggle_feature_row"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Widgets,
                contentDescription = "Toggle Features Bar",
                tint = if (featureActive) theme.accent() else theme.toolbarIcon(),
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun FeatureBarStripRow(
    state: KeyboardState,
    settings: KeyboardSettings,
    theme: KeyboardThemeConfig,
    maxAvailableWidth: Dp,
    controller: KeyboardController
) {
    val maxVisible = if (maxAvailableWidth < 340.dp) 7 else 9
    val visibleItems = settings.toolbarOrder.take(maxVisible)
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp)
            .testTag("collapsible_feature_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        visibleItems.forEach { itemId ->
            val item = ToolbarItem.entries.firstOrNull { it.id == itemId } ?: return@forEach
            val targetPanel = when (item) {
                ToolbarItem.EMOJI -> KeyboardPanel.EMOJI
                ToolbarItem.CALCULATOR -> KeyboardPanel.CALCULATOR
                ToolbarItem.GIF -> KeyboardPanel.GIFS
                ToolbarItem.STICKERS -> KeyboardPanel.STICKERS
                ToolbarItem.EMOTES -> KeyboardPanel.EMOTES
                ToolbarItem.CLIPBOARD -> KeyboardPanel.CLIPBOARD
                ToolbarItem.THEMES -> KeyboardPanel.THEMES
                ToolbarItem.MORE -> KeyboardPanel.MORE_TOOLS
                ToolbarItem.SETTINGS -> null
            }
            val active = targetPanel != null && state.activePanel == targetPanel
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) theme.accent().copy(alpha = 0.22f) else Color.Transparent)
                    .clickable {
                        if (item == ToolbarItem.SETTINGS) {
                            controller.openAppSettings()
                        } else if (targetPanel != null) {
                            controller.togglePanel(targetPanel)
                        }
                    }
                    .testTag("feature_item_${item.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = toolbarIcon(item),
                    contentDescription = item.label,
                    tint = if (active) theme.accent() else theme.toolbarIcon(),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.width(2.dp))
        Box(
            modifier = Modifier
                .size(width = 34.dp, height = 28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(theme.accent().copy(alpha = 0.24f))
                .border(0.8.dp, theme.accent(), RoundedCornerShape(8.dp))
                .clickable { controller.toggleFeatureBar() }
                .testTag("header_toggle_feature_row"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowUp,
                contentDescription = "Close Features Bar",
                tint = theme.accent(),
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
private fun NumberStripRow(
    numberStripKeys: List<KeySpec>,
    settings: KeyboardSettings,
    theme: KeyboardThemeConfig,
    isMmStandard: Boolean,
    keyboardFontFamily: FontFamily,
    controller: KeyboardController
) {
    val keySpacing = settings.keySpacingDp.dp
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 4.dp)
            .testTag("collapsible_number_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(keySpacing)
    ) {
        numberStripKeys.forEach { numKey ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(theme.specialKeyBg().copy(alpha = 0.55f))
                    .clickable { controller.onKeyTap(numKey) }
                    .testTag("key_${numKey.id}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = numKey.label,
                    color = theme.keyText().copy(alpha = 0.94f),
                    fontFamily = keyboardFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        Box(
            modifier = Modifier
                .height(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(theme.accent().copy(alpha = 0.24f))
                .border(0.8.dp, theme.accent(), RoundedCornerShape(8.dp))
                .clickable { controller.toggleNumberRow() }
                .padding(horizontal = 7.dp)
                .testTag("header_toggle_number_row"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isMmStandard) "၁၂၃" else "123",
                color = theme.accent(),
                fontFamily = MyanmarKeyboardFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

private fun toolbarIcon(item: ToolbarItem): ImageVector = when (item) {
    ToolbarItem.EMOJI -> Icons.Default.EmojiEmotions
    ToolbarItem.CALCULATOR -> Icons.Default.Calculate
    ToolbarItem.GIF -> Icons.Default.Gif
    ToolbarItem.STICKERS -> Icons.Default.StickyNote2
    ToolbarItem.EMOTES -> Icons.Default.Face
    ToolbarItem.CLIPBOARD -> Icons.Default.ContentPaste
    ToolbarItem.THEMES -> Icons.Default.Palette
    ToolbarItem.SETTINGS -> Icons.Default.Settings
    ToolbarItem.MORE -> Icons.Default.Build
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeyboardKeyView(
    key: KeySpec,
    state: KeyboardState,
    settings: KeyboardSettings,
    theme: KeyboardThemeConfig,
    borderColor: Color,
    keyHeight: Dp,
    modifier: Modifier = Modifier,
    controller: KeyboardController,
    fontFamily: FontFamily = MyanmarKeyboardFontFamily
) {
    // Empty blank slot (used in Numpad Row 1 right cell)
    if (key.role == KeyRole.SPACER) {
        Spacer(modifier = modifier.height(keyHeight))
        return
    }

    var showLongPressMenu by remember { mutableStateOf(false) }
    var isBackspacePressed by remember { mutableStateOf(false) }
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val isTapPressed by interactionSource.collectIsPressedAsState()
    val isPressed = isBackspacePressed || isTapPressed

    val isSpecial = key.isDarkKey || (
        key.role != KeyRole.CHAR &&
            key.role != KeyRole.SPACE &&
            key.role != KeyRole.SWITCH_ALPHA
        )
    val isEnter = key.role == KeyRole.ENTER
    val isShiftActive = key.role == KeyRole.SHIFT && state.shiftState != ShiftState.OFF
    val useAccentEnter = isEnter && theme.id != "midnight_black"

    val bgColor = when {
        useAccentEnter -> theme.accent()
        isShiftActive -> if (theme.id == "midnight_black") theme.keyBg() else theme.accent().copy(alpha = 0.30f)
        isSpecial -> theme.specialKeyBg()
        else -> theme.keyBg()
    }
    val textColor = when {
        useAccentEnter -> theme.popupText()
        isShiftActive && theme.id != "midnight_black" -> theme.accent()
        isSpecial -> theme.specialKeyText()
        else -> theme.keyText()
    }

    val displayLabel = when (key.role) {
        KeyRole.ENTER -> state.enterLabel
        else -> if (state.shiftState != ShiftState.OFF) key.shiftLabel else key.label
    }
    val displayHint = if (state.shiftState != ShiftState.OFF) {
        key.shiftHint.ifEmpty { key.hint }
    } else {
        key.hint
    }

    val shape = RoundedCornerShape(settings.keyCornerRadiusDp.dp)

    Box(modifier = modifier.height(keyHeight).testTag("key_${key.id}")) {
        val baseMod = Modifier
            .fillMaxSize()
            .let {
                if (settings.keyShadowsEnabled) {
                    it.shadow(elevation = 1.5.dp, shape = shape, clip = false)
                } else {
                    it
                }
            }
            .clip(shape)
            .background(if (isPressed) bgColor.copy(alpha = 0.72f) else bgColor)
            .let {
                if (settings.keyBordersEnabled) {
                    it.border(theme.defaultBorderWidthDp.dp, borderColor, shape)
                } else {
                    it
                }
            }

        val interactiveMod = when (key.role) {
            KeyRole.BACKSPACE -> baseMod.pointerInput(key.id) {
                detectTapGestures(
                    onPress = {
                        isBackspacePressed = true
                        controller.onKeyTap(key)
                        controller.startBackspaceRepeat()
                        tryAwaitRelease()
                        controller.stopBackspaceRepeat()
                        isBackspacePressed = false
                    }
                )
            }
            KeyRole.SPACE -> {
                var dragAccum by remember { mutableFloatStateOf(0f) }
                var switchedInDrag by remember { mutableStateOf(false) }
                baseMod
                    .pointerInput(key.id) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                dragAccum = 0f
                                switchedInDrag = false
                            },
                            onHorizontalDrag = { _, dragAmount ->
                                dragAccum += dragAmount
                                if (!switchedInDrag && abs(dragAccum) > 48f) {
                                    controller.cycleLanguageByDelta(if (dragAccum > 0f) 1 else -1)
                                    switchedInDrag = true
                                }
                            }
                        )
                    }
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = androidx.compose.foundation.LocalIndication.current,
                        onClick = { controller.onKeyTap(key) },
                        onLongClick = { controller.onLongPressLanguageSwitch() }
                    )
            }
            else -> baseMod.combinedClickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = { controller.onKeyTap(key) },
                onLongClick = {
                    when {
                        key.role == KeyRole.SWITCH_LANGUAGE || key.role == KeyRole.SWITCH_ALPHA -> {
                            controller.onLongPressLanguageSwitch()
                        }
                        key.id == "qa_numpad" -> controller.openSymbols1()
                        settings.longPressShortcutsEnabled && key.longPressOptions.isNotEmpty() -> {
                            showLongPressMenu = true
                        }
                    }
                }
            )
        }

        Box(modifier = interactiveMod, contentAlignment = Alignment.Center) {
            when {
                key.id == "qa_themes" -> Icon(
                    Icons.Default.Sync,
                    contentDescription = "Themes & quick switch",
                    tint = textColor,
                    modifier = Modifier.size(19.dp)
                )
                key.id == "qa_emotes" -> Icon(
                    Icons.Default.StickyNote2,
                    contentDescription = "Emotes & Stickers",
                    tint = textColor,
                    modifier = Modifier.size(19.dp)
                )
                key.id == "qa_tools" -> Icon(
                    Icons.Default.CompareArrows,
                    contentDescription = "Tools & Converter",
                    tint = textColor,
                    modifier = Modifier.size(19.dp)
                )
                key.id == "qa_emoji" || key.role == KeyRole.EMOJI -> Icon(
                    Icons.Default.SentimentSatisfiedAlt,
                    contentDescription = "Emoji",
                    tint = textColor,
                    modifier = Modifier.size(19.dp)
                )
                key.id == "qa_numpad" -> Icon(
                    Icons.Default.Dialpad,
                    contentDescription = "Numpad & Symbols",
                    tint = textColor,
                    modifier = Modifier.size(18.dp)
                )
                key.id == "sym_clip" -> Icon(
                    Icons.Default.ContentPaste,
                    contentDescription = "Clipboard",
                    tint = textColor,
                    modifier = Modifier.size(18.dp)
                )
                key.role == KeyRole.BACKSPACE -> Icon(
                    Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = "Backspace",
                    tint = textColor,
                    modifier = Modifier.size(20.dp)
                )
                key.role == KeyRole.SHIFT -> Icon(
                    Icons.Default.KeyboardCapslock,
                    contentDescription = "Shift",
                    tint = textColor,
                    modifier = Modifier.size(21.dp)
                )
                key.role == KeyRole.SWITCH_LANGUAGE -> Icon(
                    Icons.Default.Language,
                    contentDescription = "Switch language",
                    tint = textColor,
                    modifier = Modifier.size(19.dp)
                )
                key.role == KeyRole.TAB -> Icon(
                    Icons.Default.KeyboardTab,
                    contentDescription = "Tab",
                    tint = textColor,
                    modifier = Modifier.size(19.dp)
                )
                key.role == KeyRole.ARROW_LEFT -> Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Cursor Left",
                    tint = textColor,
                    modifier = Modifier.size(20.dp)
                )
                key.role == KeyRole.ARROW_UP -> Icon(
                    Icons.Default.KeyboardArrowUp,
                    contentDescription = "Cursor Up",
                    tint = textColor,
                    modifier = Modifier.size(20.dp)
                )
                key.role == KeyRole.ARROW_DOWN -> Icon(
                    Icons.Default.KeyboardArrowDown,
                    contentDescription = "Cursor Down",
                    tint = textColor,
                    modifier = Modifier.size(20.dp)
                )
                key.role == KeyRole.ARROW_RIGHT -> Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Cursor Right",
                    tint = textColor,
                    modifier = Modifier.size(20.dp)
                )
                key.role == KeyRole.ENTER -> {
                    if (displayLabel == "↵") {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardReturn,
                            contentDescription = "Enter",
                            tint = textColor,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text(
                            text = displayLabel,
                            color = textColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
                key.role == KeyRole.SPACE || key.role == KeyRole.SWITCH_ALPHA -> {
                    Text(
                        text = displayLabel,
                        color = theme.keyText().copy(alpha = 0.92f),
                        fontFamily = fontFamily,
                        fontSize = if (key.role == KeyRole.SWITCH_ALPHA) 15.sp else 13.sp,
                        fontWeight = if (key.role == KeyRole.SWITCH_ALPHA) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = null,
                        tint = theme.specialKeyText().copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(bottom = 3.dp, end = 5.dp)
                            .size(10.dp)
                    )
                }
                else -> {
                    val isCompactSymLabel = key.id == "s2_esc" || key.id == "sym_toggle" || key.id == "sym2_toggle" || key.id == "sym1_back"
                    val isNumpadChar = state.layer == KeyboardLayer.NUMPAD && key.role == KeyRole.CHAR
                    Text(
                        text = displayLabel,
                        color = textColor,
                        fontFamily = fontFamily,
                        fontSize = when {
                            isCompactSymLabel -> 13.sp
                            isNumpadChar -> (settings.keyFontSizeSp + 3f).sp
                            else -> settings.keyFontSizeSp.sp
                        },
                        fontWeight = if (isNumpadChar) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1
                    )
                    if (displayHint.isNotEmpty() && settings.longPressShortcutsEnabled) {
                        Text(
                            text = displayHint,
                            color = theme.specialKeyText().copy(alpha = 0.68f),
                            fontFamily = fontFamily,
                            fontSize = 9.sp,
                            maxLines = 1,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(bottom = 1.dp, end = 3.dp)
                        )
                    }
                }
            }
        }

        // Floating key popup preview on press (when enabled)
        if (isPressed && settings.keyPopupEnabled && key.role == KeyRole.CHAR) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -106)
            ) {
                Surface(
                    color = theme.popupBg(),
                    shape = RoundedCornerShape(10.dp),
                    shadowElevation = 6.dp
                ) {
                    Box(
                        modifier = Modifier.size(44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayLabel,
                            color = theme.popupText(),
                            fontFamily = fontFamily,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Long-press alternative character selector popup
        if (showLongPressMenu && key.longPressOptions.isNotEmpty()) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -112),
                onDismissRequest = { showLongPressMenu = false }
            ) {
                Surface(
                    color = theme.toolbarBg(),
                    shape = RoundedCornerShape(12.dp),
                    shadowElevation = 8.dp,
                    modifier = Modifier.border(1.dp, theme.accent(), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        key.longPressOptions.forEach { option ->
                            val cp = if (option.isNotEmpty()) option.codePointAt(0) else 0
                            val isCombiningOption = option.length == 1 && (
                                cp in 0x102B..0x103F ||
                                    cp in 0x105E..0x1064 ||
                                    cp in 0x1071..0x1074 ||
                                    cp in 0x1082..0x108D ||
                                    cp == 0xAA7B || cp == 0xAA7C || cp == 0xA9E5
                                )
                            val optionDisplay = if (isCombiningOption) "\u25CC$option" else option
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.keyBg())
                                    .clickable {
                                        controller.onKeyLongPressOption(option)
                                        showLongPressMenu = false
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = optionDisplay,
                                    color = theme.keyText(),
                                    fontFamily = fontFamily,
                                    fontSize = 16.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

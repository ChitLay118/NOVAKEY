package com.novanex.novakey.data.models

enum class KeyboardLanguage(
    val id: String,
    val displayName: String,
    val nativeLabel: String,
    val shortBadge: String,
    val isMyanmar: Boolean,
    val isPhonetic: Boolean = false,
    val isLocallyBundledPack: Boolean = true
) {
    MYANMAR_STANDARD(
        id = "my_standard",
        displayName = "Myanmar (Unicode)",
        nativeLabel = "မြန်မာ (ယူနီကုဒ်)",
        shortBadge = "မြန်မာ",
        isMyanmar = true
    ),
    MYANMAR_PHONETIC(
        id = "my_phonetic",
        displayName = "Myanmar (Phonetic)",
        nativeLabel = "မြန်မာ (အသံထွက်)",
        shortBadge = "MY·PH",
        isMyanmar = true,
        isPhonetic = true
    ),
    ENGLISH_US(
        id = "en_us",
        displayName = "English (US)",
        nativeLabel = "English QWERTY",
        shortBadge = "EN",
        isMyanmar = false
    ),
    SHAN(
        id = "shn",
        displayName = "Shan (Unicode)",
        nativeLabel = "လိၵ်ႈတႆး",
        shortBadge = "တႆး",
        isMyanmar = true
    ),
    MON(
        id = "mnw",
        displayName = "Mon (Unicode)",
        nativeLabel = "ဘာသာမန်",
        shortBadge = "မန်",
        isMyanmar = true
    ),
    KAREN(
        id = "ksw",
        displayName = "S'gaw Karen",
        nativeLabel = "ကညီကျိာ်",
        shortBadge = "ကညီ",
        isMyanmar = true
    );

    companion object {
        fun fromId(id: String): KeyboardLanguage =
            entries.firstOrNull { it.id == id } ?: MYANMAR_STANDARD
    }
}

enum class ToolbarItem(val id: String, val label: String) {
    EMOJI("emoji", "Emoji"),
    CALCULATOR("calculator", "Calculator"),
    CLIPBOARD("clipboard", "Clipboard"),
    THEMES("themes", "Themes"),
    EMOTES("emotes", "Emotes"),
    STICKERS("stickers", "Stickers"),
    GIF("gif", "GIF"),
    SETTINGS("settings", "Settings"),
    MORE("more", "More")
}

enum class OneHandedMode(val id: String, val label: String) {
    OFF("off", "Full Width"),
    LEFT("left", "Left-Handed"),
    RIGHT("right", "Right-Handed")
}

enum class AppThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    DARK("dark", "Dark"),
    LIGHT("light", "Light")
}

enum class MyanmarInputStyle(
    val id: String,
    val displayName: String,
    val description: String
) {
    GBOARD_STYLE(
        id = "gboard",
        displayName = "Gboard Style",
        description = "Use the existing NOVAKEY Myanmar input behavior."
    ),
    BAGAN_STYLE(
        id = "bagan",
        displayName = "Bagan Style",
        description = "Use the new Bagan-inspired Myanmar input behavior."
    );

    companion object {
        fun fromId(id: String?): MyanmarInputStyle =
            entries.firstOrNull { it.id == id } ?: GBOARD_STYLE
    }
}

enum class VoiceTypingEngine(
    val id: String,
    val displayName: String
) {
    SYSTEM_LITE(
        id = "system_lite",
        displayName = "Voice Typing (Lite)"
    ),
    NARA_SAR(
        id = "nara_sar",
        displayName = "Nara SAR (Offline AI)"
    );

    companion object {
        fun fromId(id: String?): VoiceTypingEngine =
            entries.firstOrNull { it.id == id } ?: SYSTEM_LITE
    }
}

data class KeyboardSettings(
    val activeLanguageId: String = KeyboardLanguage.MYANMAR_STANDARD.id,
    val myanmarInputStyle: MyanmarInputStyle = MyanmarInputStyle.GBOARD_STYLE,
    val voiceTypingEngine: VoiceTypingEngine = VoiceTypingEngine.SYSTEM_LITE,
    val enabledLanguageIds: List<String> = listOf(
        KeyboardLanguage.MYANMAR_STANDARD.id,
        KeyboardLanguage.MYANMAR_PHONETIC.id,
        KeyboardLanguage.ENGLISH_US.id
    ),
    val activeThemeId: String = "midnight_black",
    val keyboardHeightScale: Float = 1.0f, // 0.78f .. 1.30f
    val keyboardWidthScale: Float = 1.0f,  // 0.80f .. 1.0f
    val oneHandedMode: OneHandedMode = OneHandedMode.OFF,
    val keySpacingDp: Float = 4.5f,
    val keyCornerRadiusDp: Float = 9f,
    val keyBordersEnabled: Boolean = true,
    val keyShadowsEnabled: Boolean = true,
    val keyFontSizeSp: Float = 18f,
    val keyboardAlpha: Float = 1.0f,
    val vibrationEnabled: Boolean = true,
    val vibrationIntensity: Int = 35, // 1..100
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.55f,
    val keyPopupEnabled: Boolean = true,
    val longPressShortcutsEnabled: Boolean = true,
    val numberRowEnabled: Boolean = false,
    val showEmojiKey: Boolean = true,
    val showLanguageSwitchKey: Boolean = true,
    val autoCapitalization: Boolean = true,
    val doubleSpacePeriod: Boolean = true,
    val autoCorrect: Boolean = false,
    val nextWordPrediction: Boolean = true,
    val clipboardHistoryEnabled: Boolean = true,
    val zawgyiClipboardPrompt: Boolean = true,
    val toolbarOrder: List<String> = ToolbarItem.entries.map { it.id },
    val onboardingCompleted: Boolean = false,
    val appThemeMode: AppThemeMode = AppThemeMode.DARK,
    val onlineGifSearchEnabled: Boolean = false,
    val giphyApiKey: String = "",
    val onlineTranslateEnabled: Boolean = false,
    // Custom background overrides (optional on top of active theme)
    val customBgImagePath: String? = null,
    val customBgBrightness: Float = 0.75f,
    val customBgOpacity: Float = 0.90f,
    val customBgBlurDp: Float = 0f,
    val customBgOverlayHex: Long = 0xFF090D16,
    val customBgOverlayAlpha: Float = 0.35f,
    // Custom key appearance overrides (null = use active theme's values)
    val overrideKeyBgColor: Long? = null,
    val overrideKeyTextColor: Long? = null,
    val overrideSpecialKeyBgColor: Long? = null,
    val overrideSpecialKeyTextColor: Long? = null
)

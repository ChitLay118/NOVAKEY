package com.novanex.novakey.keyboard

enum class KeyboardLayer {
    ALPHA,
    NUMPAD,
    SYMBOLS_1,
    SYMBOLS_2
}

enum class ShiftState {
    OFF,
    SHIFTED,
    CAPS_LOCK
}

enum class KeyboardPanel {
    KEYS,
    EMOJI,
    EMOTES,
    STICKERS,
    GIFS,
    CLIPBOARD,
    THEMES,
    CALCULATOR,
    MORE_TOOLS
}

enum class KeyRole {
    CHAR,
    SHIFT,
    BACKSPACE,
    SPACE,
    ENTER,
    SWITCH_SYMBOLS,
    SWITCH_SYMBOLS_2,
    SWITCH_NUMPAD,
    SWITCH_ALPHA,
    SWITCH_LANGUAGE,
    EMOJI,
    COMMA,
    PERIOD,
    QUICK_PANEL,
    ESCAPE,
    TAB,
    ARROW_LEFT,
    ARROW_UP,
    ARROW_DOWN,
    ARROW_RIGHT,
    SPACER
}

data class KeySpec(
    val id: String,
    val label: String,
    val commitText: String = label,
    val shiftLabel: String = label,
    val shiftCommitText: String = commitText,
    val longPressOptions: List<String> = emptyList(),
    val weight: Float = 1f,
    val role: KeyRole = KeyRole.CHAR,
    val hint: String = "",
    val shiftHint: String = hint,
    val isDarkKey: Boolean = false,
    val targetPanel: KeyboardPanel? = null
)

enum class TopStripMode {
    QUICK_SYMBOLS,
    FEATURES,
    NUMBERS
}

data class KeyboardState(
    val activeLanguageId: String = "my_standard",
    val layer: KeyboardLayer = KeyboardLayer.ALPHA,
    val shiftState: ShiftState = ShiftState.OFF,
    val activePanel: KeyboardPanel = KeyboardPanel.KEYS,
    val topStripMode: TopStripMode = TopStripMode.QUICK_SYMBOLS,
    val composingPhonetic: String = "",
    val candidates: List<String> = emptyList(),
    val isPasswordField: Boolean = false,
    val isNoLearningField: Boolean = false,
    val enterLabel: String = "↵",
    val imeActionId: Int = 0,
    val supportsImageCommit: Boolean = false,
    val supportedImageMimes: List<String> = emptyList(),
    val statusBanner: String? = null,
    val pendingShareUri: String? = null,
    val pendingShareMime: String? = null
)

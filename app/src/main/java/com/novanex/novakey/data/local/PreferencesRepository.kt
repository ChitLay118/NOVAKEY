package com.novanex.novakey.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.novanex.novakey.data.models.AppThemeMode
import com.novanex.novakey.data.models.KeyboardLanguage
import com.novanex.novakey.data.models.KeyboardSettings
import com.novanex.novakey.data.models.MyanmarInputStyle
import com.novanex.novakey.data.models.OneHandedMode
import com.novanex.novakey.data.models.ToolbarItem
import com.novanex.novakey.data.models.VoiceTypingEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.novaKeyDataStore: DataStore<Preferences> by preferencesDataStore(name = "novakey_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val ACTIVE_LANGUAGE = stringPreferencesKey("active_language")
        val MYANMAR_INPUT_STYLE = stringPreferencesKey("myanmar_input_style")
        val VOICE_TYPING_ENGINE = stringPreferencesKey("voice_typing_engine")
        val ENABLED_LANGUAGES = stringPreferencesKey("enabled_languages")
        val ACTIVE_THEME = stringPreferencesKey("active_theme")
        val HEIGHT_SCALE = floatPreferencesKey("height_scale")
        val WIDTH_SCALE = floatPreferencesKey("width_scale")
        val ONE_HANDED_MODE = stringPreferencesKey("one_handed_mode")
        val KEY_SPACING = floatPreferencesKey("key_spacing")
        val KEY_CORNER_RADIUS = floatPreferencesKey("key_corner_radius")
        val KEY_BORDERS = booleanPreferencesKey("key_borders")
        val KEY_SHADOWS = booleanPreferencesKey("key_shadows")
        val KEY_FONT_SIZE = floatPreferencesKey("key_font_size")
        val KEYBOARD_ALPHA = floatPreferencesKey("keyboard_alpha")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val VIBRATION_INTENSITY = intPreferencesKey("vibration_intensity")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")
        val KEY_POPUP = booleanPreferencesKey("key_popup")
        val LONG_PRESS_SHORTCUTS = booleanPreferencesKey("long_press_shortcuts")
        val NUMBER_ROW = booleanPreferencesKey("number_row")
        val SHOW_EMOJI_KEY = booleanPreferencesKey("show_emoji_key")
        val SHOW_LANG_SWITCH = booleanPreferencesKey("show_lang_switch")
        val AUTO_CAP = booleanPreferencesKey("auto_cap")
        val DOUBLE_SPACE_PERIOD = booleanPreferencesKey("double_space_period")
        val AUTO_CORRECT = booleanPreferencesKey("auto_correct")
        val NEXT_WORD_PRED = booleanPreferencesKey("next_word_pred")
        val CLIPBOARD_HISTORY = booleanPreferencesKey("clipboard_history")
        val ZAWGYI_PROMPT = booleanPreferencesKey("zawgyi_prompt")
        val TOOLBAR_ORDER = stringPreferencesKey("toolbar_order")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val APP_THEME_MODE = stringPreferencesKey("app_theme_mode")
        val ONLINE_GIF_ENABLED = booleanPreferencesKey("online_gif_enabled")
        val GIPHY_API_KEY = stringPreferencesKey("giphy_api_key")
        val ONLINE_TRANSLATE_ENABLED = booleanPreferencesKey("online_translate_enabled")
        val CUSTOM_BG_PATH = stringPreferencesKey("custom_bg_path")
        val CUSTOM_BG_BRIGHTNESS = floatPreferencesKey("custom_bg_brightness")
        val CUSTOM_BG_OPACITY = floatPreferencesKey("custom_bg_opacity")
        val CUSTOM_BG_BLUR = floatPreferencesKey("custom_bg_blur")
        val CUSTOM_BG_OVERLAY_HEX = longPreferencesKey("custom_bg_overlay_hex")
        val CUSTOM_BG_OVERLAY_ALPHA = floatPreferencesKey("custom_bg_overlay_alpha")
        val OVERRIDE_KEY_BG = longPreferencesKey("override_key_bg")
        val OVERRIDE_KEY_TEXT = longPreferencesKey("override_key_text")
        val OVERRIDE_SPECIAL_KEY_BG = longPreferencesKey("override_special_key_bg")
        val OVERRIDE_SPECIAL_KEY_TEXT = longPreferencesKey("override_special_key_text")
    }

    val settingsFlow: Flow<KeyboardSettings> = context.novaKeyDataStore.data.map { prefs ->
        val defaultLangs = listOf(
            KeyboardLanguage.MYANMAR_STANDARD.id,
            KeyboardLanguage.MYANMAR_PHONETIC.id,
            KeyboardLanguage.ENGLISH_US.id
        )
        val enabledLangs = prefs[Keys.ENABLED_LANGUAGES]
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.takeIf { it.isNotEmpty() }
            ?: defaultLangs

        val defaultToolbar = ToolbarItem.entries.map { it.id }
        val toolbar = prefs[Keys.TOOLBAR_ORDER]
            ?.split(",")
            ?.map { if (it == "translate") ToolbarItem.CALCULATOR.id else it }
            ?.distinct()
            ?.filter { id -> ToolbarItem.entries.any { it.id == id } }
            ?.takeIf { it.isNotEmpty() }
            ?: defaultToolbar

        KeyboardSettings(
            activeLanguageId = prefs[Keys.ACTIVE_LANGUAGE] ?: KeyboardLanguage.MYANMAR_STANDARD.id,
            myanmarInputStyle = MyanmarInputStyle.fromId(prefs[Keys.MYANMAR_INPUT_STYLE]),
            voiceTypingEngine = VoiceTypingEngine.fromId(prefs[Keys.VOICE_TYPING_ENGINE]),
            enabledLanguageIds = enabledLangs,
            activeThemeId = prefs[Keys.ACTIVE_THEME] ?: "midnight_black",
            keyboardHeightScale = prefs[Keys.HEIGHT_SCALE] ?: 1.0f,
            keyboardWidthScale = prefs[Keys.WIDTH_SCALE] ?: 1.0f,
            oneHandedMode = OneHandedMode.entries.firstOrNull {
                it.id == prefs[Keys.ONE_HANDED_MODE]
            } ?: OneHandedMode.OFF,
            keySpacingDp = prefs[Keys.KEY_SPACING] ?: 4.5f,
            keyCornerRadiusDp = prefs[Keys.KEY_CORNER_RADIUS] ?: 9f,
            keyBordersEnabled = prefs[Keys.KEY_BORDERS] ?: true,
            keyShadowsEnabled = prefs[Keys.KEY_SHADOWS] ?: true,
            keyFontSizeSp = prefs[Keys.KEY_FONT_SIZE] ?: 18f,
            keyboardAlpha = prefs[Keys.KEYBOARD_ALPHA] ?: 1.0f,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            vibrationIntensity = prefs[Keys.VIBRATION_INTENSITY] ?: 35,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            soundVolume = prefs[Keys.SOUND_VOLUME] ?: 0.55f,
            keyPopupEnabled = prefs[Keys.KEY_POPUP] ?: true,
            longPressShortcutsEnabled = prefs[Keys.LONG_PRESS_SHORTCUTS] ?: true,
            numberRowEnabled = prefs[Keys.NUMBER_ROW] ?: false,
            showEmojiKey = prefs[Keys.SHOW_EMOJI_KEY] ?: true,
            showLanguageSwitchKey = prefs[Keys.SHOW_LANG_SWITCH] ?: true,
            autoCapitalization = prefs[Keys.AUTO_CAP] ?: true,
            doubleSpacePeriod = prefs[Keys.DOUBLE_SPACE_PERIOD] ?: true,
            autoCorrect = prefs[Keys.AUTO_CORRECT] ?: false,
            nextWordPrediction = prefs[Keys.NEXT_WORD_PRED] ?: true,
            clipboardHistoryEnabled = prefs[Keys.CLIPBOARD_HISTORY] ?: true,
            zawgyiClipboardPrompt = prefs[Keys.ZAWGYI_PROMPT] ?: true,
            toolbarOrder = toolbar,
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            appThemeMode = AppThemeMode.entries.firstOrNull {
                it.id == prefs[Keys.APP_THEME_MODE]
            } ?: AppThemeMode.DARK,
            onlineGifSearchEnabled = prefs[Keys.ONLINE_GIF_ENABLED] ?: false,
            giphyApiKey = prefs[Keys.GIPHY_API_KEY] ?: "",
            onlineTranslateEnabled = prefs[Keys.ONLINE_TRANSLATE_ENABLED] ?: false,
            customBgImagePath = prefs[Keys.CUSTOM_BG_PATH]?.takeIf { it.isNotBlank() },
            customBgBrightness = prefs[Keys.CUSTOM_BG_BRIGHTNESS] ?: 0.75f,
            customBgOpacity = prefs[Keys.CUSTOM_BG_OPACITY] ?: 0.90f,
            customBgBlurDp = prefs[Keys.CUSTOM_BG_BLUR] ?: 0f,
            customBgOverlayHex = prefs[Keys.CUSTOM_BG_OVERLAY_HEX] ?: 0xFF090D16,
            customBgOverlayAlpha = prefs[Keys.CUSTOM_BG_OVERLAY_ALPHA] ?: 0.35f,
            overrideKeyBgColor = prefs[Keys.OVERRIDE_KEY_BG]?.takeIf { it != -1L },
            overrideKeyTextColor = prefs[Keys.OVERRIDE_KEY_TEXT]?.takeIf { it != -1L },
            overrideSpecialKeyBgColor = prefs[Keys.OVERRIDE_SPECIAL_KEY_BG]?.takeIf { it != -1L },
            overrideSpecialKeyTextColor = prefs[Keys.OVERRIDE_SPECIAL_KEY_TEXT]?.takeIf { it != -1L }
        )
    }

    suspend fun updateSettings(transform: (KeyboardSettings) -> KeyboardSettings) {
        context.novaKeyDataStore.edit { prefs ->
            val current = KeyboardSettings(
                activeLanguageId = prefs[Keys.ACTIVE_LANGUAGE] ?: KeyboardLanguage.MYANMAR_STANDARD.id,
                myanmarInputStyle = MyanmarInputStyle.fromId(prefs[Keys.MYANMAR_INPUT_STYLE]),
                voiceTypingEngine = VoiceTypingEngine.fromId(prefs[Keys.VOICE_TYPING_ENGINE]),
                enabledLanguageIds = prefs[Keys.ENABLED_LANGUAGES]?.split(",")?.filter { it.isNotBlank() }
                    ?: listOf(
                        KeyboardLanguage.MYANMAR_STANDARD.id,
                        KeyboardLanguage.MYANMAR_PHONETIC.id,
                        KeyboardLanguage.ENGLISH_US.id
                    ),
                activeThemeId = prefs[Keys.ACTIVE_THEME] ?: "midnight_black",
                keyboardHeightScale = prefs[Keys.HEIGHT_SCALE] ?: 1.0f,
                keyboardWidthScale = prefs[Keys.WIDTH_SCALE] ?: 1.0f,
                oneHandedMode = OneHandedMode.entries.firstOrNull { it.id == prefs[Keys.ONE_HANDED_MODE] }
                    ?: OneHandedMode.OFF,
                keySpacingDp = prefs[Keys.KEY_SPACING] ?: 4.5f,
                keyCornerRadiusDp = prefs[Keys.KEY_CORNER_RADIUS] ?: 9f,
                keyBordersEnabled = prefs[Keys.KEY_BORDERS] ?: true,
                keyShadowsEnabled = prefs[Keys.KEY_SHADOWS] ?: true,
                keyFontSizeSp = prefs[Keys.KEY_FONT_SIZE] ?: 18f,
                keyboardAlpha = prefs[Keys.KEYBOARD_ALPHA] ?: 1.0f,
                vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
                vibrationIntensity = prefs[Keys.VIBRATION_INTENSITY] ?: 35,
                soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
                soundVolume = prefs[Keys.SOUND_VOLUME] ?: 0.55f,
                keyPopupEnabled = prefs[Keys.KEY_POPUP] ?: true,
                longPressShortcutsEnabled = prefs[Keys.LONG_PRESS_SHORTCUTS] ?: true,
                numberRowEnabled = prefs[Keys.NUMBER_ROW] ?: false,
                showEmojiKey = prefs[Keys.SHOW_EMOJI_KEY] ?: true,
                showLanguageSwitchKey = prefs[Keys.SHOW_LANG_SWITCH] ?: true,
                autoCapitalization = prefs[Keys.AUTO_CAP] ?: true,
                doubleSpacePeriod = prefs[Keys.DOUBLE_SPACE_PERIOD] ?: true,
                autoCorrect = prefs[Keys.AUTO_CORRECT] ?: false,
                nextWordPrediction = prefs[Keys.NEXT_WORD_PRED] ?: true,
                clipboardHistoryEnabled = prefs[Keys.CLIPBOARD_HISTORY] ?: true,
                zawgyiClipboardPrompt = prefs[Keys.ZAWGYI_PROMPT] ?: true,
                toolbarOrder = prefs[Keys.TOOLBAR_ORDER]
                    ?.split(",")
                    ?.map { if (it == "translate") ToolbarItem.CALCULATOR.id else it }
                    ?.distinct()
                    ?.filter { id -> ToolbarItem.entries.any { it.id == id } }
                    ?.takeIf { it.isNotEmpty() }
                    ?: ToolbarItem.entries.map { it.id },
                onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
                appThemeMode = AppThemeMode.entries.firstOrNull { it.id == prefs[Keys.APP_THEME_MODE] }
                    ?: AppThemeMode.DARK,
                onlineGifSearchEnabled = prefs[Keys.ONLINE_GIF_ENABLED] ?: false,
                giphyApiKey = prefs[Keys.GIPHY_API_KEY] ?: "",
                onlineTranslateEnabled = prefs[Keys.ONLINE_TRANSLATE_ENABLED] ?: false,
                customBgImagePath = prefs[Keys.CUSTOM_BG_PATH]?.takeIf { it.isNotBlank() },
                customBgBrightness = prefs[Keys.CUSTOM_BG_BRIGHTNESS] ?: 0.75f,
                customBgOpacity = prefs[Keys.CUSTOM_BG_OPACITY] ?: 0.90f,
                customBgBlurDp = prefs[Keys.CUSTOM_BG_BLUR] ?: 0f,
                customBgOverlayHex = prefs[Keys.CUSTOM_BG_OVERLAY_HEX] ?: 0xFF090D16,
                customBgOverlayAlpha = prefs[Keys.CUSTOM_BG_OVERLAY_ALPHA] ?: 0.35f,
                overrideKeyBgColor = prefs[Keys.OVERRIDE_KEY_BG]?.takeIf { it != -1L },
                overrideKeyTextColor = prefs[Keys.OVERRIDE_KEY_TEXT]?.takeIf { it != -1L },
                overrideSpecialKeyBgColor = prefs[Keys.OVERRIDE_SPECIAL_KEY_BG]?.takeIf { it != -1L },
                overrideSpecialKeyTextColor = prefs[Keys.OVERRIDE_SPECIAL_KEY_TEXT]?.takeIf { it != -1L }
            )
            val updated = transform(current)
            prefs[Keys.ACTIVE_LANGUAGE] = updated.activeLanguageId
            prefs[Keys.MYANMAR_INPUT_STYLE] = updated.myanmarInputStyle.id
            prefs[Keys.VOICE_TYPING_ENGINE] = updated.voiceTypingEngine.id
            prefs[Keys.ENABLED_LANGUAGES] = updated.enabledLanguageIds.joinToString(",")
            prefs[Keys.ACTIVE_THEME] = updated.activeThemeId
            prefs[Keys.HEIGHT_SCALE] = updated.keyboardHeightScale.coerceIn(0.75f, 1.35f)
            prefs[Keys.WIDTH_SCALE] = updated.keyboardWidthScale.coerceIn(0.75f, 1.0f)
            prefs[Keys.ONE_HANDED_MODE] = updated.oneHandedMode.id
            prefs[Keys.KEY_SPACING] = updated.keySpacingDp.coerceIn(1f, 10f)
            prefs[Keys.KEY_CORNER_RADIUS] = updated.keyCornerRadiusDp.coerceIn(0f, 24f)
            prefs[Keys.KEY_BORDERS] = updated.keyBordersEnabled
            prefs[Keys.KEY_SHADOWS] = updated.keyShadowsEnabled
            prefs[Keys.KEY_FONT_SIZE] = updated.keyFontSizeSp.coerceIn(12f, 24f)
            prefs[Keys.KEYBOARD_ALPHA] = updated.keyboardAlpha.coerceIn(0.45f, 1.0f)
            prefs[Keys.VIBRATION_ENABLED] = updated.vibrationEnabled
            prefs[Keys.VIBRATION_INTENSITY] = updated.vibrationIntensity.coerceIn(1, 100)
            prefs[Keys.SOUND_ENABLED] = updated.soundEnabled
            prefs[Keys.SOUND_VOLUME] = updated.soundVolume.coerceIn(0f, 1f)
            prefs[Keys.KEY_POPUP] = updated.keyPopupEnabled
            prefs[Keys.LONG_PRESS_SHORTCUTS] = updated.longPressShortcutsEnabled
            prefs[Keys.NUMBER_ROW] = updated.numberRowEnabled
            prefs[Keys.SHOW_EMOJI_KEY] = updated.showEmojiKey
            prefs[Keys.SHOW_LANG_SWITCH] = updated.showLanguageSwitchKey
            prefs[Keys.AUTO_CAP] = updated.autoCapitalization
            prefs[Keys.DOUBLE_SPACE_PERIOD] = updated.doubleSpacePeriod
            prefs[Keys.AUTO_CORRECT] = updated.autoCorrect
            prefs[Keys.NEXT_WORD_PRED] = updated.nextWordPrediction
            prefs[Keys.CLIPBOARD_HISTORY] = updated.clipboardHistoryEnabled
            prefs[Keys.ZAWGYI_PROMPT] = updated.zawgyiClipboardPrompt
            prefs[Keys.TOOLBAR_ORDER] = updated.toolbarOrder.joinToString(",")
            prefs[Keys.ONBOARDING_DONE] = updated.onboardingCompleted
            prefs[Keys.APP_THEME_MODE] = updated.appThemeMode.id
            prefs[Keys.ONLINE_GIF_ENABLED] = updated.onlineGifSearchEnabled
            prefs[Keys.GIPHY_API_KEY] = updated.giphyApiKey
            prefs[Keys.ONLINE_TRANSLATE_ENABLED] = updated.onlineTranslateEnabled
            prefs[Keys.CUSTOM_BG_PATH] = updated.customBgImagePath.orEmpty()
            prefs[Keys.CUSTOM_BG_BRIGHTNESS] = updated.customBgBrightness
            prefs[Keys.CUSTOM_BG_OPACITY] = updated.customBgOpacity
            prefs[Keys.CUSTOM_BG_BLUR] = updated.customBgBlurDp
            prefs[Keys.CUSTOM_BG_OVERLAY_HEX] = updated.customBgOverlayHex
            prefs[Keys.CUSTOM_BG_OVERLAY_ALPHA] = updated.customBgOverlayAlpha
            prefs[Keys.OVERRIDE_KEY_BG] = updated.overrideKeyBgColor ?: -1L
            prefs[Keys.OVERRIDE_KEY_TEXT] = updated.overrideKeyTextColor ?: -1L
            prefs[Keys.OVERRIDE_SPECIAL_KEY_BG] = updated.overrideSpecialKeyBgColor ?: -1L
            prefs[Keys.OVERRIDE_SPECIAL_KEY_TEXT] = updated.overrideSpecialKeyTextColor ?: -1L
        }
    }
}

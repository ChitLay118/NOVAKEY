package com.novanex.novakey.keyboard

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import com.novanex.novakey.NovaKeyApplication
import com.novanex.novakey.data.local.CustomEmoteEntity
import com.novanex.novakey.data.models.KeyboardLanguage
import com.novanex.novakey.data.models.KeyboardSettings
import com.novanex.novakey.emotes.RichContentHelper
import com.novanex.novakey.myanmar.MyanmarUnicodeProcessor
import com.novanex.novakey.myanmar.ZawgyiConverter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class KeyboardController(
    private val context: Context,
    private val app: NovaKeyApplication,
    private val inputConnectionProvider: () -> InputConnection?,
    private val editorInfoProvider: () -> EditorInfo?,
    private val onSwitchToNextIme: () -> Unit,
    private val onOpenAppSettings: () -> Unit,
    private val onOpenAppUpdate: () -> Unit = {},
    private val onOpenTelegramChannel: () -> Unit = {},
    private val onVoiceMicClick: () -> Unit = {},
    private val onVoiceStopAndTranscribe: () -> Unit = {},
    private val onVoiceCancel: () -> Unit = {},
    private val onVoiceOpenDownload: () -> Unit = {},
    private val onVoiceDismissPrompt: () -> Unit = {},
    private val onVoiceToggleLiteLanguage: () -> Unit = {},
    private val onVoiceSwitchToLite: () -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(KeyboardState())
    val state: StateFlow<KeyboardState> = _state.asStateFlow()

    @Volatile
    private var currentSettings: KeyboardSettings = KeyboardSettings()
    private var lastSpaceTapTime: Long = 0L
    private var repeatJob: Job? = null

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun updateSettings(settings: KeyboardSettings) {
        val numberRowPrefChanged = currentSettings.numberRowEnabled != settings.numberRowEnabled
        val styleChanged = currentSettings.myanmarInputStyle != settings.myanmarInputStyle
        currentSettings = settings
        if (styleChanged) {
            app.myanmarInputEngine.setInputStyle(settings.myanmarInputStyle, inputConnectionProvider())
        } else {
            app.myanmarInputEngine.setInputStyle(settings.myanmarInputStyle)
        }
        val activeLang = if (settings.activeLanguageId in settings.enabledLanguageIds) {
            settings.activeLanguageId
        } else {
            settings.enabledLanguageIds.firstOrNull() ?: KeyboardLanguage.MYANMAR_STANDARD.id
        }
        _state.update {
            val nextStripMode = when {
                numberRowPrefChanged && settings.numberRowEnabled -> TopStripMode.NUMBERS
                numberRowPrefChanged && it.topStripMode == TopStripMode.NUMBERS -> TopStripMode.QUICK_SYMBOLS
                else -> it.topStripMode
            }
            it.copy(
                activeLanguageId = activeLang,
                topStripMode = nextStripMode
            )
        }
        app.clipboardHistoryManager.isEnabled = settings.clipboardHistoryEnabled
    }

    fun onStartInput(editorInfo: EditorInfo?) {
        val inputType = editorInfo?.inputType ?: 0
        val variation = inputType and EditorInfo.TYPE_MASK_VARIATION
        val inputClass = inputType and EditorInfo.TYPE_MASK_CLASS

        val isPassword = (inputClass == EditorInfo.TYPE_CLASS_TEXT &&
            (variation == EditorInfo.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == EditorInfo.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == EditorInfo.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)) ||
            (inputClass == EditorInfo.TYPE_CLASS_NUMBER &&
                variation == EditorInfo.TYPE_NUMBER_VARIATION_PASSWORD)

        val noLearn = isPassword ||
            ((editorInfo?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0

        app.clipboardHistoryManager.isSensitiveContext = isPassword || noLearn

        val action = (editorInfo?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val enterLbl = when (action) {
            EditorInfo.IME_ACTION_SEARCH -> "🔍"
            EditorInfo.IME_ACTION_SEND -> "➤"
            EditorInfo.IME_ACTION_GO -> "Go"
            EditorInfo.IME_ACTION_NEXT -> "Next"
            EditorInfo.IME_ACTION_DONE -> "Done"
            else -> "↵"
        }

        val mimes = RichContentHelper.getSupportedImageMimeTypes(editorInfo).toList()
        val supportsImg = mimes.any {
            it.startsWith("image/") || it == "*/*"
        }

        val initialShift = if (
            currentSettings.autoCapitalization &&
            !isPassword &&
            _state.value.activeLanguageId == KeyboardLanguage.ENGLISH_US.id &&
            shouldAutoCapitalize()
        ) ShiftState.SHIFTED else ShiftState.OFF

        val initialLayer = if (
            inputClass == EditorInfo.TYPE_CLASS_NUMBER ||
            inputClass == EditorInfo.TYPE_CLASS_PHONE
        ) {
            KeyboardLayer.NUMPAD
        } else {
            KeyboardLayer.ALPHA
        }

        app.myanmarInputEngine.finishComposing(null)
        app.myanmarInputEngine.setInputStyle(currentSettings.myanmarInputStyle)

        _state.update {
            it.copy(
                layer = initialLayer,
                topStripMode = if (currentSettings.numberRowEnabled) TopStripMode.NUMBERS else TopStripMode.QUICK_SYMBOLS,
                composingPhonetic = "",
                candidates = emptyList(),
                isPasswordField = isPassword,
                isNoLearningField = noLearn,
                enterLabel = enterLbl,
                imeActionId = action,
                supportsImageCommit = supportsImg,
                supportedImageMimes = mimes,
                shiftState = initialShift,
                activePanel = KeyboardPanel.KEYS,
                statusBanner = null
            )
        }
    }

    fun onSelectionChanged(
        newSelStart: Int = -1,
        newSelEnd: Int = -1,
        candidatesStart: Int = -1,
        candidatesEnd: Int = -1
    ) {
        app.myanmarInputEngine.onSelectionChanged(inputConnectionProvider())
        // Clear pending phonetic buffer if user moved cursor elsewhere
        if (_state.value.composingPhonetic.isNotEmpty()) {
            _state.update { it.copy(composingPhonetic = "", candidates = emptyList()) }
        }
    }

    fun onFinishInput() {
        stopBackspaceRepeat()
        app.myanmarInputEngine.finishComposing(inputConnectionProvider())
        if (_state.value.composingPhonetic.isNotEmpty() || _state.value.candidates.isNotEmpty()) {
            _state.update { it.copy(composingPhonetic = "", candidates = emptyList()) }
        }
    }

    fun onKeyTap(key: KeySpec) {
        performFeedback()
        val ic = inputConnectionProvider() ?: return
        val s = _state.value

        when (key.role) {
            KeyRole.SPACER -> Unit
            KeyRole.SHIFT -> toggleShift()
            KeyRole.BACKSPACE -> handleBackspace()
            KeyRole.SWITCH_SYMBOLS -> toggleSymbols()
            KeyRole.SWITCH_SYMBOLS_2 -> switchToSymbols2Or1()
            KeyRole.SWITCH_NUMPAD -> switchToNumpad()
            KeyRole.SWITCH_ALPHA -> _state.update { it.copy(layer = KeyboardLayer.ALPHA, activePanel = KeyboardPanel.KEYS) }
            KeyRole.SWITCH_LANGUAGE -> cycleLanguage()
            KeyRole.EMOJI -> togglePanel(KeyboardPanel.EMOJI)
            KeyRole.QUICK_PANEL -> key.targetPanel?.let { togglePanel(it) }
            KeyRole.ESCAPE -> {
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ESCAPE))
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ESCAPE))
            }
            KeyRole.TAB -> ic.commitText("\t", 1)
            KeyRole.ARROW_LEFT -> moveCursorLeft()
            KeyRole.ARROW_RIGHT -> moveCursorRight()
            KeyRole.ARROW_UP -> {
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP))
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_UP))
            }
            KeyRole.ARROW_DOWN -> {
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN))
                ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_DOWN))
            }
            KeyRole.SPACE -> {
                if (s.layer != KeyboardLayer.ALPHA) {
                    _state.update { it.copy(layer = KeyboardLayer.ALPHA) }
                } else {
                    handleSpace(ic)
                }
            }
            KeyRole.ENTER -> handleEnter(ic)
            KeyRole.COMMA, KeyRole.PERIOD, KeyRole.CHAR -> {
                val text = if (s.shiftState != ShiftState.OFF) key.shiftCommitText else key.commitText
                commitCharacterInput(ic, text, key.role == KeyRole.CHAR)
            }
        }
    }

    fun toggleFeatureBar() {
        performFeedback()
        _state.update {
            it.copy(
                topStripMode = if (it.topStripMode == TopStripMode.FEATURES) {
                    TopStripMode.QUICK_SYMBOLS
                } else {
                    TopStripMode.FEATURES
                }
            )
        }
    }

    fun toggleNumberRow() {
        performFeedback()
        _state.update {
            val showNumbers = it.topStripMode != TopStripMode.NUMBERS
            it.copy(
                topStripMode = if (showNumbers) TopStripMode.NUMBERS else TopStripMode.QUICK_SYMBOLS,
                layer = if (showNumbers) KeyboardLayer.ALPHA else it.layer,
                activePanel = if (showNumbers) KeyboardPanel.KEYS else it.activePanel
            )
        }
    }

    fun switchToNumpad() {
        app.myanmarInputEngine.finishComposing(inputConnectionProvider())
        _state.update {
            it.copy(
                layer = if (it.layer == KeyboardLayer.NUMPAD) KeyboardLayer.ALPHA else KeyboardLayer.NUMPAD,
                activePanel = KeyboardPanel.KEYS
            )
        }
    }

    fun openSymbols1() {
        performFeedback()
        app.myanmarInputEngine.finishComposing(inputConnectionProvider())
        _state.update { it.copy(layer = KeyboardLayer.SYMBOLS_1, activePanel = KeyboardPanel.KEYS) }
    }

    fun cycleLanguageByDelta(delta: Int) {
        val enabled = currentSettings.enabledLanguageIds
        if (enabled.size <= 1) return
        val idx = enabled.indexOf(_state.value.activeLanguageId).coerceAtLeast(0)
        val nextIdx = ((idx + delta) % enabled.size + enabled.size) % enabled.size
        selectLanguage(enabled[nextIdx])
    }

    fun onKeyLongPressOption(option: String) {
        performFeedback(strong = true)
        val ic = inputConnectionProvider() ?: return
        commitCharacterInput(ic, option, isAlphaChar = false)
    }

    fun startBackspaceRepeat() {
        repeatJob?.cancel()
        repeatJob = scope.launch {
            delay(380L)
            while (true) {
                handleBackspace()
                performFeedback()
                delay(55L)
            }
        }
    }

    fun stopBackspaceRepeat() {
        repeatJob?.cancel()
        repeatJob = null
    }

    fun togglePanel(panel: KeyboardPanel) {
        performFeedback()
        app.myanmarInputEngine.finishComposing(inputConnectionProvider())
        _state.update {
            it.copy(
                activePanel = if (it.activePanel == panel) KeyboardPanel.KEYS else panel,
                statusBanner = null
            )
        }
    }

    fun selectLanguage(langId: String) {
        performFeedback()
        app.myanmarInputEngine.finishComposing(inputConnectionProvider())
        scope.launch {
            app.preferencesRepository.updateSettings { it.copy(activeLanguageId = langId) }
        }
        _state.update {
            it.copy(
                activeLanguageId = langId,
                layer = KeyboardLayer.ALPHA,
                composingPhonetic = "",
                candidates = emptyList(),
                activePanel = KeyboardPanel.KEYS
            )
        }
    }

    fun cycleLanguage() {
        val enabled = currentSettings.enabledLanguageIds
        if (enabled.size <= 1) {
            onSwitchToNextIme()
            return
        }
        val idx = enabled.indexOf(_state.value.activeLanguageId)
        val next = enabled[(idx + 1) % enabled.size]
        selectLanguage(next)
    }

    fun onLongPressLanguageSwitch() {
        performFeedback(strong = true)
        onSwitchToNextIme()
    }

    fun openAppSettings() {
        onOpenAppSettings()
    }

    fun openAppUpdate() {
        onOpenAppUpdate()
    }

    fun openTelegramChannel() {
        onOpenTelegramChannel()
    }

    fun triggerVoiceMic() {
        performFeedback()
        app.myanmarInputEngine.finishComposing(inputConnectionProvider())
        onVoiceMicClick()
    }

    fun stopAndTranscribeVoice() {
        performFeedback()
        onVoiceStopAndTranscribe()
    }

    fun cancelVoiceTyping() {
        performFeedback()
        onVoiceCancel()
    }

    fun openVoiceDownloadSettings() {
        performFeedback()
        onVoiceOpenDownload()
    }

    fun dismissVoicePrompt() {
        onVoiceDismissPrompt()
    }

    fun toggleVoiceLiteLanguage() {
        performFeedback()
        onVoiceToggleLiteLanguage()
    }

    fun switchToVoiceLite() {
        performFeedback()
        onVoiceSwitchToLite()
    }

    fun commitVoiceTranscript(text: String) {
        if (text.isBlank()) return
        val ic = inputConnectionProvider() ?: return
        app.myanmarInputEngine.finishComposing(ic)
        if (_state.value.composingPhonetic.isNotEmpty()) {
            val top = _state.value.candidates.firstOrNull() ?: _state.value.composingPhonetic
            ic.commitText(top, 1)
            _state.update { it.copy(composingPhonetic = "", candidates = emptyList()) }
        }
        val before = ic.getTextBeforeCursor(2, 0)?.toString().orEmpty()
        val needsLeadingSpace = before.isNotEmpty() && !before.last().isWhitespace() && !text.first().isWhitespace()
        val toCommit = if (needsLeadingSpace) " $text" else text
        ic.commitText(toCommit, 1)
        refreshSuggestions(ic)
    }

    fun selectCandidate(candidate: String) {
        performFeedback()
        val ic = inputConnectionProvider() ?: return
        app.myanmarInputEngine.finishComposing(ic)
        val s = _state.value
        val lang = app.languageSelectorManager.getProfile(s.activeLanguageId)

        if (lang.isPhonetic && s.composingPhonetic.isNotEmpty()) {
            ic.commitText(candidate, 1)
            _state.update { it.copy(composingPhonetic = "", candidates = emptyList()) }
            learnWordAsync(candidate, s.activeLanguageId)
            return
        }

        // Replace current prefix word before cursor
        val before = ic.getTextBeforeCursor(40, 0)?.toString().orEmpty()
        val token = extractTrailingToken(before)
        if (token.isNotEmpty()) {
            ic.beginBatchEdit()
            ic.deleteSurroundingText(token.length, 0)
            ic.commitText("$candidate ", 1)
            ic.endBatchEdit()
        } else {
            ic.commitText("$candidate ", 1)
        }
        learnWordAsync(candidate, s.activeLanguageId)
        refreshSuggestions(ic)
    }

    fun insertDirectText(text: String) {
        performFeedback()
        val ic = inputConnectionProvider() ?: return
        app.myanmarInputEngine.finishComposing(ic)
        if (_state.value.composingPhonetic.isNotEmpty()) {
            val top = _state.value.candidates.firstOrNull() ?: _state.value.composingPhonetic
            ic.commitText(top, 1)
            _state.update { it.copy(composingPhonetic = "", candidates = emptyList()) }
        }
        ic.commitText(text, 1)
        refreshSuggestions(ic)
    }

    fun insertEmoji(emoji: String) {
        insertDirectText(emoji)
        scope.launch { app.emojiManager.recordUsage(emoji) }
    }

    fun insertCustomEmote(emote: CustomEmoteEntity) {
        performFeedback()
        val ic = inputConnectionProvider()
        val editorInfo = editorInfoProvider()
        val outcome = RichContentHelper.commitOrFallback(
            context = context,
            inputConnection = ic,
            editorInfo = editorInfo,
            filePath = emote.filePath,
            mimeType = emote.mimeType,
            description = emote.name
        )
        scope.launch { app.customEmoteManager.markUsed(emote.id) }

        when (outcome) {
            is RichContentHelper.InsertOutcome.CommittedDirectly -> {
                _state.update {
                    it.copy(
                        statusBanner = "Sent '${emote.name}'",
                        pendingShareUri = null,
                        pendingShareMime = null
                    )
                }
            }
            is RichContentHelper.InsertOutcome.FallbackCopiedAndShareReady -> {
                _state.update {
                    it.copy(
                        statusBanner = outcome.reason,
                        pendingShareUri = outcome.uri.toString(),
                        pendingShareMime = outcome.mimeType
                    )
                }
            }
            is RichContentHelper.InsertOutcome.Failed -> {
                _state.update { it.copy(statusBanner = outcome.message) }
            }
        }
    }

    fun sharePendingMedia() {
        val uriStr = _state.value.pendingShareUri ?: return
        val mime = _state.value.pendingShareMime ?: "image/png"
        RichContentHelper.launchShareIntent(
            context = context,
            uri = android.net.Uri.parse(uriStr),
            mimeType = mime,
            title = "Share NOVAKEY Emote"
        )
        _state.update { it.copy(pendingShareUri = null, statusBanner = null) }
    }

    fun dismissBanner() {
        _state.update { it.copy(statusBanner = null, pendingShareUri = null) }
    }

    fun moveCursorLeft() {
        performFeedback()
        val ic = inputConnectionProvider() ?: return
        app.myanmarInputEngine.moveCursorLeft(ic)
    }

    fun moveCursorRight() {
        performFeedback()
        val ic = inputConnectionProvider() ?: return
        app.myanmarInputEngine.moveCursorRight(ic)
    }

    fun performUndo() {
        performFeedback()
        val ic = inputConnectionProvider() ?: return
        app.myanmarInputEngine.finishComposing(ic)
        val current = ic.getTextBeforeCursor(500, 0)?.toString().orEmpty()
        val prev = app.suggestionEngine.popUndo(current) ?: return
        ic.beginBatchEdit()
        ic.deleteSurroundingText(current.length, 0)
        ic.commitText(prev, 1)
        ic.endBatchEdit()
    }

    fun performRedo() {
        performFeedback()
        val ic = inputConnectionProvider() ?: return
        app.myanmarInputEngine.finishComposing(ic)
        val current = ic.getTextBeforeCursor(500, 0)?.toString().orEmpty()
        val next = app.suggestionEngine.popRedo(current) ?: return
        ic.beginBatchEdit()
        ic.deleteSurroundingText(current.length, 0)
        ic.commitText(next, 1)
        ic.endBatchEdit()
    }

    fun convertTextBeforeCursorZawgyiToUnicode() {
        performFeedback(strong = true)
        val ic = inputConnectionProvider() ?: return
        app.myanmarInputEngine.finishComposing(ic)
        val selected = ic.getSelectedText(0)?.toString()
        if (!selected.isNullOrEmpty()) {
            val converted = ZawgyiConverter.zawgyiToUnicode(selected)
            ic.commitText(converted, 1)
            _state.update { it.copy(statusBanner = "Converted selection to Myanmar Unicode") }
            return
        }
        val before = ic.getTextBeforeCursor(300, 0)?.toString().orEmpty()
        if (before.isEmpty()) return
        val converted = ZawgyiConverter.zawgyiToUnicode(before)
        if (converted != before) {
            ic.beginBatchEdit()
            ic.deleteSurroundingText(before.length, 0)
            ic.commitText(converted, 1)
            ic.endBatchEdit()
            _state.update { it.copy(statusBanner = "Converted text to Myanmar Unicode") }
        } else {
            _state.update { it.copy(statusBanner = "Text is already valid Myanmar Unicode") }
        }
    }

    fun clearPhoneticBuffer() {
        _state.update { it.copy(composingPhonetic = "", candidates = emptyList()) }
    }

    private fun commitCharacterInput(ic: InputConnection, text: String, isAlphaChar: Boolean) {
        val s = _state.value
        val lang = app.languageSelectorManager.getProfile(s.activeLanguageId)

        // Snapshot before major word change for Undo support
        if (!s.isPasswordField) {
            val snapshot = ic.getTextBeforeCursor(300, 0)?.toString().orEmpty()
            if (text == " " || snapshot.isEmpty()) {
                app.suggestionEngine.pushUndoSnapshot(snapshot)
            }
        }

        // Phonetic Myanmar typing mode: buffer ASCII letters and compute candidates
        if (lang.isPhonetic && s.layer == KeyboardLayer.ALPHA && isAlphaChar && text.length == 1 && text[0].isLetter()) {
            val updatedBuf = (s.composingPhonetic + text.lowercase()).take(28)
            val phonetics = app.myanmarPhoneticEngine.getCandidates(updatedBuf).map { it.myanmarText }
            _state.update {
                it.copy(
                    composingPhonetic = updatedBuf,
                    candidates = phonetics
                )
            }
            return
        }

        // If user typed punctuation while phonetic buffer is active, commit top candidate first
        if (s.composingPhonetic.isNotEmpty()) {
            val top = s.candidates.firstOrNull() ?: s.composingPhonetic
            ic.commitText(top, 1)
            _state.update { it.copy(composingPhonetic = "", candidates = emptyList()) }
        }

        if (s.layer == KeyboardLayer.ALPHA) {
            app.inputEngineRouter.commitAlphaText(ic, text, s.activeLanguageId)
        } else {
            ic.commitText(text, 1)
        }

        // Reset one-shot shift after typing an alpha char
        if (s.shiftState == ShiftState.SHIFTED && isAlphaChar) {
            _state.update { it.copy(shiftState = ShiftState.OFF) }
        }

        refreshSuggestions(ic)
    }

    private fun handleSpace(ic: InputConnection) {
        val s = _state.value
        val lang = app.languageSelectorManager.getProfile(s.activeLanguageId)

        app.inputEngineRouter.finishComposing(ic, s.activeLanguageId)

        // Commit top phonetic candidate + space when in Phonetic mode
        if (lang.isPhonetic && s.composingPhonetic.isNotEmpty()) {
            val top = s.candidates.firstOrNull() ?: s.composingPhonetic
            ic.commitText("$top ", 1)
            _state.update { it.copy(composingPhonetic = "", candidates = emptyList()) }
            learnWordAsync(top, s.activeLanguageId)
            return
        }

        val now = System.currentTimeMillis()
        val before = ic.getTextBeforeCursor(40, 0)?.toString().orEmpty()

        // Double-space period shortcut
        if (currentSettings.doubleSpacePeriod &&
            now - lastSpaceTapTime < 380L &&
            before.endsWith(" ") &&
            before.length >= 2 &&
            !before[before.length - 2].isWhitespace()
        ) {
            val period = if (lang.isMyanmar) "။ " else ". "
            ic.beginBatchEdit()
            ic.deleteSurroundingText(1, 0)
            ic.commitText(period, 1)
            ic.endBatchEdit()
            lastSpaceTapTime = 0L
            refreshAutoCap(ic)
            return
        }
        lastSpaceTapTime = now

        val token = extractTrailingToken(before)
        if (token.isNotEmpty() && !s.isPasswordField) {
            // Check user text replacement shortcut first
            val replacement = app.suggestionEngine.resolveShortcut(token, !s.isNoLearningField)
            if (replacement != null) {
                ic.beginBatchEdit()
                ic.deleteSurroundingText(token.length, 0)
                ic.commitText("$replacement ", 1)
                ic.endBatchEdit()
                refreshSuggestions(ic)
                return
            }

            // Optional auto-correction (English only)
            if (currentSettings.autoCorrect && !lang.isMyanmar) {
                val fixed = app.suggestionEngine.autoCorrectWord(token)
                if (fixed != null) {
                    ic.beginBatchEdit()
                    ic.deleteSurroundingText(token.length, 0)
                    ic.commitText("$fixed ", 1)
                    ic.endBatchEdit()
                    refreshSuggestions(ic)
                    return
                }
            }
            learnWordAsync(token, s.activeLanguageId)
        }

        ic.commitText(" ", 1)
        refreshSuggestions(ic)
        refreshAutoCap(ic)
    }

    private fun handleEnter(ic: InputConnection) {
        val s = _state.value
        app.myanmarInputEngine.finishComposing(ic)
        if (s.composingPhonetic.isNotEmpty()) {
            val top = s.candidates.firstOrNull() ?: s.composingPhonetic
            ic.commitText(top, 1)
            _state.update { it.copy(composingPhonetic = "", candidates = emptyList()) }
            return
        }

        val editorInfo = editorInfoProvider()
        val isMultiline = ((editorInfo?.inputType ?: 0) and EditorInfo.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        val action = s.imeActionId

        if (!isMultiline && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action)
        } else {
            ic.commitText("\n", 1)
            refreshAutoCap(ic)
        }
    }

    private fun handleBackspace() {
        val ic = inputConnectionProvider() ?: return
        val s = _state.value

        if (s.composingPhonetic.isNotEmpty()) {
            val trimmed = s.composingPhonetic.dropLast(1)
            val candidates = if (trimmed.isEmpty()) emptyList() else app.myanmarPhoneticEngine.getCandidates(trimmed).map { it.myanmarText }
            _state.update { it.copy(composingPhonetic = trimmed, candidates = candidates) }
            return
        }

        val strategy = app.inputEngineRouter.resolveStrategy(s.activeLanguageId)
        if (!strategy.handleBackspace(ic, s.activeLanguageId)) {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
        }
        refreshSuggestions(ic)
    }

    private fun toggleShift() {
        val next = when (_state.value.shiftState) {
            ShiftState.OFF -> ShiftState.SHIFTED
            ShiftState.SHIFTED -> ShiftState.CAPS_LOCK
            ShiftState.CAPS_LOCK -> ShiftState.OFF
        }
        _state.update { it.copy(shiftState = next) }
    }

    private fun toggleSymbols() {
        app.myanmarInputEngine.finishComposing(inputConnectionProvider())
        val s = _state.value
        val nextLayer = when (s.layer) {
            KeyboardLayer.ALPHA, KeyboardLayer.NUMPAD -> KeyboardLayer.SYMBOLS_1
            KeyboardLayer.SYMBOLS_1 -> KeyboardLayer.ALPHA
            KeyboardLayer.SYMBOLS_2 -> KeyboardLayer.SYMBOLS_1
        }
        _state.update { it.copy(layer = nextLayer, activePanel = KeyboardPanel.KEYS) }
    }

    fun switchToSymbols2Or1() {
        performFeedback()
        app.myanmarInputEngine.finishComposing(inputConnectionProvider())
        _state.update {
            it.copy(
                layer = if (it.layer == KeyboardLayer.SYMBOLS_1) KeyboardLayer.SYMBOLS_2 else KeyboardLayer.SYMBOLS_1
            )
        }
    }

    private fun refreshSuggestions(ic: InputConnection) {
        val s = _state.value
        if (s.isPasswordField || !currentSettings.nextWordPrediction) {
            _state.update { it.copy(candidates = emptyList()) }
            return
        }
        val before = ic.getTextBeforeCursor(40, 0)?.toString().orEmpty()
        val lang = app.languageSelectorManager.getProfile(s.activeLanguageId)
        val token = extractTrailingToken(before)

        val list = if (token.isNotEmpty()) {
            app.suggestionEngine.getWordCompletions(
                prefix = token,
                isMyanmar = lang.isMyanmar,
                allowPersonal = !s.isNoLearningField
            )
        } else {
            val prevWord = before.trimEnd().takeLastWhile { !it.isWhitespace() }
            app.suggestionEngine.getNextWordPredictions(prevWord, lang.isMyanmar)
        }
        _state.update { it.copy(candidates = list) }
    }

    private fun refreshAutoCap(ic: InputConnection) {
        val s = _state.value
        if (!currentSettings.autoCapitalization || s.isPasswordField) return
        if (s.activeLanguageId != KeyboardLanguage.ENGLISH_US.id) return
        if (s.shiftState == ShiftState.CAPS_LOCK) return
        if (shouldAutoCapitalize(ic)) {
            _state.update { it.copy(shiftState = ShiftState.SHIFTED) }
        }
    }

    private fun shouldAutoCapitalize(ic: InputConnection? = inputConnectionProvider()): Boolean {
        val before = ic?.getTextBeforeCursor(10, 0)?.toString().orEmpty()
        if (before.isEmpty()) return true
        val trimmed = before.trimEnd()
        return trimmed.isEmpty() || trimmed.endsWith(".") || trimmed.endsWith("!") || trimmed.endsWith("?") || before.endsWith("\n")
    }

    private fun extractTrailingToken(before: String): String {
        val cleaned = before.replace("\u200B", "")
        if (cleaned.isEmpty() || cleaned.last().isWhitespace()) return ""
        return cleaned.takeLastWhile { !it.isWhitespace() && it != '၊' && it != '။' && it != ',' && it != '.' }
    }

    private fun learnWordAsync(word: String, language: String) {
        if (_state.value.isPasswordField || _state.value.isNoLearningField) return
        scope.launch(Dispatchers.IO) {
            app.suggestionEngine.learnWord(word, language, isSensitiveField = false)
        }
    }

    private fun performFeedback(strong: Boolean = false) {
        if (currentSettings.vibrationEnabled && vibrator?.hasVibrator() == true) {
            val baseMs = (10 + (currentSettings.vibrationIntensity * 0.3f)).toLong().coerceIn(8L, 45L)
            val ms = if (strong) (baseMs + 12L) else baseMs
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amp = ((currentSettings.vibrationIntensity * 2.55f).toInt()).coerceIn(20, 255)
                vibrator.vibrate(VibrationEffect.createOneShot(ms, amp))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(ms)
            }
        }
        if (currentSettings.soundEnabled) {
            runCatching {
                audioManager?.playSoundEffect(AudioManager.FX_KEY_CLICK, currentSettings.soundVolume)
            }
        }
    }
}

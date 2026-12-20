package com.novanex.novakey.keyboard

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.view.View
import android.view.WindowInsets as AndroidWindowInsets
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.novanex.novakey.MainActivity
import com.novanex.novakey.NovaKeyApplication
import com.novanex.novakey.data.models.KeyboardSettings
import com.novanex.novakey.data.models.VoiceTypingEngine
import com.novanex.novakey.settings.SettingsActivity
import com.novanex.novakey.themes.BuiltInThemes
import com.novanex.novakey.themes.KeyboardThemeConfig
import com.novanex.novakey.update.ApkDownloadService
import com.novanex.novakey.update.TelegramHelper
import com.novanex.novakey.update.UpdateCheckState
import com.novanex.novakey.update.UpdateConfig
import com.novanex.novakey.voiceai.VoicePermissionActivity
import com.novanex.novakey.voiceai.VoiceUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Real Android System Input Method Service (IME) for NOVAKEY.
 * Bridges InputMethodService with Jetpack Compose via LifecycleOwner, ViewModelStoreOwner,
 * and SavedStateRegistryOwner, and handles Android 15/16 edge-to-edge IME navigation bar
 * insets and theming across OEM skins.
 */
class NovaKeyInputMethodService :
    InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var app: NovaKeyApplication
    private lateinit var controller: KeyboardController
    private lateinit var settingsState: StateFlow<KeyboardSettings>
    private lateinit var themeState: StateFlow<KeyboardThemeConfig>

    private val navBarBottomInsetPx = MutableStateFlow(0)
    private var inputComposeView: ComposeView? = null

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        app = applicationContext as NovaKeyApplication
        settingsState = app.preferencesRepository.settingsFlow.stateIn(
            scope = serviceScope,
            started = SharingStarted.Eagerly,
            initialValue = KeyboardSettings()
        )
        themeState = app.themeRepository.activeThemeFlow.stateIn(
            scope = serviceScope,
            started = SharingStarted.Eagerly,
            initialValue = BuiltInThemes.all.first()
        )

        controller = KeyboardController(
            context = this,
            app = app,
            inputConnectionProvider = { currentInputConnection },
            editorInfoProvider = { currentInputEditorInfo },
            onSwitchToNextIme = { switchToNextKeyboard() },
            onOpenAppSettings = { openNovaKeySettings() },
            onOpenAppUpdate = { openNovaKeyUpdate() },
            onOpenTelegramChannel = { openTelegramChannel() },
            onVoiceMicClick = {
                app.voiceTypingCoordinator.syncPreferredLiteLanguage(settingsState.value.activeLanguageId)
                app.voiceTypingCoordinator.onMicTapped(
                    onRequestPermission = { launchVoicePermissionActivity() },
                    onCommittedText = { decodedText ->
                        controller.commitVoiceTranscript(decodedText)
                    }
                )
            },
            onVoiceStopAndTranscribe = {
                app.voiceTypingCoordinator.stopAndTranscribe { decodedText ->
                    controller.commitVoiceTranscript(decodedText)
                }
            },
            onVoiceCancel = {
                app.voiceTypingCoordinator.cancelVoice()
            },
            onVoiceOpenDownload = {
                app.voiceTypingCoordinator.dismissPrompt()
                openVoicePackageSettings()
            },
            onVoiceDismissPrompt = {
                app.voiceTypingCoordinator.dismissPrompt()
            },
            onVoiceToggleLiteLanguage = {
                app.voiceTypingCoordinator.toggleLiteLanguage()
            },
            onVoiceSwitchToLite = {
                app.voiceTypingCoordinator.dismissPrompt()
                app.voiceTypingCoordinator.setEngine(VoiceTypingEngine.SYSTEM_LITE)
                serviceScope.launch {
                    app.preferencesRepository.updateSettings {
                        it.copy(voiceTypingEngine = VoiceTypingEngine.SYSTEM_LITE)
                    }
                }
            }
        )

        serviceScope.launch {
            settingsState.collect { settings ->
                controller.updateSettings(settings)
                app.voiceTypingCoordinator.setEngine(settings.voiceTypingEngine)
                app.voiceTypingCoordinator.syncPreferredLiteLanguage(settings.activeLanguageId)
                applyImeWindowStyling(themeState.value, settings)
            }
        }
        serviceScope.launch {
            themeState.collect { theme ->
                applyImeWindowStyling(theme, settingsState.value)
            }
        }
    }

    override fun onCreateInputView(): View {
        val decorView = window?.window?.decorView
        if (decorView != null) {
            decorView.setViewTreeLifecycleOwner(this)
            decorView.setViewTreeViewModelStoreOwner(this)
            decorView.setViewTreeSavedStateRegistryOwner(this)
        }

        applyImeWindowStyling(themeState.value, settingsState.value)

        val composeView = ComposeView(this).apply {
            consumeWindowInsets = false
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(this@NovaKeyInputMethodService)
            setViewTreeViewModelStoreOwner(this@NovaKeyInputMethodService)
            setViewTreeSavedStateRegistryOwner(this@NovaKeyInputMethodService)

            ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
                updateNavBarInset(view, insets)
                insets
            }

            addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    applyImeWindowStyling(themeState.value, settingsState.value)
                    ViewCompat.requestApplyInsets(v)
                    v.post {
                        applyImeWindowStyling(themeState.value, settingsState.value)
                        updateNavBarInset(v)
                    }
                }

                override fun onViewDetachedFromWindow(v: View) = Unit
            })

            addOnLayoutChangeListener { v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                if (left != oldLeft || top != oldTop || right != oldRight || bottom != oldBottom) {
                    updateNavBarInset(v)
                }
            }

            setContent {
                val keyboardState by controller.state.collectAsStateWithLifecycle()
                val settings by settingsState.collectAsStateWithLifecycle()
                val theme by themeState.collectAsStateWithLifecycle()
                val emotes by app.customEmoteManager.allEmotesFlow.collectAsStateWithLifecycle(emptyList())
                val clipboardEntries by app.clipboardHistoryManager.entriesFlow.collectAsStateWithLifecycle(emptyList())
                val emojiStats by app.emojiManager.statsFlow.collectAsStateWithLifecycle(emptyList())
                val savedGifs by app.gifAndTranslateService.savedGifsFlow.collectAsStateWithLifecycle(emptyList())
                val allThemes by app.themeRepository.allThemesFlow.collectAsStateWithLifecycle(BuiltInThemes.all)
                val bottomInsetPx by navBarBottomInsetPx.collectAsStateWithLifecycle()
                val updateCheckState by app.updateRepository.updateCheckState.collectAsStateWithLifecycle()
                val voiceUiState by app.voiceTypingCoordinator.uiState.collectAsStateWithLifecycle()
                val voiceRmsLevel by app.voiceTypingCoordinator.rmsLevel.collectAsStateWithLifecycle()
                val voiceElapsedMs by app.voiceTypingCoordinator.elapsedMs.collectAsStateWithLifecycle()
                val voiceEngine by app.voiceTypingCoordinator.selectedEngine.collectAsStateWithLifecycle()
                val voicePartialText by app.voiceTypingCoordinator.partialText.collectAsStateWithLifecycle()
                val voiceLiteLanguageTag by app.voiceTypingCoordinator.liteLanguageTag.collectAsStateWithLifecycle()

                val navBarBottomDp = with(LocalDensity.current) { bottomInsetPx.toDp() }
                val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

                NovaKeyKeyboardRoot(
                    state = keyboardState,
                    settings = settings,
                    theme = theme,
                    allThemes = allThemes,
                    emotes = emotes,
                    clipboardEntries = clipboardEntries,
                    emojiStats = emojiStats,
                    savedGifs = savedGifs,
                    isLandscape = isLandscape,
                    app = app,
                    controller = controller,
                    navBarBottomInsetDp = navBarBottomDp,
                    applyNavigationBarInsets = true,
                    hasUpdateAvailable = updateCheckState is UpdateCheckState.UpdateAvailable,
                    voiceUiState = voiceUiState,
                    voiceRmsLevel = voiceRmsLevel,
                    voiceElapsedMs = voiceElapsedMs,
                    voiceEngine = voiceEngine,
                    voicePartialText = voicePartialText,
                    voiceLiteLanguageTag = voiceLiteLanguageTag
                )
            }
        }

        inputComposeView = composeView
        updateNavBarInset(composeView)
        return composeView
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        controller.onStartInput(editorInfo)
        applyImeWindowStyling(themeState.value, settingsState.value)
        inputComposeView?.let { view ->
            ViewCompat.requestApplyInsets(view)
            view.post {
                applyImeWindowStyling(themeState.value, settingsState.value)
                updateNavBarInset(view)
            }
        }
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(
            oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd
        )
        if (oldSelStart != newSelStart || oldSelEnd != newSelEnd) {
            controller.onSelectionChanged(
                newSelStart = newSelStart,
                newSelEnd = newSelEnd,
                candidatesStart = candidatesStart,
                candidatesEnd = candidatesEnd
            )
        }
    }

    override fun onWindowShown() {
        super.onWindowShown()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        serviceScope.launch {
            app.updateRepository.checkForUpdates(force = false)
        }
        applyImeWindowStyling(themeState.value, settingsState.value)
        window?.window?.decorView?.post {
            applyImeWindowStyling(themeState.value, settingsState.value)
            inputComposeView?.let { view ->
                ViewCompat.requestApplyInsets(view)
                updateNavBarInset(view)
            }
        }
    }

    override fun onFinishInput() {
        controller.onFinishInput()
        super.onFinishInput()
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        controller.stopBackspaceRepeat()
        controller.onFinishInput()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyImeWindowStyling(themeState.value, settingsState.value)
        inputComposeView?.post {
            inputComposeView?.let { view ->
                ViewCompat.requestApplyInsets(view)
                updateNavBarInset(view)
            }
        }
    }

    override fun onEvaluateFullscreenMode(): Boolean {
        // Keep host app visible across portrait and landscape
        return false
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        if (!isFullscreenMode) {
            outInsets.contentTopInsets = outInsets.visibleTopInsets
        }
    }

    override fun onDestroy() {
        controller.stopBackspaceRepeat()
        app.voiceTypingCoordinator.shutdown()
        inputComposeView = null
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    /**
     * Styles the IME SoftInputWindow so Android 15/16 and OEM skins (e.g., Xiaomi HyperOS,
     * Samsung One UI) never draw a bright white translucent contrast scrim over the bottom keys.
     */
    private fun applyImeWindowStyling(
        theme: KeyboardThemeConfig,
        settings: KeyboardSettings
    ) {
        val imeWindow = window?.window ?: return
        val decorView = imeWindow.decorView

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowCompat.setDecorFitsSystemWindows(imeWindow, false)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            imeWindow.isNavigationBarContrastEnforced = false
        }

        @Suppress("DEPRECATION")
        imeWindow.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION)
        imeWindow.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)

        val solidThemeBottom = ensureOpaque(theme.bgEndColor.toInt())
        imeWindow.setBackgroundDrawable(ColorDrawable(solidThemeBottom))

        val hasCustomPhoto = !settings.customBgImagePath.isNullOrBlank()
        val navColor = if (hasCustomPhoto && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Color.TRANSPARENT
        } else {
            solidThemeBottom
        }
        @Suppress("DEPRECATION")
        imeWindow.navigationBarColor = navColor
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            imeWindow.navigationBarDividerColor = Color.TRANSPARENT
        }

        WindowCompat.getInsetsController(imeWindow, decorView).apply {
            isAppearanceLightNavigationBars = theme.isLightTheme
        }
    }

    /**
     * Computes the exact bottom safe-area inset (in pixels) needed so the bottom key row sits
     * cleanly above the system IME navigation bar without double-padding on older Android versions.
     * Uses window-local coordinates (decorView.height vs inputView bottom) so it is immune to
     * IME slide-up animations, split-screen, and initial window placement timing.
     */
    private fun updateNavBarInset(inputView: View, latestInsets: WindowInsetsCompat? = null) {
        val imeWindow = window?.window ?: return
        val decorView = imeWindow.decorView

        val directBottomPx = latestInsets?.extractBottomSystemInset() ?: 0
        val rootBottomPx = maxOf(
            ViewCompat.getRootWindowInsets(decorView)?.extractBottomSystemInset() ?: 0,
            ViewCompat.getRootWindowInsets(inputView)?.extractBottomSystemInset() ?: 0
        )

        val wmBottomPx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { imeWindow.windowManager.currentWindowMetrics.windowInsets }.getOrNull()?.let { wmInsets ->
                val bars = wmInsets.getInsets(
                    AndroidWindowInsets.Type.navigationBars() or
                        AndroidWindowInsets.Type.systemBars() or
                        AndroidWindowInsets.Type.tappableElement() or
                        AndroidWindowInsets.Type.displayCutout()
                ).bottom
                val mandatory = wmInsets.getInsets(
                    AndroidWindowInsets.Type.mandatorySystemGestures()
                ).bottom
                maxOf(bars, mandatory)
            } ?: 0
        } else {
            0
        }

        val rawNavBottomPx = maxOf(directBottomPx, rootBottomPx, wmBottomPx)

        val remainingOverlapPx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && rawNavBottomPx > 0) {
            if (inputView.isLaidOut && decorView.height > 0 && inputView.height > 0) {
                val locInWindow = IntArray(2)
                inputView.getLocationInWindow(locInWindow)
                val inputBottomInWindow = locInWindow[1] + inputView.height
                val alreadyPaddedByParentPx = (decorView.height - inputBottomInWindow).coerceAtLeast(0)
                (rawNavBottomPx - alreadyPaddedByParentPx).coerceAtLeast(0)
            } else {
                // Before first layout settles in edge-to-edge mode, reserve bottom nav bar height
                rawNavBottomPx
            }
        } else {
            0
        }

        val computedBottomPx = maxOf(directBottomPx, remainingOverlapPx)
        if (navBarBottomInsetPx.value != computedBottomPx) {
            navBarBottomInsetPx.value = computedBottomPx
        }
    }

    private fun WindowInsetsCompat.extractBottomSystemInset(): Int {
        val bars = getInsets(
            WindowInsetsCompat.Type.navigationBars() or
                WindowInsetsCompat.Type.systemBars() or
                WindowInsetsCompat.Type.tappableElement() or
                WindowInsetsCompat.Type.displayCutout()
        ).bottom
        val mandatory = getInsets(WindowInsetsCompat.Type.mandatorySystemGestures()).bottom
        return maxOf(bars, mandatory)
    }

    private fun ensureOpaque(argb: Int): Int = argb or (0xFF shl 24)

    private fun switchToNextKeyboard() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (!switchToNextInputMethod(false)) {
                (getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager)?.showInputMethodPicker()
            }
        } else {
            @Suppress("DEPRECATION")
            val token = window?.window?.attributes?.token
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            if (token != null && imm != null) {
                @Suppress("DEPRECATION")
                if (!imm.switchToNextInputMethod(token, false)) {
                    imm.showInputMethodPicker()
                }
            } else {
                imm?.showInputMethodPicker()
            }
        }
    }

    private fun openNovaKeySettings() {
        val intent = Intent(this, SettingsActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    private fun openNovaKeyUpdate() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(ApkDownloadService.EXTRA_OPEN_UPDATE_SHEET, true)
        }
        runCatching { startActivity(intent) }
    }

    private fun openTelegramChannel() {
        TelegramHelper.openTelegramLink(
            context = this,
            url = app.updateRepository.telegramChannelUrl.value,
            fallback = UpdateConfig.DEFAULT_TELEGRAM_CHANNEL_URL
        )
    }

    private fun launchVoicePermissionActivity() {
        val intent = Intent(this, VoicePermissionActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    private fun openVoicePackageSettings() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(MainActivity.EXTRA_OPEN_VOICE_SETTINGS, true)
        }
        runCatching { startActivity(intent) }
    }
}

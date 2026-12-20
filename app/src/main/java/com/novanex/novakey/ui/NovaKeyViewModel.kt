package com.novanex.novakey.ui

import android.app.Application
import android.graphics.RectF
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.novanex.novakey.NovaKeyApplication
import com.novanex.novakey.data.local.CustomEmoteEntity
import com.novanex.novakey.data.local.PersonalWordEntity
import com.novanex.novakey.data.models.KeyboardLanguage
import com.novanex.novakey.data.models.KeyboardSettings
import com.novanex.novakey.data.models.VoiceTypingEngine
import com.novanex.novakey.multilang.LanguageProfile
import com.novanex.novakey.themes.BuiltInThemes
import com.novanex.novakey.themes.KeyboardThemeConfig
import com.novanex.novakey.update.ApkDownloadState
import com.novanex.novakey.update.RemoteUpdateInfo
import com.novanex.novakey.update.TelegramHelper
import com.novanex.novakey.update.TelegramOpenResult
import com.novanex.novakey.update.UpdateCheckState
import com.novanex.novakey.update.UpdateConfig
import com.novanex.novakey.utils.ImeStatus
import com.novanex.novakey.utils.ImeSystemUtils
import com.novanex.novakey.voiceai.DownloadState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NovaKeyViewModel(application: Application) : AndroidViewModel(application) {
    val app = application as NovaKeyApplication

    val settings: StateFlow<KeyboardSettings> = app.preferencesRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), KeyboardSettings())

    val activeTheme: StateFlow<KeyboardThemeConfig> = app.themeRepository.activeThemeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BuiltInThemes.all.first())

    val allThemes: StateFlow<List<KeyboardThemeConfig>> = app.themeRepository.allThemesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BuiltInThemes.all)

    val emotes: StateFlow<List<CustomEmoteEntity>> = app.customEmoteManager.allEmotesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val personalWords: StateFlow<List<PersonalWordEntity>> = app.suggestionEngine.personalWordsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val updateCheckState: StateFlow<UpdateCheckState> = app.updateRepository.updateCheckState
    val downloadState: StateFlow<ApkDownloadState> = app.updateRepository.downloadState
    val voiceDownloadState: StateFlow<DownloadState> = app.voiceModelPackageManager.downloadState
    val hasVoiceMicPermission: StateFlow<Boolean> = app.voiceTypingCoordinator.hasPermissionFlow
    val isSystemSpeechAvailable: StateFlow<Boolean> = app.voiceTypingCoordinator.isSystemSpeechAvailable
    val telegramContactUrl: StateFlow<String> = app.updateRepository.telegramContactUrl
    val telegramChannelUrl: StateFlow<String> = app.updateRepository.telegramChannelUrl

    private val _isUpdateDialogOpen = MutableStateFlow(false)
    val isUpdateDialogOpen: StateFlow<Boolean> = _isUpdateDialogOpen.asStateFlow()

    private val _imeStatus = MutableStateFlow(ImeSystemUtils.getImeStatus(application))
    val imeStatus: StateFlow<ImeStatus> = _imeStatus.asStateFlow()

    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

    fun refreshImeStatus() {
        _imeStatus.value = ImeSystemUtils.getImeStatus(app)
        app.updateRepository.recheckInstalledVersion()
        refreshVoiceStatus()
    }

    fun refreshVoiceStatus() {
        app.voiceModelPackageManager.refreshStatus()
        app.voiceTypingCoordinator.refreshPermissionState()
        app.voiceTypingCoordinator.refreshSystemSpeechAvailability()
    }

    fun selectVoiceEngine(engine: VoiceTypingEngine) {
        app.voiceTypingCoordinator.setEngine(engine)
        updateSettings { it.copy(voiceTypingEngine = engine) }
        _uiMessage.value = "Voice typing switched to ${engine.displayName}"
    }

    fun startVoiceModelDownload() {
        app.voiceModelPackageManager.startDownload()
    }

    fun cancelVoiceModelDownload() {
        app.voiceModelPackageManager.cancelDownload()
    }

    fun retryVoiceModelDownload() {
        app.voiceModelPackageManager.retryDownload()
    }

    fun deleteVoiceModelPackage() {
        app.voiceTypingCoordinator.deleteModelPackage()
        _uiMessage.value = "Deleted Offline Voice AI package"
    }

    fun onVoiceMicPermissionUpdated(granted: Boolean) {
        app.voiceTypingCoordinator.onPermissionResult(granted)
        _uiMessage.value = if (granted) {
            "Microphone permission granted"
        } else {
            "Microphone permission denied"
        }
    }

    fun checkForUpdates(force: Boolean = false) {
        viewModelScope.launch {
            val res = app.updateRepository.checkForUpdates(force = force)
            if (force) {
                when (res) {
                    is UpdateCheckState.UpdateAvailable -> _isUpdateDialogOpen.value = true
                    is UpdateCheckState.UpToDate -> _uiMessage.value = "NOVAKEY v${res.installedVersionName} is up to date"
                    is UpdateCheckState.Error -> _uiMessage.value = res.message
                    else -> Unit
                }
            }
        }
    }

    fun openUpdateDialog() {
        _isUpdateDialogOpen.value = true
    }

    fun dismissUpdateDialog() {
        val current = updateCheckState.value
        if (current is UpdateCheckState.UpdateAvailable && current.info.forceUpdate) {
            return
        }
        _isUpdateDialogOpen.value = false
    }

    fun startUpdateDownload(info: RemoteUpdateInfo) {
        app.updateRepository.startDownload(info)
    }

    fun cancelUpdateDownload() {
        app.updateRepository.cancelDownload()
    }

    fun retryUpdateDownload() {
        app.updateRepository.retryDownload()
    }

    fun openTelegramContact() {
        val result = TelegramHelper.openTelegramLink(
            context = app,
            url = telegramContactUrl.value,
            fallback = UpdateConfig.DEFAULT_TELEGRAM_CONTACT_URL
        )
        if (result is TelegramOpenResult.Failed) {
            _uiMessage.value = result.message
        }
    }

    fun openTelegramChannel() {
        val result = TelegramHelper.openTelegramLink(
            context = app,
            url = telegramChannelUrl.value,
            fallback = UpdateConfig.DEFAULT_TELEGRAM_CHANNEL_URL
        )
        if (result is TelegramOpenResult.Failed) {
            _uiMessage.value = result.message
        }
    }

    fun clearMessage() {
        _uiMessage.value = null
    }

    fun showMessage(msg: String) {
        _uiMessage.value = msg
    }

    fun updateSettings(transform: (KeyboardSettings) -> KeyboardSettings) {
        viewModelScope.launch {
            app.preferencesRepository.updateSettings(transform)
        }
    }

    fun applyTheme(themeId: String) {
        viewModelScope.launch {
            app.themeRepository.applyTheme(themeId)
            _uiMessage.value = "Applied theme"
        }
    }

    fun duplicateTheme(source: KeyboardThemeConfig, name: String) {
        viewModelScope.launch {
            val saved = app.themeRepository.duplicateTheme(source, name)
            app.themeRepository.applyTheme(saved.id)
            _uiMessage.value = "Saved '${saved.name}'"
        }
    }

    fun saveCustomThemeFromCurrent(name: String) {
        viewModelScope.launch {
            val current = activeTheme.value
            val saved = app.themeRepository.saveCustomTheme(
                current.copy(id = "", name = name.ifBlank { "Custom Theme" }, isBuiltIn = false)
            )
            app.themeRepository.applyTheme(saved.id)
            _uiMessage.value = "Saved custom theme '${saved.name}'"
        }
    }

    fun renameTheme(theme: KeyboardThemeConfig, newName: String) {
        viewModelScope.launch {
            app.themeRepository.renameTheme(theme, newName)
            _uiMessage.value = "Renamed theme"
        }
    }

    fun deleteTheme(themeId: String) {
        viewModelScope.launch {
            app.themeRepository.deleteCustomTheme(themeId, settings.value.activeThemeId)
            _uiMessage.value = "Deleted custom theme"
        }
    }

    fun importThemeJson(json: String) {
        viewModelScope.launch {
            val imported = app.themeRepository.importThemeJson(json)
            _uiMessage.value = if (imported != null) {
                "Imported theme '${imported.name}'"
            } else {
                "Invalid NOVAKEY theme JSON"
            }
        }
    }

    fun resetThemeToDefault() {
        viewModelScope.launch {
            app.themeRepository.resetToDefault()
            _uiMessage.value = "Theme reset to Midnight Black"
        }
    }

    fun setCustomBackgroundFromUri(uri: Uri) {
        viewModelScope.launch {
            val path = app.customEmoteManager.saveBackgroundPhoto(uri)
            if (path != null) {
                updateSettings { it.copy(customBgImagePath = path) }
                _uiMessage.value = "Custom keyboard background updated"
            } else {
                _uiMessage.value = "Failed to load selected photo"
            }
        }
    }

    fun clearCustomBackground() {
        updateSettings { it.copy(customBgImagePath = null) }
        _uiMessage.value = "Restored default theme background"
    }

    fun toggleLanguageEnabled(langId: String) {
        updateSettings { s ->
            val current = s.enabledLanguageIds.toMutableList()
            if (langId in current) {
                if (current.size > 1) {
                    current.remove(langId)
                }
            } else {
                current.add(langId)
            }
            val nextActive = if (s.activeLanguageId in current) s.activeLanguageId else current.first()
            s.copy(enabledLanguageIds = current, activeLanguageId = nextActive)
        }
    }

    fun moveLanguage(langId: String, delta: Int) {
        updateSettings { s ->
            val list = s.enabledLanguageIds.toMutableList()
            val idx = list.indexOf(langId)
            val target = idx + delta
            if (idx >= 0 && target in list.indices) {
                val item = list.removeAt(idx)
                list.add(target, item)
            }
            s.copy(enabledLanguageIds = list)
        }
    }

    fun setActiveLanguage(langId: String) {
        updateSettings { s ->
            val list = if (langId in s.enabledLanguageIds) s.enabledLanguageIds else listOf(langId) + s.enabledLanguageIds
            s.copy(activeLanguageId = langId, enabledLanguageIds = list)
        }
    }

    fun getAllAvailableLanguages(): List<LanguageProfile> =
        app.languageSelectorManager.getAllLanguages()

    fun moveToolbarItem(itemId: String, delta: Int) {
        updateSettings { s ->
            val list = s.toolbarOrder.toMutableList()
            val idx = list.indexOf(itemId)
            val target = idx + delta
            if (idx >= 0 && target in list.indices) {
                val item = list.removeAt(idx)
                list.add(target, item)
            }
            s.copy(toolbarOrder = list)
        }
    }

    fun importEmote(
        uri: Uri,
        name: String,
        category: String,
        isSticker: Boolean,
        cropRect: RectF,
        sizePx: Int
    ) {
        viewModelScope.launch {
            val saved = app.customEmoteManager.importImage(
                uri = uri,
                name = name,
                category = category,
                isSticker = isSticker,
                cropRect = cropRect,
                targetSizePx = sizePx
            )
            _uiMessage.value = if (saved != null) "Imported '${saved.name}'" else "Could not import image"
        }
    }

    fun updateEmote(entity: CustomEmoteEntity) {
        viewModelScope.launch { app.customEmoteManager.updateEmote(entity) }
    }

    fun toggleEmoteFavorite(entity: CustomEmoteEntity) {
        viewModelScope.launch { app.customEmoteManager.toggleFavorite(entity) }
    }

    fun deleteEmote(entity: CustomEmoteEntity) {
        viewModelScope.launch {
            app.customEmoteManager.deleteEmote(entity)
            _uiMessage.value = "Removed '${entity.name}'"
        }
    }

    fun exportEmotesBackup(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val json = app.customEmoteManager.exportBackupJson()
            onReady(json)
        }
    }

    fun importEmotesBackup(json: String) {
        viewModelScope.launch {
            val count = runCatching { app.customEmoteManager.importBackupJson(json) }.getOrDefault(0)
            _uiMessage.value = if (count > 0) "Imported $count emotes/stickers" else "No valid emotes found in backup"
        }
    }

    fun addShortcut(shortcut: String, expansion: String, language: String = KeyboardLanguage.MYANMAR_STANDARD.id) {
        if (shortcut.isBlank() || expansion.isBlank()) return
        viewModelScope.launch {
            app.suggestionEngine.addShortcut(shortcut, expansion, language)
            _uiMessage.value = "Added shortcut '$shortcut' → '$expansion'"
        }
    }

    fun deletePersonalWord(id: Long) {
        viewModelScope.launch { app.suggestionEngine.deleteWord(id) }
    }

    fun completeOnboarding() {
        updateSettings { it.copy(onboardingCompleted = true) }
    }
}

package com.novanex.novakey

import android.app.Application
import com.novanex.novakey.data.local.NovaKeyDatabase
import com.novanex.novakey.data.local.PreferencesRepository
import com.novanex.novakey.emoji.EmojiManager
import com.novanex.novakey.emotes.CustomEmoteManager
import com.novanex.novakey.emotes.GifAndTranslateService
import com.novanex.novakey.multilang.DynamicKeyboardBuilder
import com.novanex.novakey.multilang.ExtendedFontManager
import com.novanex.novakey.multilang.InputEngineRouter
import com.novanex.novakey.multilang.LanguageSelectorManager
import com.novanex.novakey.multilang.LayoutLoader
import com.novanex.novakey.myanmar.MyanmarInputEngine
import com.novanex.novakey.myanmar.MyanmarPhoneticEngine
import com.novanex.novakey.themes.ThemeRepository
import com.novanex.novakey.typing.ClipboardHistoryManager
import com.novanex.novakey.typing.SuggestionEngine
import com.novanex.novakey.update.UpdateRepository
import com.novanex.novakey.voiceai.ModelPackageManager
import com.novanex.novakey.voiceai.VoiceTypingCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NovaKeyApplication : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database by lazy { NovaKeyDatabase.getInstance(this) }
    val preferencesRepository by lazy { PreferencesRepository(this) }
    val themeRepository by lazy { ThemeRepository(database.customThemeDao(), preferencesRepository) }
    val suggestionEngine by lazy { SuggestionEngine(database.personalWordDao()) }
    val clipboardHistoryManager by lazy { ClipboardHistoryManager(this, database.clipboardDao()) }
    val emojiManager by lazy { EmojiManager(database.emojiStatDao()) }
    val customEmoteManager by lazy { CustomEmoteManager(this, database.customEmoteDao()) }
    val gifAndTranslateService by lazy { GifAndTranslateService(this, database.savedGifDao()) }
    val myanmarInputEngine by lazy { MyanmarInputEngine() }
    val myanmarPhoneticEngine by lazy { MyanmarPhoneticEngine() }
    val layoutLoader by lazy { LayoutLoader(assets) }
    val languageSelectorManager by lazy { LanguageSelectorManager(layoutLoader) }
    val inputEngineRouter by lazy { InputEngineRouter(myanmarInputEngine, languageSelectorManager) }
    val extendedFontManager by lazy { ExtendedFontManager(this) }
    val updateRepository by lazy { UpdateRepository(this) }
    val voiceModelPackageManager by lazy { ModelPackageManager(this) }
    val voiceTypingCoordinator by lazy { VoiceTypingCoordinator(this, voiceModelPackageManager) }

    override fun onCreate() {
        super.onCreate()
        DynamicKeyboardBuilder.registry = languageSelectorManager
        languageSelectorManager.ensureLoaded()
        clipboardHistoryManager.startListening()
        appScope.launch {
            customEmoteManager.ensureStarterStickersSeeded()
        }
        appScope.launch {
            suggestionEngine.personalWordsFlow.collect { words ->
                suggestionEngine.updateCachedPersonalWords(words)
                val phoneticEntries = words
                    .filter { it.isUserShortcut && it.shortcut.isNotBlank() }
                    .groupBy { it.shortcut.lowercase() }
                    .mapValues { (_, list) -> list.map { it.word } }
                myanmarPhoneticEngine.setCustomDictionary(phoneticEntries)
            }
        }
    }
}

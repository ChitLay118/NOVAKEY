package com.novanex.novakey.themes

import com.novanex.novakey.data.local.CustomThemeDao
import com.novanex.novakey.data.local.CustomThemeEntity
import com.novanex.novakey.data.local.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

class ThemeRepository(
    private val customThemeDao: CustomThemeDao,
    private val prefsRepo: PreferencesRepository
) {
    val customThemesFlow: Flow<List<KeyboardThemeConfig>> = customThemeDao.observeAll().map { entities ->
        entities.mapNotNull { KeyboardThemeConfig.fromJson(it.jsonConfig) }
    }

    val allThemesFlow: Flow<List<KeyboardThemeConfig>> = customThemesFlow.map { custom ->
        BuiltInThemes.all + custom
    }

    val activeThemeFlow: Flow<KeyboardThemeConfig> = combine(
        allThemesFlow,
        prefsRepo.settingsFlow
    ) { themes, settings ->
        val base = themes.firstOrNull { it.id == settings.activeThemeId } ?: BuiltInThemes.all.first()
        base.withSettingsOverrides(settings)
    }

    suspend fun applyTheme(themeId: String) {
        prefsRepo.updateSettings {
            it.copy(
                activeThemeId = themeId,
                overrideKeyBgColor = null,
                overrideKeyTextColor = null,
                overrideSpecialKeyBgColor = null,
                overrideSpecialKeyTextColor = null
            )
        }
    }

    suspend fun saveCustomTheme(theme: KeyboardThemeConfig): KeyboardThemeConfig {
        val cleanId = if (theme.isBuiltIn || theme.id.isBlank()) {
            "custom_${UUID.randomUUID().toString().take(8)}"
        } else {
            theme.id
        }
        val saved = theme.copy(id = cleanId, isBuiltIn = false)
        customThemeDao.upsert(
            CustomThemeEntity(
                id = saved.id,
                name = saved.name,
                jsonConfig = saved.toJson()
            )
        )
        return saved
    }

    suspend fun duplicateTheme(source: KeyboardThemeConfig, newName: String): KeyboardThemeConfig {
        val copy = source.copy(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = newName,
            isBuiltIn = false
        )
        return saveCustomTheme(copy)
    }

    suspend fun renameTheme(theme: KeyboardThemeConfig, newName: String) {
        if (theme.isBuiltIn) return
        saveCustomTheme(theme.copy(name = newName))
    }

    suspend fun deleteCustomTheme(themeId: String, currentActiveId: String) {
        customThemeDao.deleteById(themeId)
        if (currentActiveId == themeId) {
            applyTheme(BuiltInThemes.all.first().id)
        }
    }

    suspend fun importThemeJson(json: String): KeyboardThemeConfig? {
        val parsed = KeyboardThemeConfig.fromJson(json) ?: return null
        val saved = saveCustomTheme(parsed.copy(id = "custom_${UUID.randomUUID().toString().take(8)}"))
        applyTheme(saved.id)
        return saved
    }

    suspend fun resetToDefault() {
        prefsRepo.updateSettings {
            it.copy(
                activeThemeId = BuiltInThemes.all.first().id,
                customBgImagePath = null,
                customBgBrightness = 0.75f,
                customBgOpacity = 0.90f,
                customBgBlurDp = 0f,
                customBgOverlayAlpha = 0.35f,
                overrideKeyBgColor = null,
                overrideKeyTextColor = null,
                overrideSpecialKeyBgColor = null,
                overrideSpecialKeyTextColor = null
            )
        }
    }
}

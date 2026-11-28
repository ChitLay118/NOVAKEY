package com.novanex.novakey.multilang

import com.novanex.novakey.data.models.KeyboardLanguage

/**
 * Central registry merging NOVAKEY's 6 built-in legacy languages with all
 * data-driven languages loaded from assets/layouts/manifest.json.
 */
class LanguageSelectorManager(
    private val layoutLoader: LayoutLoader
) {
    @Volatile
    private var profilesById: Map<String, LanguageProfile> = buildMap {
        BUILT_IN_PROFILES.forEach { put(it.id, it) }
    }

    @Volatile
    private var orderedProfiles: List<LanguageProfile> = BUILT_IN_PROFILES

    @Volatile
    private var initialized = false

    fun ensureLoaded() {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val manifest = layoutLoader.loadManifest()
            val merged = LinkedHashMap<String, LanguageProfile>()

            // Always register built-in legacy passthrough languages first
            BUILT_IN_PROFILES.forEach { merged[it.id] = it }

            // Merge manifest entries; built-in IDs preserve LEGACY_PASSTHROUGH engineMode
            manifest.languages.forEach { entry ->
                val existing = merged[entry.id]
                if (existing != null && existing.isLegacyPassthrough) {
                    merged[entry.id] = existing
                } else {
                    merged[entry.id] = entry
                }
            }

            profilesById = merged
            orderedProfiles = merged.values.toList()
            initialized = true
        }
    }

    fun getAllLanguages(): List<LanguageProfile> {
        ensureLoaded()
        return orderedProfiles
    }

    fun findProfile(languageId: String): LanguageProfile? {
        ensureLoaded()
        return profilesById[languageId]
    }

    fun getProfile(languageId: String): LanguageProfile {
        return findProfile(languageId) ?: resolveFallbackProfile(languageId)
    }

    fun isMyanmarScript(languageId: String): Boolean = getProfile(languageId).isMyanmar

    fun isPhonetic(languageId: String): Boolean = getProfile(languageId).isPhonetic

    fun supportsVirama(languageId: String): Boolean = getProfile(languageId).supportsVirama

    fun getDisplayName(languageId: String): String = getProfile(languageId).displayName

    fun getShortBadge(languageId: String): String = getProfile(languageId).shortBadge

    fun getSpacebarLabel(languageId: String): String {
        return when (languageId) {
            KeyboardLanguage.MYANMAR_STANDARD.id -> "◀  Unicode  ▶"
            KeyboardLanguage.MYANMAR_PHONETIC.id -> "◀  Phonetic  ▶"
            KeyboardLanguage.ENGLISH_US.id -> "◀  English  ▶"
            else -> "◀  ${getShortBadge(languageId)}  ▶"
        }
    }

    fun loadLayout(languageId: String): JsonKeyboardLayout? {
        val profile = findProfile(languageId) ?: return null
        return layoutLoader.loadLayout(profile)
    }

    fun loadRules(languageId: String): CanonicalRuleConfig? {
        val profile = findProfile(languageId) ?: return null
        return layoutLoader.loadRules(profile)
    }

    companion object {
        val BUILT_IN_PROFILES: List<LanguageProfile> = KeyboardLanguage.entries.map { lang ->
            LanguageProfile(
                id = lang.id,
                displayName = lang.displayName,
                nativeLabel = lang.nativeLabel,
                shortBadge = lang.shortBadge,
                scriptGroup = "built_in",
                unicodeRange = if (lang.isMyanmar) "U+1000–U+109F" else "ASCII/Latin",
                isMyanmar = lang.isMyanmar,
                isPhonetic = lang.isPhonetic,
                supportsVirama = lang.isMyanmar && !lang.isPhonetic,
                requiresExtendedFont = false,
                engineMode = EngineMode.LEGACY_PASSTHROUGH.name
            )
        }

        private val BUILT_IN_MAP: Map<String, LanguageProfile> =
            BUILT_IN_PROFILES.associateBy { it.id }

        fun resolveFallbackProfile(languageId: String): LanguageProfile {
            return BUILT_IN_MAP[languageId]
                ?: DynamicKeyboardBuilder.registry?.findProfile(languageId)
                ?: BUILT_IN_MAP[KeyboardLanguage.MYANMAR_STANDARD.id]!!
        }

        fun resolveSpacebarLabel(languageId: String): String {
            return DynamicKeyboardBuilder.registry?.getSpacebarLabel(languageId) ?: when (languageId) {
                KeyboardLanguage.MYANMAR_STANDARD.id -> "◀  Unicode  ▶"
                KeyboardLanguage.MYANMAR_PHONETIC.id -> "◀  Phonetic  ▶"
                KeyboardLanguage.ENGLISH_US.id -> "◀  English  ▶"
                else -> "◀  ${resolveFallbackProfile(languageId).shortBadge}  ▶"
            }
        }

        fun resolveDisplayName(languageId: String): String =
            resolveFallbackProfile(languageId).displayName

        fun resolveIsMyanmar(languageId: String): Boolean =
            resolveFallbackProfile(languageId).isMyanmar

        fun resolveIsPhonetic(languageId: String): Boolean =
            resolveFallbackProfile(languageId).isPhonetic

        fun resolveSupportsVirama(languageId: String): Boolean =
            resolveFallbackProfile(languageId).supportsVirama
    }
}

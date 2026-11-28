package com.novanex.novakey.multilang

import android.content.res.AssetManager
import com.squareup.moshi.Moshi
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads and caches language manifest, JSON keymaps, and canonical input rules
 * from Android assets/ without external dependencies.
 */
class LayoutLoader(
    private val assetManager: AssetManager? = null
) {
    private val moshi: Moshi = Moshi.Builder().build()
    private val manifestAdapter = moshi.adapter(LanguageManifestFile::class.java)
    private val layoutAdapter = moshi.adapter(JsonKeyboardLayout::class.java)
    private val ruleAdapter = moshi.adapter(CanonicalRuleConfig::class.java)

    @Volatile
    private var cachedManifest: LanguageManifestFile? = null
    private val layoutCache = ConcurrentHashMap<String, JsonKeyboardLayout>()
    private val ruleCache = ConcurrentHashMap<String, CanonicalRuleConfig>()

    fun loadManifest(): LanguageManifestFile {
        cachedManifest?.let { return it }
        val raw = readAssetText(MANIFEST_ASSET_PATH) ?: return LanguageManifestFile()
        val parsed = parseManifest(raw) ?: LanguageManifestFile()
        cachedManifest = parsed
        return parsed
    }

    fun loadLayout(profile: LanguageProfile): JsonKeyboardLayout? {
        layoutCache[profile.id]?.let { return it }
        val assetPath = profile.layoutFile?.takeIf { it.isNotBlank() }
            ?: "$LAYOUTS_DIR/${profile.id}.json"
        val raw = readAssetText(assetPath) ?: return null
        val parsed = parseLayout(raw) ?: return null
        layoutCache[profile.id] = parsed
        return parsed
    }

    fun loadRules(profile: LanguageProfile): CanonicalRuleConfig? {
        ruleCache[profile.id]?.let { return it }
        val assetPath = profile.rulesFile?.takeIf { it.isNotBlank() }
            ?: "$RULES_DIR/${profile.id}_rules.json"
        val raw = readAssetText(assetPath) ?: return null
        val parsed = parseRules(raw) ?: return null
        ruleCache[profile.id] = parsed
        return parsed
    }

    fun parseManifest(json: String): LanguageManifestFile? =
        runCatching { manifestAdapter.fromJson(json) }.getOrNull()

    fun parseLayout(json: String): JsonKeyboardLayout? =
        runCatching { layoutAdapter.fromJson(json) }.getOrNull()

    fun parseRules(json: String): CanonicalRuleConfig? =
        runCatching { ruleAdapter.fromJson(json) }.getOrNull()

    fun clearCache() {
        cachedManifest = null
        layoutCache.clear()
        ruleCache.clear()
    }

    private fun readAssetText(path: String): String? {
        val assets = assetManager ?: return null
        return runCatching {
            assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull()
    }

    companion object {
        const val MANIFEST_ASSET_PATH = "layouts/manifest.json"
        const val LAYOUTS_DIR = "layouts"
        const val RULES_DIR = "rules"
    }
}

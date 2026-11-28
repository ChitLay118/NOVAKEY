package com.novanex.novakey.multilang

import android.content.Context
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.novanex.novakey.R
import com.novanex.novakey.ui.theme.MyanmarKeyboardFontFamily
import java.util.concurrent.ConcurrentHashMap

/**
 * Resolves Compose FontFamily for Myanmar-script languages, optionally loading
 * an extended Myanmar font from assets/fonts/ when available while keeping
 * MyanmarKeyboardFontFamily as safe fallback.
 */
class ExtendedFontManager(
    private val context: Context
) {
    private val cache = ConcurrentHashMap<String, FontFamily>()

    fun fontFamilyFor(profile: LanguageProfile?): FontFamily {
        if (profile == null || !profile.requiresExtendedFont) {
            return MyanmarKeyboardFontFamily
        }
        val fontFile = profile.fontFile?.takeIf { it.isNotBlank() } ?: DEFAULT_EXTENDED_FONT
        return cache.getOrPut(fontFile) {
            buildAssetBackedFontFamily(fontFile) ?: MyanmarKeyboardFontFamily
        }
    }

    private fun buildAssetBackedFontFamily(fontFile: String): FontFamily? {
        val assetPath = "fonts/$fontFile"
        val exists = runCatching {
            context.assets.open(assetPath).use { true }
        }.getOrDefault(false)

        if (!exists) return null

        return runCatching {
            FontFamily(
                Font(path = assetPath, assetManager = context.assets, weight = FontWeight.Normal),
                Font(R.font.noto_sans_myanmar, FontWeight.Normal),
                Font(R.font.plus_jakarta_sans, FontWeight.Normal)
            )
        }.getOrNull()
    }

    companion object {
        const val DEFAULT_EXTENDED_FONT = "NotoSansMyanmar-Regular.ttf"
    }
}

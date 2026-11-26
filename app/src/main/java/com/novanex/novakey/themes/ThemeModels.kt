package com.novanex.novakey.themes

import androidx.compose.ui.graphics.Color
import com.novanex.novakey.data.models.KeyboardSettings
import org.json.JSONObject

data class KeyboardThemeConfig(
    val id: String,
    val name: String,
    val isBuiltIn: Boolean = false,
    val bgStartColor: Long,
    val bgEndColor: Long,
    val keyBgColor: Long,
    val keyTextColor: Long,
    val specialKeyBgColor: Long,
    val specialKeyTextColor: Long,
    val accentColor: Long,
    val borderColor: Long,
    val toolbarBgColor: Long,
    val toolbarIconColor: Long,
    val popupBgColor: Long,
    val popupTextColor: Long,
    val isLightTheme: Boolean = false,
    val isGlassmorphism: Boolean = false,
    val isRgbAnimated: Boolean = false,
    val defaultCornerRadiusDp: Float = 9f,
    val defaultBorderWidthDp: Float = 1f
) {
    fun bgStart() = Color(bgStartColor)
    fun bgEnd() = Color(bgEndColor)
    fun keyBg() = Color(keyBgColor)
    fun keyText() = Color(keyTextColor)
    fun specialKeyBg() = Color(specialKeyBgColor)
    fun specialKeyText() = Color(specialKeyTextColor)
    fun accent() = Color(accentColor)
    fun border() = Color(borderColor)
    fun toolbarBg() = Color(toolbarBgColor)
    fun toolbarIcon() = Color(toolbarIconColor)
    fun popupBg() = Color(popupBgColor)
    fun popupText() = Color(popupTextColor)

    fun toJson(): String = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("isBuiltIn", false)
        put("bgStartColor", bgStartColor)
        put("bgEndColor", bgEndColor)
        put("keyBgColor", keyBgColor)
        put("keyTextColor", keyTextColor)
        put("specialKeyBgColor", specialKeyBgColor)
        put("specialKeyTextColor", specialKeyTextColor)
        put("accentColor", accentColor)
        put("borderColor", borderColor)
        put("toolbarBgColor", toolbarBgColor)
        put("toolbarIconColor", toolbarIconColor)
        put("popupBgColor", popupBgColor)
        put("popupTextColor", popupTextColor)
        put("isLightTheme", isLightTheme)
        put("isGlassmorphism", isGlassmorphism)
        put("isRgbAnimated", isRgbAnimated)
        put("defaultCornerRadiusDp", defaultCornerRadiusDp.toDouble())
        put("defaultBorderWidthDp", defaultBorderWidthDp.toDouble())
    }.toString(2)

    companion object {
        fun fromJson(json: String): KeyboardThemeConfig? = runCatching {
            val obj = JSONObject(json)
            KeyboardThemeConfig(
                id = obj.getString("id"),
                name = obj.getString("name"),
                isBuiltIn = obj.optBoolean("isBuiltIn", false),
                bgStartColor = obj.getLong("bgStartColor"),
                bgEndColor = obj.getLong("bgEndColor"),
                keyBgColor = obj.getLong("keyBgColor"),
                keyTextColor = obj.getLong("keyTextColor"),
                specialKeyBgColor = obj.getLong("specialKeyBgColor"),
                specialKeyTextColor = obj.getLong("specialKeyTextColor"),
                accentColor = obj.getLong("accentColor"),
                borderColor = obj.getLong("borderColor"),
                toolbarBgColor = obj.getLong("toolbarBgColor"),
                toolbarIconColor = obj.getLong("toolbarIconColor"),
                popupBgColor = obj.getLong("popupBgColor"),
                popupTextColor = obj.getLong("popupTextColor"),
                isLightTheme = obj.optBoolean("isLightTheme", false),
                isGlassmorphism = obj.optBoolean("isGlassmorphism", false),
                isRgbAnimated = obj.optBoolean("isRgbAnimated", false),
                defaultCornerRadiusDp = obj.optDouble("defaultCornerRadiusDp", 9.0).toFloat(),
                defaultBorderWidthDp = obj.optDouble("defaultBorderWidthDp", 1.0).toFloat()
            )
        }.getOrNull()
    }
}

object BuiltInThemes {
    val all: List<KeyboardThemeConfig> = listOf(
        // 1. Midnight Black (Sleek Dark Slate Default)
        KeyboardThemeConfig(
            id = "midnight_black",
            name = "Midnight Black",
            isBuiltIn = true,
            bgStartColor = 0xFF171B24,
            bgEndColor = 0xFF171B24,
            keyBgColor = 0xFF313643,
            keyTextColor = 0xFFFFFFFF,
            specialKeyBgColor = 0xFF212632,
            specialKeyTextColor = 0xFFE2E8F0,
            accentColor = 0xFF22D3EE,
            borderColor = 0xFF12151D,
            toolbarBgColor = 0xFF141821,
            toolbarIconColor = 0xFFCBD5E1,
            popupBgColor = 0xFF22D3EE,
            popupTextColor = 0xFF090D16,
            defaultCornerRadiusDp = 8f,
            defaultBorderWidthDp = 0.6f
        ),
        // 2. Neon Purple
        KeyboardThemeConfig(
            id = "neon_purple",
            name = "Neon Purple",
            isBuiltIn = true,
            bgStartColor = 0xFF140926,
            bgEndColor = 0xFF230F45,
            keyBgColor = 0xFF2E1757,
            keyTextColor = 0xFFF5F3FF,
            specialKeyBgColor = 0xFF200F3D,
            specialKeyTextColor = 0xFFC4B5FD,
            accentColor = 0xFFD946EF,
            borderColor = 0xFF7E22CE,
            toolbarBgColor = 0xFF10071E,
            toolbarIconColor = 0xFFE9D5FF,
            popupBgColor = 0xFFD946EF,
            popupTextColor = 0xFFFFFFFF
        ),
        // 3. Cyber Blue
        KeyboardThemeConfig(
            id = "cyber_blue",
            name = "Cyber Blue",
            isBuiltIn = true,
            bgStartColor = 0xFF061322,
            bgEndColor = 0xFF0B2542,
            keyBgColor = 0xFF113154,
            keyTextColor = 0xFFE0F7FF,
            specialKeyBgColor = 0xFF0B2038,
            specialKeyTextColor = 0xFF67E8F9,
            accentColor = 0xFF00E5FF,
            borderColor = 0xFF0EA5E9,
            toolbarBgColor = 0xFF040D18,
            toolbarIconColor = 0xFF7DD3FC,
            popupBgColor = 0xFF00E5FF,
            popupTextColor = 0xFF04101D
        ),
        // 4. AMOLED Dark
        KeyboardThemeConfig(
            id = "amoled_dark",
            name = "AMOLED Dark",
            isBuiltIn = true,
            bgStartColor = 0xFF000000,
            bgEndColor = 0xFF000000,
            keyBgColor = 0xFF121212,
            keyTextColor = 0xFFFFFFFF,
            specialKeyBgColor = 0xFF0A0A0A,
            specialKeyTextColor = 0xFF9E9E9E,
            accentColor = 0xFF38BDF8,
            borderColor = 0xFF262626,
            toolbarBgColor = 0xFF000000,
            toolbarIconColor = 0xFFE5E5E5,
            popupBgColor = 0xFF262626,
            popupTextColor = 0xFFFFFFFF
        ),
        // 5. Minimal White
        KeyboardThemeConfig(
            id = "minimal_white",
            name = "Minimal White",
            isBuiltIn = true,
            bgStartColor = 0xFFF1F5F9,
            bgEndColor = 0xFFE2E8F0,
            keyBgColor = 0xFFFFFFFF,
            keyTextColor = 0xFF0F172A,
            specialKeyBgColor = 0xFFD9E2EC,
            specialKeyTextColor = 0xFF334155,
            accentColor = 0xFF0284C7,
            borderColor = 0xFFCBD5E1,
            toolbarBgColor = 0xFFE8EEF5,
            toolbarIconColor = 0xFF334155,
            popupBgColor = 0xFF0284C7,
            popupTextColor = 0xFFFFFFFF,
            isLightTheme = true
        ),
        // 6. Ocean Blue
        KeyboardThemeConfig(
            id = "ocean_blue",
            name = "Ocean Blue",
            isBuiltIn = true,
            bgStartColor = 0xFF072B47,
            bgEndColor = 0xFF0C4A6E,
            keyBgColor = 0xFF145E87,
            keyTextColor = 0xFFF0F9FF,
            specialKeyBgColor = 0xFF0E4161,
            specialKeyTextColor = 0xFFBAE6FD,
            accentColor = 0xFF38BDF8,
            borderColor = 0xFF1E78A8,
            toolbarBgColor = 0xFF052036,
            toolbarIconColor = 0xFFE0F2FE,
            popupBgColor = 0xFF38BDF8,
            popupTextColor = 0xFF052036
        ),
        // 7. Rose Pink
        KeyboardThemeConfig(
            id = "rose_pink",
            name = "Rose Pink",
            isBuiltIn = true,
            bgStartColor = 0xFF3B0D24,
            bgEndColor = 0xFF591336,
            keyBgColor = 0xFF731C48,
            keyTextColor = 0xFFFFF1F5,
            specialKeyBgColor = 0xFF521233,
            specialKeyTextColor = 0xFFFBCFE8,
            accentColor = 0xFFFB7185,
            borderColor = 0xFF9D174D,
            toolbarBgColor = 0xFF2B081A,
            toolbarIconColor = 0xFFFCE7F3,
            popupBgColor = 0xFFFB7185,
            popupTextColor = 0xFF2B081A
        ),
        // 8. Emerald Green
        KeyboardThemeConfig(
            id = "emerald_green",
            name = "Emerald Green",
            isBuiltIn = true,
            bgStartColor = 0xFF05291E,
            bgEndColor = 0xFF064E3B,
            keyBgColor = 0xFF0D6950,
            keyTextColor = 0xFFECFDF5,
            specialKeyBgColor = 0xFF084233,
            specialKeyTextColor = 0xFFA7F3D0,
            accentColor = 0xFF34D399,
            borderColor = 0xFF10B981,
            toolbarBgColor = 0xFF031F17,
            toolbarIconColor = 0xFFD1FAE5,
            popupBgColor = 0xFF34D399,
            popupTextColor = 0xFF031F17
        ),
        // 9. Sunset Gradient
        KeyboardThemeConfig(
            id = "sunset_gradient",
            name = "Sunset Gradient",
            isBuiltIn = true,
            bgStartColor = 0xFF45122E,
            bgEndColor = 0xFF8C2D19,
            keyBgColor = 0x661E0E17,
            keyTextColor = 0xFFFFF7ED,
            specialKeyBgColor = 0x882E1019,
            specialKeyTextColor = 0xFFFED7AA,
            accentColor = 0xFFFB923C,
            borderColor = 0x88F97316,
            toolbarBgColor = 0xFF330C20,
            toolbarIconColor = 0xFFFFEDD5,
            popupBgColor = 0xFFFB923C,
            popupTextColor = 0xFF2A0A18
        ),
        // 10. Myanmar Traditional (Royal Gold, Lacquer Crimson & Teak)
        KeyboardThemeConfig(
            id = "myanmar_traditional",
            name = "Myanmar Traditional",
            isBuiltIn = true,
            bgStartColor = 0xFF2C0B0E,
            bgEndColor = 0xFF4B1416,
            keyBgColor = 0xFF5D1D1E,
            keyTextColor = 0xFFFFF8E7,
            specialKeyBgColor = 0xFF3D1013,
            specialKeyTextColor = 0xFFFCD34D,
            accentColor = 0xFFF59E0B,
            borderColor = 0xFFB45309,
            toolbarBgColor = 0xFF210709,
            toolbarIconColor = 0xFFFDE68A,
            popupBgColor = 0xFFF59E0B,
            popupTextColor = 0xFF210709
        ),
        // 11. Glassmorphism
        KeyboardThemeConfig(
            id = "glassmorphism",
            name = "Glassmorphism",
            isBuiltIn = true,
            bgStartColor = 0xD9162138,
            bgEndColor = 0xD91E2D4D,
            keyBgColor = 0x38FFFFFF,
            keyTextColor = 0xFFFFFFFF,
            specialKeyBgColor = 0x24A5F3FC,
            specialKeyTextColor = 0xFFE0F2FE,
            accentColor = 0xFF67E8F9,
            borderColor = 0x55FFFFFF,
            toolbarBgColor = 0xB30F172A,
            toolbarIconColor = 0xFFF8FAFC,
            popupBgColor = 0xFF67E8F9,
            popupTextColor = 0xFF0F172A,
            isGlassmorphism = true,
            defaultCornerRadiusDp = 12f
        ),
        // 12. Gaming RGB
        KeyboardThemeConfig(
            id = "gaming_rgb",
            name = "Gaming RGB",
            isBuiltIn = true,
            bgStartColor = 0xFF0A0A0F,
            bgEndColor = 0xFF141422,
            keyBgColor = 0xFF161624,
            keyTextColor = 0xFFFFFFFF,
            specialKeyBgColor = 0xFF0F0F1A,
            specialKeyTextColor = 0xFF38BDF8,
            accentColor = 0xFF00FFA3,
            borderColor = 0xFFEC4899,
            toolbarBgColor = 0xFF06060A,
            toolbarIconColor = 0xFF00FFA3,
            popupBgColor = 0xFFEC4899,
            popupTextColor = 0xFFFFFFFF,
            isRgbAnimated = true,
            defaultCornerRadiusDp = 6f,
            defaultBorderWidthDp = 1.4f
        )
    )

    fun findById(id: String): KeyboardThemeConfig =
        all.firstOrNull { it.id == id } ?: all.first()
}

fun KeyboardThemeConfig.withSettingsOverrides(settings: KeyboardSettings): KeyboardThemeConfig = copy(
    keyBgColor = settings.overrideKeyBgColor ?: keyBgColor,
    keyTextColor = settings.overrideKeyTextColor ?: keyTextColor,
    specialKeyBgColor = settings.overrideSpecialKeyBgColor ?: specialKeyBgColor,
    specialKeyTextColor = settings.overrideSpecialKeyTextColor ?: specialKeyTextColor
)

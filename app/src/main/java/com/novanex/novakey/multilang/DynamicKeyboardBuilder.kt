package com.novanex.novakey.multilang

import com.novanex.novakey.data.models.KeyboardSettings
import com.novanex.novakey.keyboard.KeyRole
import com.novanex.novakey.keyboard.KeySpec
import com.novanex.novakey.keyboard.KeyboardLayoutManager

/**
 * Converts JSON-defined ethnic Myanmar-script layouts into NOVAKEY's native
 * List<List<KeySpec>> structure so all themes, popups, shadows, borders,
 * spacing, and bottom-row navigation behave identically to built-in layouts.
 */
object DynamicKeyboardBuilder {

    @Volatile
    var registry: LanguageSelectorManager? = null

    fun buildAlphaRows(
        languageId: String,
        settings: KeyboardSettings,
        topActionIcons: List<KeySpec>,
        bottomRowBuilder: (Boolean, KeyboardSettings) -> List<KeySpec>
    ): List<List<KeySpec>>? {
        val manager = registry ?: return null
        val profile = manager.findProfile(languageId) ?: return null
        if (profile.isLegacyPassthrough) return null
        val layout = manager.loadLayout(languageId) ?: return null
        return buildFromJson(layout, profile, settings, topActionIcons, bottomRowBuilder)
    }

    fun buildFromJson(
        layout: JsonKeyboardLayout,
        profile: LanguageProfile,
        settings: KeyboardSettings,
        topActionIcons: List<KeySpec>,
        bottomRowBuilder: (Boolean, KeyboardSettings) -> List<KeySpec>
    ): List<List<KeySpec>> {
        val result = mutableListOf<List<KeySpec>>()

        if (layout.topRightKeys.isNotEmpty()) {
            val rightKeys = layout.topRightKeys.mapIndexed { idx, def ->
                toKeySpec(def, "${layout.id}_r0_$idx", forceDark = true)
            }
            result.add(topActionIcons + rightKeys)
        }

        layout.rows.forEachIndexed { rowIdx, rowDefs ->
            val mapped = rowDefs.mapIndexed { colIdx, def ->
                toKeySpec(def, "${layout.id}_r${rowIdx + 1}_$colIdx")
            }
            val isLastCharRow = rowIdx == layout.rows.lastIndex
            val hasExplicitShiftOrBackspace = mapped.any {
                it.role == KeyRole.SHIFT || it.role == KeyRole.BACKSPACE
            }
            if (isLastCharRow && layout.wrapThirdRowWithShiftBackspace && !hasExplicitShiftOrBackspace) {
                val shiftKey = KeySpec(
                    id = "shift",
                    label = "⇧",
                    role = KeyRole.SHIFT,
                    weight = 1.4f,
                    isDarkKey = true
                )
                val backspaceKey = KeySpec(
                    id = "backspace",
                    label = "⌫",
                    role = KeyRole.BACKSPACE,
                    weight = 1.4f,
                    isDarkKey = true
                )
                result.add(listOf(shiftKey) + mapped + listOf(backspaceKey))
            } else {
                result.add(mapped)
            }
        }

        if (layout.includeBottomRow) {
            result.add(bottomRowBuilder(profile.isMyanmar, settings))
        }

        return result
    }

    private fun toKeySpec(
        def: JsonKeyDef,
        fallbackId: String,
        forceDark: Boolean = false
    ): KeySpec {
        val role = parseRole(def.role)
        val commit = def.commit ?: def.label
        val shiftLabel = def.shiftLabel ?: def.label
        val shiftCommit = def.shiftCommit ?: def.shiftLabel ?: commit
        val shiftHint = def.shiftHint ?: def.hint
        val longPress = def.longPress.ifEmpty {
            if (shiftCommit.isNotEmpty() && shiftCommit != commit) listOf(shiftCommit) else emptyList()
        }
        return KeySpec(
            id = def.id?.takeIf { it.isNotBlank() } ?: fallbackId,
            label = def.label,
            commitText = commit,
            shiftLabel = shiftLabel,
            shiftCommitText = shiftCommit,
            longPressOptions = longPress,
            weight = def.weight,
            role = role,
            hint = def.hint,
            shiftHint = shiftHint,
            isDarkKey = forceDark || def.isDark
        )
    }

    private fun parseRole(raw: String?): KeyRole = when (raw?.uppercase()) {
        "SHIFT" -> KeyRole.SHIFT
        "BACKSPACE" -> KeyRole.BACKSPACE
        "SPACE" -> KeyRole.SPACE
        "ENTER" -> KeyRole.ENTER
        "SWITCH_SYMBOLS" -> KeyRole.SWITCH_SYMBOLS
        "SWITCH_SYMBOLS_2" -> KeyRole.SWITCH_SYMBOLS_2
        "SWITCH_NUMPAD" -> KeyRole.SWITCH_NUMPAD
        "SWITCH_ALPHA" -> KeyRole.SWITCH_ALPHA
        "SWITCH_LANGUAGE" -> KeyRole.SWITCH_LANGUAGE
        "EMOJI" -> KeyRole.EMOJI
        "COMMA" -> KeyRole.COMMA
        "PERIOD" -> KeyRole.PERIOD
        "SPACER" -> KeyRole.SPACER
        else -> KeyRole.CHAR
    }
}

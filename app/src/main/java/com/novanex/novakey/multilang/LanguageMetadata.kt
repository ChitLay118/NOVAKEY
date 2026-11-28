package com.novanex.novakey.multilang

import com.squareup.moshi.JsonClass

enum class EngineMode {
    LEGACY_PASSTHROUGH,
    STANDARD_UNICODE,
    CANONICAL_REORDER
}

enum class ScriptGroup(val label: String) {
    BUILT_IN("Built-in Languages"),
    GROUP_A_CORE("Myanmar Block (U+1000–U+109F)"),
    GROUP_B_EXTENDED("Extended Myanmar (U+AA60–U+116FF)")
}

@JsonClass(generateAdapter = true)
data class LanguageProfile(
    val id: String,
    val displayName: String,
    val nativeLabel: String,
    val shortBadge: String,
    val scriptGroup: String = "group_a_core",
    val unicodeRange: String = "U+1000–U+109F",
    val isMyanmar: Boolean = true,
    val isPhonetic: Boolean = false,
    val supportsVirama: Boolean = true,
    val requiresExtendedFont: Boolean = false,
    val fontFile: String? = null,
    val layoutFile: String? = null,
    val rulesFile: String? = null,
    val engineMode: String = "STANDARD_UNICODE"
) {
    val parsedEngineMode: EngineMode
        get() = when (engineMode.uppercase()) {
            "LEGACY_PASSTHROUGH" -> EngineMode.LEGACY_PASSTHROUGH
            "CANONICAL_REORDER" -> EngineMode.CANONICAL_REORDER
            else -> EngineMode.STANDARD_UNICODE
        }

    val parsedScriptGroup: ScriptGroup
        get() = when (scriptGroup.lowercase()) {
            "built_in" -> ScriptGroup.BUILT_IN
            "group_b_extended" -> ScriptGroup.GROUP_B_EXTENDED
            else -> ScriptGroup.GROUP_A_CORE
        }

    val isLegacyPassthrough: Boolean
        get() = parsedEngineMode == EngineMode.LEGACY_PASSTHROUGH
}

@JsonClass(generateAdapter = true)
data class LanguageManifestFile(
    val version: Int = 1,
    val languages: List<LanguageProfile> = emptyList()
)

@JsonClass(generateAdapter = true)
data class JsonKeyDef(
    val id: String? = null,
    val label: String = "",
    val commit: String? = null,
    val shiftLabel: String? = null,
    val shiftCommit: String? = null,
    val hint: String = "",
    val shiftHint: String? = null,
    val longPress: List<String> = emptyList(),
    val weight: Float = 1f,
    val isDark: Boolean = false,
    val role: String? = null
)

@JsonClass(generateAdapter = true)
data class JsonKeyboardLayout(
    val id: String,
    val name: String = "",
    val topRightKeys: List<JsonKeyDef> = emptyList(),
    val rows: List<List<JsonKeyDef>> = emptyList(),
    val includeBottomRow: Boolean = true,
    val wrapThirdRowWithShiftBackspace: Boolean = true
)

@JsonClass(generateAdapter = true)
data class SequenceReplacementRule(
    val trigger: String,
    val replaceWith: String
)

@JsonClass(generateAdapter = true)
data class CanonicalRuleConfig(
    val id: String,
    val canonicalReorder: Boolean = true,
    val preventDuplicateMarks: Boolean = true,
    val visualPreVowelE: Boolean = false,
    val replacements: List<SequenceReplacementRule> = emptyList(),
    val combiningMarkRanks: Map<String, Int> = emptyMap()
)

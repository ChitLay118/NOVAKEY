package com.novanex.novakey.multilang

import android.view.KeyEvent
import android.view.inputmethod.InputConnection
import com.novanex.novakey.myanmar.MyanmarInputEngine

/**
 * Strategy interface for committing text and handling backspace across
 * built-in legacy engines and dynamic ethnic Myanmar-script plugins.
 */
interface InputEngineStrategy {
    fun commitText(ic: InputConnection, text: String, languageId: String)
    fun handleBackspace(ic: InputConnection, languageId: String): Boolean
    fun finishComposing(ic: InputConnection?)
}

/**
 * Preserves 100% of NOVAKEY's untouched built-in engines
 * (my_standard, my_phonetic, en_us, shn, mnw, ksw).
 */
class LegacyPassthroughEngine(
    private val myanmarInputEngine: MyanmarInputEngine,
    private val isMyanmarScript: (String) -> Boolean,
    private val isPhoneticMode: (String) -> Boolean
) : InputEngineStrategy {

    override fun commitText(ic: InputConnection, text: String, languageId: String) {
        if (isMyanmarScript(languageId) && !isPhoneticMode(languageId)) {
            myanmarInputEngine.commitMyanmarText(ic, text)
        } else {
            ic.commitText(text, 1)
        }
    }

    override fun handleBackspace(ic: InputConnection, languageId: String): Boolean {
        return myanmarInputEngine.handleBackspace(ic)
    }

    override fun finishComposing(ic: InputConnection?) {
        myanmarInputEngine.finishComposing(ic)
    }
}

/**
 * Standard Unicode commit engine for Group A / B Myanmar-script layouts
 * that emit logical Unicode directly while guarding invalid duplicate marks.
 */
class StandardUnicodeEngine : InputEngineStrategy {

    override fun commitText(ic: InputConnection, text: String, languageId: String) {
        if (text.isEmpty()) return
        val before = ic.getTextBeforeCursor(4, 0)?.toString().orEmpty()
        if (shouldSkipDuplicateMark(before, text)) return
        ic.commitText(text, 1)
    }

    override fun handleBackspace(ic: InputConnection, languageId: String): Boolean {
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
            return true
        }
        val before = ic.getTextBeforeCursor(8, 0)?.toString().orEmpty()
        if (before.isEmpty()) return false
        val lastCodePointCount = Character.charCount(Character.codePointBefore(before, before.length))
        ic.deleteSurroundingText(lastCodePointCount, 0)
        return true
    }

    override fun finishComposing(ic: InputConnection?) {
        ic?.finishComposingText()
    }

    private fun shouldSkipDuplicateMark(before: String, next: String): Boolean {
        if (before.isEmpty() || next.length != 1) return false
        val ch = next[0]
        val last = before.last()
        if (ch != last) return false
        return ch.code in 0x102B..0x103F ||
            ch.code in 0x1060..0x1064 ||
            ch.code in 0x1082..0x108D ||
            ch.code == 0xAA7B ||
            ch.code == 0xAA7C ||
            ch.code == 0xA9E5
    }
}

/**
 * Data-driven rule engine supporting .kmn-derived sequence replacements,
 * duplicate-mark prevention, and canonical Unicode mark ordering for
 * tonal/extended Myanmar-script languages (e.g. Kayah, Pa'O, Khamti, Phake, Tai Laing).
 */
class CanonicalRuleEngine(
    private val ruleConfigProvider: (String) -> CanonicalRuleConfig?
) : InputEngineStrategy {

    private val fallbackStandard = StandardUnicodeEngine()

    override fun commitText(ic: InputConnection, text: String, languageId: String) {
        val rules = ruleConfigProvider(languageId)
        if (rules == null) {
            fallbackStandard.commitText(ic, text, languageId)
            return
        }

        val before = ic.getTextBeforeCursor(16, 0)?.toString().orEmpty()
        val transformed = applyRules(before, text, rules)
        if (transformed == before + text) {
            ic.commitText(text, 1)
            return
        }

        val prefixLen = commonPrefixLength(before, transformed)
        val deleteCount = before.length - prefixLen
        val insertText = transformed.substring(prefixLen)

        ic.beginBatchEdit()
        if (deleteCount > 0) {
            ic.deleteSurroundingText(deleteCount, 0)
        }
        if (insertText.isNotEmpty()) {
            ic.commitText(insertText, 1)
        }
        ic.endBatchEdit()
    }

    override fun handleBackspace(ic: InputConnection, languageId: String): Boolean {
        return fallbackStandard.handleBackspace(ic, languageId)
    }

    override fun finishComposing(ic: InputConnection?) {
        ic?.finishComposingText()
    }

    /**
     * Pure helper for unit tests and live InputConnection commit.
     */
    fun applyRules(
        beforeCursor: String,
        typedText: String,
        rules: CanonicalRuleConfig
    ): String {
        if (typedText.isEmpty()) return beforeCursor

        // 1. Prevent duplicate combining marks when configured
        if (rules.preventDuplicateMarks && typedText.length == 1 && beforeCursor.isNotEmpty()) {
            val ch = typedText[0]
            if (ch == beforeCursor.last() && combiningRank(ch.code, rules) >= 0) {
                return beforeCursor
            }
        }

        var combined = beforeCursor + typedText

        // 2. Apply explicit ordered sequence replacement rules (longest trigger first)
        for (rule in rules.replacements) {
            if (rule.trigger.isNotEmpty() && combined.endsWith(rule.trigger)) {
                combined = combined.dropLast(rule.trigger.length) + rule.replaceWith
                break
            }
        }

        // 3. Reorder trailing combining marks into canonical Myanmar Unicode order
        if (rules.canonicalReorder) {
            combined = reorderTrailingCombiningMarks(combined, rules)
        }

        return combined
    }

    private fun reorderTrailingCombiningMarks(
        text: String,
        rules: CanonicalRuleConfig
    ): String {
        if (text.length < 2) return text
        var splitIdx = text.length
        while (splitIdx > 0) {
            val cp = Character.codePointBefore(text, splitIdx)
            if (combiningRank(cp, rules) < 0) break
            splitIdx -= Character.charCount(cp)
        }
        val tail = text.substring(splitIdx)
        if (tail.length <= 1) return text

        val codePoints = mutableListOf<Int>()
        var i = 0
        while (i < tail.length) {
            val cp = tail.codePointAt(i)
            codePoints.add(cp)
            i += Character.charCount(cp)
        }
        if (codePoints.size <= 1) return text

        // Sort combining marks stably by canonical rank
        val sorted = codePoints.sortedWith(compareBy { combiningRank(it, rules) })
        if (sorted == codePoints) return text

        val sb = StringBuilder(text.substring(0, splitIdx))
        sorted.forEach { sb.appendCodePoint(it) }
        return sb.toString()
    }

    private fun combiningRank(cp: Int, rules: CanonicalRuleConfig): Int {
        val hexKey = String.format("U+%04X", cp)
        rules.combiningMarkRanks[hexKey]?.let { return it }

        return when (cp) {
            // Virama / Asat kinzi / stacker
            0x1039 -> 5
            // Medials (Ya, Ra, Wa, Ha) and Mon/Shan/Karen medials
            0x103B, 0x103C, 0x103D, 0x103E, 0x105E, 0x105F, 0x1060, 0x1082 -> 10
            // Pre-base vowel E and Shan E
            0x1031, 0x1084 -> 20
            // Upper vowels (i, ii, ai, Mon ii, Shan i/ii)
            0x102D, 0x102E, 0x1032, 0x1033, 0x1034, 0x1035, 0x1085, 0x1086 -> 30
            // Lower vowels (u, uu, vocalic r/l)
            0x102F, 0x1030, 0x1058, 0x1059 -> 40
            // Tall/round AA and Shan AA
            0x102B, 0x102C, 0x1083 -> 50
            // Anusvara / Kayah/Pwo/Mon upper signs
            0x1036, 0x1071, 0x1072, 0x1073, 0x1074 -> 60
            // Asat / Killer
            0x103A -> 70
            // Dot below / Tone marks
            0x1037 -> 80
            // Visarga and ethnic tone marks (S'gaw, Pwo, Shan, Pa'O, Palaung, Tai Laing)
            0x1038, 0x1063, 0x1064, 0x1067, 0x1068, 0x1069, 0x106A, 0x106B, 0x106C, 0x106D,
            0x1087, 0x1088, 0x1089, 0x108A, 0x108B, 0x108C, 0x108D, 0x108F,
            0x109A, 0x109B, 0x109C, 0x109D, 0xAA7B, 0xAA7C, 0xAA7D, 0xA9E5 -> 90
            else -> -1
        }
    }

    private fun commonPrefixLength(a: String, b: String): Int {
        val minLen = minOf(a.length, b.length)
        var i = 0
        while (i < minLen && a[i] == b[i]) i++
        return i
    }
}

/**
 * Routes character input and backspace between NOVAKEY's unchanged legacy
 * engines and dynamic multi-language engines based on LanguageProfile.engineMode.
 */
class InputEngineRouter(
    private val myanmarInputEngine: MyanmarInputEngine,
    private val languageSelectorManager: LanguageSelectorManager
) {
    private val legacyEngine = LegacyPassthroughEngine(
        myanmarInputEngine = myanmarInputEngine,
        isMyanmarScript = { id -> languageSelectorManager.isMyanmarScript(id) },
        isPhoneticMode = { id -> languageSelectorManager.isPhonetic(id) }
    )
    private val standardUnicodeEngine = StandardUnicodeEngine()
    private val canonicalRuleEngine = CanonicalRuleEngine { id ->
        languageSelectorManager.loadRules(id)
    }

    fun resolveStrategy(languageId: String): InputEngineStrategy {
        val profile = languageSelectorManager.getProfile(languageId)
        return when (profile.parsedEngineMode) {
            EngineMode.LEGACY_PASSTHROUGH -> legacyEngine
            EngineMode.STANDARD_UNICODE -> standardUnicodeEngine
            EngineMode.CANONICAL_REORDER -> canonicalRuleEngine
        }
    }

    fun commitAlphaText(ic: InputConnection, text: String, languageId: String) {
        resolveStrategy(languageId).commitText(ic, text, languageId)
    }

    fun handleBackspace(ic: InputConnection, languageId: String): Boolean {
        val strategy = resolveStrategy(languageId)
        val handled = strategy.handleBackspace(ic, languageId)
        if (!handled) {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
        }
        return true
    }

    fun finishComposing(ic: InputConnection?, languageId: String) {
        resolveStrategy(languageId).finishComposing(ic)
    }
}

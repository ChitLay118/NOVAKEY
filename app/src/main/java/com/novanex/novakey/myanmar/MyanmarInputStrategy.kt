package com.novanex.novakey.myanmar

import android.view.inputmethod.InputConnection

/**
 * Strategy contract for Myanmar Unicode input processing modes in NOVAKEY.
 */
interface MyanmarInputStrategy {
    fun commitMyanmarText(ic: InputConnection, textToInsert: String)
    fun handleBackspace(ic: InputConnection): Boolean
    fun moveCursorLeft(ic: InputConnection)
    fun moveCursorRight(ic: InputConnection)
    fun finishComposing(ic: InputConnection?)
    fun onSelectionChanged(ic: InputConnection?)
}

/**
 * Preserved existing NOVAKEY Gboard-style Myanmar Unicode input strategy.
 * Keeps the exact existing automatic canonical cluster reordering behavior unchanged.
 */
class GboardMyanmarInputStrategy : MyanmarInputStrategy {

    override fun commitMyanmarText(ic: InputConnection, textToInsert: String) {
        if (textToInsert.isEmpty()) return

        if (textToInsert.none { MyanmarUnicodeProcessor.isMyanmarChar(it) }) {
            ic.commitText(textToInsert, 1)
            return
        }

        val before = ic.getTextBeforeCursor(16, 0)?.toString().orEmpty()
        val clusterStart = findEditableClusterStart(before)
        val existingCluster = before.substring(clusterStart)
        val effectiveInsert = MyanmarUnicodeProcessor.resolveTextForCluster(existingCluster, textToInsert)

        val combined = existingCluster + effectiveInsert
        val reordered = MyanmarUnicodeProcessor.normalizeText(combined)

        if (existingCluster.isEmpty() || reordered == combined) {
            ic.commitText(effectiveInsert, 1)
        } else {
            ic.beginBatchEdit()
            ic.deleteSurroundingText(existingCluster.length, 0)
            ic.commitText(reordered, 1)
            ic.endBatchEdit()
        }
    }

    override fun handleBackspace(ic: InputConnection): Boolean {
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
            return true
        }
        val before = ic.getTextBeforeCursor(24, 0) ?: return false
        if (before.isEmpty()) return false
        val deleteCount = MyanmarUnicodeProcessor.computeBackspaceDeleteLength(before)
        if (deleteCount > 0) {
            ic.deleteSurroundingText(deleteCount, 0)
            return true
        }
        return false
    }

    override fun moveCursorLeft(ic: InputConnection) {
        val before = ic.getTextBeforeCursor(16, 0) ?: return
        if (before.isEmpty()) return
        val step = MyanmarUnicodeProcessor.previousClusterBoundary(before)
        val totalBefore = ic.getTextBeforeCursor(2000, 0)?.length ?: return
        val newPos = (totalBefore - step).coerceAtLeast(0)
        ic.setSelection(newPos, newPos)
    }

    override fun moveCursorRight(ic: InputConnection) {
        val after = ic.getTextAfterCursor(16, 0) ?: return
        if (after.isEmpty()) return
        val step = MyanmarUnicodeProcessor.nextClusterBoundary(after)
        val totalBefore = ic.getTextBeforeCursor(2000, 0)?.length ?: return
        val newPos = totalBefore + step
        ic.setSelection(newPos, newPos)
    }

    override fun finishComposing(ic: InputConnection?) = Unit

    override fun onSelectionChanged(ic: InputConnection?) = Unit

    private fun findEditableClusterStart(before: String): Int {
        if (before.isEmpty()) return 0
        var idx = before.length - 1
        while (idx >= 0) {
            val ch = before[idx]
            if (!MyanmarUnicodeProcessor.isMyanmarChar(ch)) {
                return idx + 1
            }
            if (MyanmarUnicodeProcessor.isConsonant(ch) || MyanmarUnicodeProcessor.isIndependentVowel(ch)) {
                if (idx >= 1 && before[idx - 1] == MyanmarUnicodeProcessor.VIRAMA) {
                    idx -= 2
                    continue
                }
                if (idx >= 1 && (before[idx - 1] == MyanmarUnicodeProcessor.VOWEL_E || before[idx - 1] == MyanmarUnicodeProcessor.MEDIAL_RA)) {
                    if (idx == 1 || !MyanmarUnicodeProcessor.isConsonant(before[idx - 2])) {
                        idx--
                        continue
                    }
                }
                return idx
            }
            idx--
        }
        return 0
    }
}

/**
 * Bagan-inspired state-based Myanmar Unicode input strategy.
 *
 * Key rules implemented:
 * - Pre-base visual entries: Vowel E (U+1031 `ေ`) and Medial RA (U+103C `ြ`) enter a pending
 *   pre-base composing state rather than retroactively attaching to an already-completed consonant
 *   (e.g., `တ → ေ → န` => `တနေ`, `တ → ြ → က → ီ → း` => `တကြီး`, `က → ြ → က` => `ကကြ`).
 * - Post-base medials: Medial YA (U+103B `ျ`), Medial WA (U+103D `ွ`), and Medial HA (U+103E `ှ`)
 *   associate with their preceding base consonant cluster (`မ → ျ → ာ → း` => `များ`,
 *   `လ → ွ` => `လွ`, `က → ျ → ွ` => `ကျွ`, `မ → ှ` => `မှ`, `ရ → ှ` => `ရှ`).
 * - Medial RA + WA: both `ြ → က → ွ` and `က → ြ → ွ` resolve to canonical `ကြွ` (`\u1000\u103C\u103D`).
 * - A temporary composing marker `\u200B` isolates pending pre-base marks from preceding committed
 *   consonants so neither Android rendering nor the InputConnection prematurely fuses them, and is
 *   removed cleanly as soon as the target consonant resolves, backspace deletes it, or composing ends.
 */
class BaganMyanmarInputStrategy : MyanmarInputStrategy {

    private var pendingRa: Boolean = false
    private var pendingE: Boolean = false
    private var lastPreBase: Char? = null

    fun hasPendingPreBase(): Boolean = pendingRa || pendingE

    override fun commitMyanmarText(ic: InputConnection, textToInsert: String) {
        if (textToInsert.isEmpty()) return

        val beforeNow = ic.getTextBeforeCursor(24, 0)?.toString().orEmpty()
        syncPendingWithBuffer(beforeNow)

        // Non-Myanmar characters, Myanmar digits (၀-၉), and Myanmar punctuation (၊ ။ ၌ ၍ ၎ ၏)
        // always finalize any pending prefix cleanly and commit verbatim.
        if (textToInsert.none { MyanmarUnicodeProcessor.isMyanmarChar(it) } ||
            textToInsert.all { isMyanmarDigitOrPunctuation(it) }
        ) {
            finalizePendingInternal(ic, keepOrphanMarks = true)
            ic.commitText(textToInsert, 1)
            return
        }

        // 1. Pre-base Vowel E (U+1031): enters pending pre-base composing buffer.
        if (textToInsert == VOWEL_E_STR) {
            pendingE = true
            lastPreBase = MyanmarUnicodeProcessor.VOWEL_E
            ic.setComposingText(buildPendingComposingText(), 1)
            return
        }

        // 2. Pre-base Medial RA (U+103C): enters pending pre-base composing buffer instead of
        //    retroactively attaching to a preceding completed consonant.
        if (textToInsert == MEDIAL_RA_STR) {
            pendingRa = true
            lastPreBase = MyanmarUnicodeProcessor.MEDIAL_RA
            ic.setComposingText(buildPendingComposingText(), 1)
            return
        }

        // 3. Multi-char shortcut ending in VIRAMA (e.g., Kinzi "င်္"): commit before any pending prefix.
        if (textToInsert.endsWith(MyanmarUnicodeProcessor.VIRAMA) && textToInsert.length > 1) {
            val savedRa = pendingRa
            val savedE = pendingE
            if (savedRa || savedE) {
                clearPendingComposingSpan(ic)
            }
            ic.commitText(textToInsert, 1)
            if (savedRa || savedE) {
                pendingRa = savedRa
                pendingE = savedE
                ic.setComposingText(buildPendingComposingText(), 1)
            }
            return
        }

        // 4. Starts with a Consonant or Independent Vowel: binds any pending pre-base (ြ / ေ),
        //    or appends after an active VIRAMA (\u1039) for stacked consonants / Kinzi.
        val firstChar = textToInsert.first()
        if (MyanmarUnicodeProcessor.isConsonant(firstChar) ||
            MyanmarUnicodeProcessor.isIndependentVowel(firstChar)
        ) {
            if (pendingRa || pendingE) {
                val pendingComposing = buildPendingComposingText()
                val pendingMarks = buildPendingMarksOnly()
                pendingRa = false
                pendingE = false
                lastPreBase = null
                val formed = MyanmarUnicodeProcessor.reorderCluster(textToInsert + pendingMarks)
                ic.beginBatchEdit()
                ic.finishComposingText()
                if (pendingComposing.isNotEmpty() && beforeNow.endsWith(pendingComposing)) {
                    ic.deleteSurroundingText(pendingComposing.length, 0)
                }
                ic.commitText(formed, 1)
                ic.endBatchEdit()
                return
            }

            if (beforeNow.endsWith(MyanmarUnicodeProcessor.VIRAMA)) {
                val clusterStart = findPostBaseClusterStart(beforeNow)
                if (clusterStart < beforeNow.length) {
                    val existingCluster = beforeNow.substring(clusterStart)
                    val combined = existingCluster + textToInsert
                    val reordered = MyanmarUnicodeProcessor.reorderCluster(combined)
                    if (reordered == combined) {
                        ic.commitText(textToInsert, 1)
                    } else {
                        ic.beginBatchEdit()
                        ic.deleteSurroundingText(existingCluster.length, 0)
                        ic.commitText(reordered, 1)
                        ic.endBatchEdit()
                    }
                    return
                }
            }

            ic.commitText(textToInsert, 1)
            return
        }

        // 5. Post-base medials, dependent vowels, asat, virama, tones, and multi-char suffixes.
        if (pendingRa || pendingE) {
            val pendingText = buildPendingComposingText()
            val beforePrefix = beforeNow.removeSuffix(pendingText)
            val isPostBaseMedialForRa = (textToInsert == MEDIAL_WA_STR || textToInsert == MEDIAL_HA_STR)

            // Supports `က → ြ → ွ` => `ကြွ` when no Vowel E is pending and user continues with
            // a post-base medial `ွ`/`ှ` directly on a preceding base consonant cluster.
            if (pendingRa && !pendingE && isPostBaseMedialForRa && beforePrefix.isNotEmpty()) {
                val clusterStart = findPostBaseClusterStart(beforePrefix)
                if (clusterStart < beforePrefix.length) {
                    val existingCluster = beforePrefix.substring(clusterStart)
                    if (!existingCluster.contains(MyanmarUnicodeProcessor.MEDIAL_RA) &&
                        !existingCluster.contains(MyanmarUnicodeProcessor.MEDIAL_YA)
                    ) {
                        val reordered = MyanmarUnicodeProcessor.reorderCluster(
                            existingCluster + MyanmarUnicodeProcessor.MEDIAL_RA + textToInsert
                        )
                        pendingRa = false
                        pendingE = false
                        ic.beginBatchEdit()
                        clearPendingComposingSpan(ic)
                        ic.deleteSurroundingText(existingCluster.length, 0)
                        ic.commitText(reordered, 1)
                        ic.endBatchEdit()
                        return
                    }
                }
            }

            // Otherwise release orphan pending marks cleanly and handle post-base input.
            finalizePendingInternal(ic, keepOrphanMarks = true)
            ic.commitText(textToInsert, 1)
            return
        }

        // Normal post-base association: attach to the current preceding syllable's base consonant
        // cluster (NEVER inventing a missing consonant or reordering across a boundary).
        val clusterStart = findPostBaseClusterStart(beforeNow)
        if (clusterStart >= beforeNow.length) {
            // No preceding base consonant cluster (e.g., `ျ` or `ှ` typed at start or after space)
            ic.commitText(textToInsert, 1)
            return
        }

        val existingCluster = beforeNow.substring(clusterStart)
        val effectiveInsert = MyanmarUnicodeProcessor.resolveTextForCluster(existingCluster, textToInsert)
        val combined = existingCluster + effectiveInsert
        val reordered = MyanmarUnicodeProcessor.reorderCluster(combined)

        if (reordered == combined) {
            ic.commitText(effectiveInsert, 1)
        } else {
            ic.beginBatchEdit()
            ic.deleteSurroundingText(existingCluster.length, 0)
            ic.commitText(reordered, 1)
            ic.endBatchEdit()
        }
    }

    override fun handleBackspace(ic: InputConnection): Boolean {
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            pendingRa = false
            pendingE = false
            ic.commitText("", 1)
            return true
        }

        val before = ic.getTextBeforeCursor(24, 0)?.toString().orEmpty()
        if (before.isEmpty()) {
            pendingRa = false
            pendingE = false
            return false
        }

        syncPendingWithBuffer(before)
        if (pendingRa || pendingE) {
            val pendingText = buildPendingComposingText()
            if (before.endsWith(pendingText)) {
                if (pendingE && pendingRa) {
                    if (lastPreBase == MyanmarUnicodeProcessor.MEDIAL_RA) {
                        pendingRa = false
                        lastPreBase = MyanmarUnicodeProcessor.VOWEL_E
                    } else {
                        pendingE = false
                        lastPreBase = MyanmarUnicodeProcessor.MEDIAL_RA
                    }
                    ic.setComposingText(buildPendingComposingText(), 1)
                } else {
                    pendingRa = false
                    pendingE = false
                    lastPreBase = null
                    ic.beginBatchEdit()
                    ic.finishComposingText()
                    ic.deleteSurroundingText(pendingText.length, 0)
                    ic.endBatchEdit()
                }
                return true
            }
        }

        if (before.length >= 2 && before[before.length - 2] == PENDING_ANCHOR) {
            ic.deleteSurroundingText(2, 0)
            return true
        }
        if (before.last() == PENDING_ANCHOR) {
            ic.deleteSurroundingText(1, 0)
            return true
        }

        val deleteCount = MyanmarUnicodeProcessor.computeBackspaceDeleteLength(before)
        if (deleteCount > 0) {
            ic.deleteSurroundingText(deleteCount, 0)
            return true
        }
        return false
    }

    override fun moveCursorLeft(ic: InputConnection) {
        finalizePendingInternal(ic, keepOrphanMarks = true)
        val before = ic.getTextBeforeCursor(16, 0) ?: return
        if (before.isEmpty()) return
        val step = MyanmarUnicodeProcessor.previousClusterBoundary(before)
        val totalBefore = ic.getTextBeforeCursor(2000, 0)?.length ?: return
        val newPos = (totalBefore - step).coerceAtLeast(0)
        ic.setSelection(newPos, newPos)
    }

    override fun moveCursorRight(ic: InputConnection) {
        finalizePendingInternal(ic, keepOrphanMarks = true)
        val after = ic.getTextAfterCursor(16, 0) ?: return
        if (after.isEmpty()) return
        val step = MyanmarUnicodeProcessor.nextClusterBoundary(after)
        val totalBefore = ic.getTextBeforeCursor(2000, 0)?.length ?: return
        val newPos = totalBefore + step
        ic.setSelection(newPos, newPos)
    }

    override fun finishComposing(ic: InputConnection?) {
        if (ic != null) {
            finalizePendingInternal(ic, keepOrphanMarks = true)
        } else {
            pendingRa = false
            pendingE = false
        }
    }

    override fun onSelectionChanged(ic: InputConnection?) {
        if (!pendingRa && !pendingE) return
        if (ic == null) {
            pendingRa = false
            pendingE = false
            return
        }
        val before = ic.getTextBeforeCursor(24, 0)?.toString().orEmpty()
        syncPendingWithBuffer(before)
    }

    private fun syncPendingWithBuffer(before: String) {
        if (pendingRa || pendingE) {
            val expected = buildPendingComposingText()
            if (!before.endsWith(expected)) {
                pendingRa = false
                pendingE = false
                lastPreBase = null
            }
        }
    }

    private fun finalizePendingInternal(ic: InputConnection, keepOrphanMarks: Boolean) {
        if (!pendingRa && !pendingE) return
        val before = ic.getTextBeforeCursor(24, 0)?.toString().orEmpty()
        val expected = buildPendingComposingText()
        val marks = buildPendingMarksOnly()
        pendingRa = false
        pendingE = false
        if (before.endsWith(expected)) {
            ic.beginBatchEdit()
            ic.finishComposingText()
            ic.deleteSurroundingText(expected.length, 0)
            if (keepOrphanMarks && marks.isNotEmpty()) {
                ic.commitText(marks, 1)
            }
            ic.endBatchEdit()
        } else {
            ic.finishComposingText()
        }
    }

    private fun clearPendingComposingSpan(ic: InputConnection) {
        val before = ic.getTextBeforeCursor(24, 0)?.toString().orEmpty()
        val expected = buildPendingComposingText()
        pendingRa = false
        pendingE = false
        if (expected.isNotEmpty() && before.endsWith(expected)) {
            ic.finishComposingText()
            ic.deleteSurroundingText(expected.length, 0)
        } else {
            ic.finishComposingText()
        }
    }

    private fun buildPendingMarksOnly(): String = buildString {
        if (pendingRa) append(MyanmarUnicodeProcessor.MEDIAL_RA)
        if (pendingE) append(MyanmarUnicodeProcessor.VOWEL_E)
    }

    private fun buildPendingComposingText(): String =
        if (!pendingRa && !pendingE) "" else "$PENDING_ANCHOR${buildPendingMarksOnly()}"

    /**
     * Finds the start of the active Myanmar base consonant cluster right before the cursor.
     * Returns `before.length` if there is NO base consonant cluster (e.g., empty, space,
     * punctuation, digits, or orphan combining marks with no base).
     */
    private fun findPostBaseClusterStart(before: String): Int {
        if (before.isEmpty()) return 0
        var idx = before.length - 1
        while (idx >= 0) {
            val ch = before[idx]
            if (!MyanmarUnicodeProcessor.isMyanmarChar(ch) || isMyanmarDigitOrPunctuation(ch) || ch == PENDING_ANCHOR) {
                return before.length
            }
            if (MyanmarUnicodeProcessor.isConsonant(ch) || MyanmarUnicodeProcessor.isIndependentVowel(ch)) {
                if (idx >= 1 && before[idx - 1] == MyanmarUnicodeProcessor.VIRAMA) {
                    idx -= 2
                    continue
                }
                return idx
            }
            idx--
        }
        return before.length
    }

    private fun isMyanmarDigitOrPunctuation(c: Char): Boolean = c in '\u1040'..'\u104F'

    companion object {
        const val PENDING_ANCHOR: Char = '\u200B'
        private const val VOWEL_E_STR = "\u1031"
        private const val MEDIAL_RA_STR = "\u103C"
        private const val MEDIAL_WA_STR = "\u103D"
        private const val MEDIAL_HA_STR = "\u103E"
    }
}

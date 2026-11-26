package com.novanex.novakey.myanmar

import java.text.BreakIterator

/**
 * Canonical Myanmar Unicode (UTN #11) processor.
 * Handles character classification, visual-to-logical syllable reordering,
 * stacked consonants (virama), Kinzi, cluster-aware backspace, and cursor boundaries.
 */
object MyanmarUnicodeProcessor {

    const val CONSONANT_START = '\u1000'
    const val CONSONANT_END = '\u1021'
    const val INDEPENDENT_VOWEL_START = '\u1023'
    const val INDEPENDENT_VOWEL_END = '\u102A'

    const val TALL_AA = '\u102B'   // ါ
    const val ROUND_AA = '\u102C'  // ာ
    const val VOWEL_I = '\u102D'   // ိ
    const val VOWEL_II = '\u102E'  // ီ
    const val VOWEL_U = '\u102F'   // ု
    const val VOWEL_UU = '\u1030'  // ူ
    const val VOWEL_E = '\u1031'   // ေ
    const val VOWEL_AI = '\u1032'  // ဲ
    const val ANUSVARA = '\u1036'  // ံ
    const val DOT_BELOW = '\u1037' // ့
    const val VISARGA = '\u1038'   // း
    const val VIRAMA = '\u1039'    // ္
    const val ASAT = '\u103A'      // ်

    const val MEDIAL_YA = '\u103B' // ျ
    const val MEDIAL_RA = '\u103C' // ြ
    const val MEDIAL_WA = '\u103D' // ွ
    const val MEDIAL_HA = '\u103E' // ှ

    const val GREAT_SA = '\u103F'  // ဿ
    const val SIGN_LITTLE_SECTION = '\u104A' // ၊
    const val SIGN_SECTION = '\u104B'        // ။

    /**
     * Consonants that automatically take Tall AA (ါ, U+102B) instead of Round AA (ာ, U+102C)
     * when no medial (ျ, ြ, ွ, ှ) is attached: ခ, ဂ, င, ဒ, ပ, ဝ.
     */
    val TALL_AA_CONSONANTS: Set<Char> = setOf(
        '\u1001', // ခ
        '\u1002', // ဂ
        '\u1004', // င
        '\u1012', // ဒ
        '\u1015', // ပ
        '\u101D'  // ဝ
    )

    fun isMyanmarChar(c: Char): Boolean = c in '\u1000'..'\u109F' || c in '\uAA60'..'\uAA7F'

    fun isConsonant(c: Char): Boolean =
        c in CONSONANT_START..CONSONANT_END ||
            c == GREAT_SA ||
            c in '\u1050'..'\u1055' ||
            c in '\u105A'..'\u1061' ||
            c in '\u1065'..'\u1066' ||
            c in '\u106E'..'\u1070' ||
            c in '\u1075'..'\u1081' ||
            c == '\u108E'

    fun isIndependentVowel(c: Char): Boolean = c in INDEPENDENT_VOWEL_START..INDEPENDENT_VOWEL_END

    fun isMedial(c: Char): Boolean = c == MEDIAL_YA || c == MEDIAL_RA || c == MEDIAL_WA || c == MEDIAL_HA

    fun isDependentVowel(c: Char): Boolean =
        c == TALL_AA || c == ROUND_AA || c == VOWEL_I || c == VOWEL_II ||
            c == VOWEL_U || c == VOWEL_UU || c == VOWEL_E || c == VOWEL_AI

    fun isToneOrSign(c: Char): Boolean =
        c == ANUSVARA || c == DOT_BELOW || c == VISARGA || c == ASAT || c == VIRAMA

    fun isCombiningMark(c: Char): Boolean =
        isMedial(c) || isDependentVowel(c) || isToneOrSign(c) ||
            c in '\u1033'..'\u1035' || c in '\u1082'..'\u108D'

    /**
     * Only VOWEL_E (ေ, U+1031) and MEDIAL_RA (ြ, U+103C) visually precede their target
     * consonant in Myanmar script. Post-base medials (ျ, ွ, ှ), vowels, and tone marks
     * never attach forward to a following consonant.
     */
    fun isVisualPreBase(c: Char): Boolean = c == VOWEL_E || c == MEDIAL_RA

    fun isMyanmarDigitOrPunctuation(c: Char): Boolean = c in '\u1040'..'\u104F' || c in '\u1090'..'\u1099'

    /**
     * Returns true when typing Round AA (ာ) onto [existingCluster] should automatically produce
     * Tall AA (ါ): active consonant is one of (ခ, ဂ, င, ဒ, ပ, ဝ) with no medials (ျ, ြ, ွ, ှ).
     */
    fun shouldConvertRoundAaToTallAa(existingCluster: String): Boolean {
        if (existingCluster.isEmpty()) return false
        var activeConsonant: Char? = null
        var i = 0
        while (i < existingCluster.length) {
            val ch = existingCluster[i]
            if (isMedial(ch)) return false
            if (ch == VIRAMA && i + 1 < existingCluster.length && isConsonant(existingCluster[i + 1])) {
                activeConsonant = existingCluster[i + 1]
                i += 2
                continue
            }
            if (isConsonant(ch)) {
                activeConsonant = ch
            } else if (isIndependentVowel(ch)) {
                activeConsonant = null
            }
            i++
        }
        return activeConsonant != null && activeConsonant in TALL_AA_CONSONANTS
    }

    /**
     * Resolves an incoming character sequence against [existingCluster] before canonical reordering
     * so Round AA (ာ) commits directly as Tall AA (ါ) with zero extra InputConnection edits.
     */
    fun resolveTextForCluster(existingCluster: String, textToInsert: String): String {
        if (textToInsert.length != 1 || textToInsert[0] != ROUND_AA) return textToInsert
        return if (shouldConvertRoundAaToTallAa(existingCluster)) "\u102B" else textToInsert
    }

    /**
     * Reorders a single Myanmar syllable cluster (from its leading consonant/kinzi/pre-base)
     * into strict Unicode canonical storage order (UTN #11).
     */
    fun reorderCluster(cluster: String): String {
        if (cluster.isEmpty()) return cluster
        if (cluster.none { isMyanmarChar(it) }) return cluster

        // Extract leading Kinzi if present: \u1004\u103A\u1039
        var working = cluster
        var kinzi = ""
        if (working.startsWith("\u1004\u103A\u1039") && working.length > 3) {
            kinzi = "\u1004\u103A\u1039"
            working = working.substring(3)
        }

        val bases = mutableListOf<Char>()
        val stackedPairs = mutableListOf<Pair<Char, Char>>() // (VIRAMA, consonant)
        var hasYa = false
        var hasRa = false
        var hasWa = false
        var hasHa = false
        var hasE = false
        var upperVowel: Char? = null // ိ, ီ, ဲ
        var lowerVowel: Char? = null // ု, ူ
        var aaVowel: Char? = null    // ါ, ာ
        var hasAnusvara = false
        var hasAsat = false
        var hasDotBelow = false
        var hasVisarga = false
        val extras = StringBuilder()

        var i = 0
        while (i < working.length) {
            val ch = working[i]
            when {
                ch == VIRAMA -> {
                    if (i + 1 < working.length && isConsonant(working[i + 1])) {
                        stackedPairs.add(VIRAMA to working[i + 1])
                        i += 2
                        continue
                    } else {
                        // Trailing virama waiting for next consonant
                        extras.append(ch)
                    }
                }
                isConsonant(ch) || isIndependentVowel(ch) -> bases.add(ch)
                ch == MEDIAL_YA -> hasYa = true
                ch == MEDIAL_RA -> hasRa = true
                ch == MEDIAL_WA -> hasWa = true
                ch == MEDIAL_HA -> hasHa = true
                ch == VOWEL_E -> hasE = true
                ch == VOWEL_I || ch == VOWEL_II || ch == VOWEL_AI -> upperVowel = ch
                ch == VOWEL_U || ch == VOWEL_UU -> lowerVowel = ch
                ch == TALL_AA || ch == ROUND_AA -> aaVowel = ch
                ch == ANUSVARA -> hasAnusvara = true
                ch == ASAT -> hasAsat = true
                ch == DOT_BELOW -> hasDotBelow = true
                ch == VISARGA -> hasVisarga = true
                else -> extras.append(ch)
            }
            i++
        }

        // If there is no base consonant yet:
        // Only reorder pure visual pre-base characters if both are present; otherwise preserve input.
        if (bases.isEmpty()) {
            if (kinzi.isEmpty() && working.all { isVisualPreBase(it) }) {
                val sb = StringBuilder()
                if (hasRa) sb.append(MEDIAL_RA)
                if (hasE) sb.append(VOWEL_E)
                return sb.toString()
            }
            return cluster
        }

        val out = StringBuilder(kinzi)
        bases.forEach { out.append(it) }
        stackedPairs.forEach { (v, c) ->
            out.append(v)
            out.append(c)
        }
        // Medials order: Ya, Ra, Wa, Ha
        if (hasYa) out.append(MEDIAL_YA)
        if (hasRa) out.append(MEDIAL_RA)
        if (hasWa) out.append(MEDIAL_WA)
        if (hasHa) out.append(MEDIAL_HA)

        val activeBase = stackedPairs.lastOrNull()?.second ?: bases.lastOrNull()
        val resolvedAaVowel = if (
            aaVowel == ROUND_AA &&
            !hasYa && !hasRa && !hasWa && !hasHa &&
            activeBase != null &&
            activeBase in TALL_AA_CONSONANTS
        ) {
            TALL_AA
        } else {
            aaVowel
        }

        // Dependent vowels order: E -> (I/II/AI) -> (U/UU) -> (AA)
        if (hasE) out.append(VOWEL_E)
        upperVowel?.let { out.append(it) }
        lowerVowel?.let { out.append(it) }
        resolvedAaVowel?.let { out.append(it) }

        // Anusvara -> Asat (for killed vowels like ော်) or Asat on consonant -> Dot Below -> Visarga
        if (hasAnusvara) out.append(ANUSVARA)
        if (hasAsat) out.append(ASAT)
        if (hasDotBelow) out.append(DOT_BELOW)
        if (hasVisarga) out.append(VISARGA)
        out.append(extras)

        return out.toString()
    }

    /**
     * Normalizes an arbitrary Myanmar Unicode string by splitting into syllable chunks
     * and reordering each syllable into canonical Unicode order.
     *
     * Only visual pre-base characters (ေ, ြ) or virama/kinzi attach forward onto a subsequent
     * consonant; standalone post-base marks (ျ, ွ, ှ, vowels, tones) never jump forward.
     */
    fun normalizeText(input: String): String {
        if (input.isEmpty()) return input
        val result = StringBuilder(input.length)
        val cluster = StringBuilder()

        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (!isMyanmarChar(ch) || isMyanmarDigitOrPunctuation(ch)) {
                if (cluster.isNotEmpty()) {
                    result.append(reorderCluster(cluster.toString()))
                    cluster.clear()
                }
                result.append(ch)
                i++
                continue
            }

            // Check if this starts a new syllable:
            // A consonant starts a new syllable UNLESS previous char in cluster was VIRAMA (\u1039)
            // OR the current cluster holds ONLY visual pre-base characters (ေ and/or ြ).
            val prevIsVirama = cluster.isNotEmpty() && cluster.last() == VIRAMA
            val clusterOnlyVisualPreBase = cluster.isNotEmpty() && cluster.all { isVisualPreBase(it) }

            if ((isConsonant(ch) || isIndependentVowel(ch)) &&
                cluster.isNotEmpty() &&
                !prevIsVirama &&
                !clusterOnlyVisualPreBase
            ) {
                result.append(reorderCluster(cluster.toString()))
                cluster.clear()
            }
            cluster.append(ch)
            i++
        }

        if (cluster.isNotEmpty()) {
            result.append(reorderCluster(cluster.toString()))
        }
        return result.toString()
    }

    /**
     * Finds the start index in `before` of the current trailing Myanmar base syllable
     * (consonant + any stacked virama/Kinzi + post-base marks), or -1 if `before` does
     * not end inside a modifiable consonant syllable.
     * Never crosses backward over a previous syllable's pre-base or another consonant.
     */
    fun findCurrentSyllableStart(before: String): Int {
        if (before.isEmpty() || before.last() == VIRAMA) return -1
        var idx = before.length - 1
        while (idx >= 0) {
            val ch = before[idx]
            if (!isMyanmarChar(ch) || isMyanmarDigitOrPunctuation(ch)) {
                return -1
            }
            if (isConsonant(ch)) {
                // Include stacked consonant base (C + VIRAMA + C) or Kinzi (င + ် + ္ + C)
                if (idx >= 1 && before[idx - 1] == VIRAMA) {
                    if (idx >= 3 &&
                        before[idx - 3] == '\u1004' &&
                        before[idx - 2] == ASAT &&
                        before[idx - 1] == VIRAMA
                    ) {
                        return idx - 3
                    }
                    if (idx >= 2 && isConsonant(before[idx - 2])) {
                        idx -= 2
                        continue
                    }
                }
                return idx
            }
            if (isIndependentVowel(ch)) {
                return -1
            }
            idx--
        }
        return -1
    }

    /**
     * Computes how many UTF-16 Chars should be deleted on a single Backspace press
     * when the text ends with `textBeforeCursor`.
     * - For Myanmar combining sequences: deletes the last logical character/mark cleanly,
     *   removing orphaned virama (\u1039) if a stacked consonant is deleted.
     * - For emojis / surrogate pairs / ZWJ sequences: deletes the full grapheme cluster.
     */
    fun computeBackspaceDeleteLength(textBeforeCursor: CharSequence): Int {
        if (textBeforeCursor.isEmpty()) return 0
        val str = textBeforeCursor.toString()
        val last = str.last()

        // High/low surrogate or variation selector / ZWJ emoji sequence
        if (Character.isLowSurrogate(last) || last == '\uFE0F' || last == '\u200D') {
            val iterator = BreakIterator.getCharacterInstance()
            iterator.setText(str)
            val end = iterator.last()
            val prev = iterator.previous()
            if (prev != BreakIterator.DONE && end > prev) {
                return end - prev
            }
        }

        // If last is a Myanmar consonant preceded immediately by VIRAMA (\u1039),
        // delete both the consonant and the virama? Standard behavior deletes the consonant,
        // leaving virama ready OR deleting virama too so no invisible stray virama sits in editor.
        // Removing both (\u1039 + consonant) or removing virama when virama is at end prevents broken glyphs!
        if (str.length >= 2 && isConsonant(last) && str[str.length - 2] == VIRAMA) {
            // Check if part of Kinzi (\u1004\u103A\u1039 + consonant) -> delete consonant only or clean virama
            return 2 // deletes stacked consonant + virama cleanly
        }

        // If cursor sits right after an orphaned VIRAMA, remove it (and if Kinzi, remove asat too)
        if (last == VIRAMA) {
            return if (str.endsWith("\u1004\u103A\u1039")) 2 else 1
        }

        // Otherwise delete 1 UTF-16 char (if combining mark, removes just that mark; if base char, removes char)
        return 1
    }

    /**
     * Finds the previous grapheme/syllable boundary length for cursor-left navigation.
     */
    fun previousClusterBoundary(textBeforeCursor: CharSequence): Int {
        if (textBeforeCursor.isEmpty()) return 0
        val str = textBeforeCursor.toString()
        val last = str.last()
        if (isMyanmarChar(last) && !isMyanmarDigitOrPunctuation(last)) {
            val syllableStart = findCurrentSyllableStart(str)
            if (syllableStart >= 0) {
                return str.length - syllableStart
            }
        }
        val iterator = BreakIterator.getCharacterInstance()
        iterator.setText(str)
        val end = iterator.last()
        val prev = iterator.previous()
        return if (prev != BreakIterator.DONE) (end - prev) else 1
    }

    /**
     * Finds the next grapheme/syllable boundary length for cursor-right navigation.
     */
    fun nextClusterBoundary(textAfterCursor: CharSequence): Int {
        if (textAfterCursor.isEmpty()) return 0
        val str = textAfterCursor.toString()
        val first = str.first()
        if (isMyanmarChar(first) && !isMyanmarDigitOrPunctuation(first)) {
            var idx = 0
            // Kinzi prefix \u1004\u103A\u1039
            if (str.startsWith("\u1004\u103A\u1039") && str.length > 3 && isConsonant(str[3])) {
                idx = 4
            } else if (isConsonant(first) || isIndependentVowel(first)) {
                idx = 1
            } else {
                // Standalone mark/pre-base
                while (idx < str.length && isCombiningMark(str[idx])) {
                    idx++
                }
                return idx.coerceAtLeast(1)
            }
            while (idx < str.length) {
                val ch = str[idx]
                if (ch == VIRAMA && idx + 1 < str.length && isConsonant(str[idx + 1])) {
                    idx += 2
                    continue
                }
                if (isCombiningMark(ch)) {
                    idx++
                    continue
                }
                break
            }
            return idx.coerceAtLeast(1)
        }
        val iterator = BreakIterator.getCharacterInstance()
        iterator.setText(str)
        val start = iterator.first()
        val next = iterator.next()
        return if (next != BreakIterator.DONE) (next - start) else 1
    }
}

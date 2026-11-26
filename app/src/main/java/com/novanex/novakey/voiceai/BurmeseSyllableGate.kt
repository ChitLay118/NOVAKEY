package com.novanex.novakey.voiceai

/**
 * Validates Myanmar Unicode (U+1000..U+109F) syllable sequences during CTC beam search
 * so medials, dependent vowels, anusvara, asat, virama, and tones follow valid consonant bases
 * while resetting cleanly on spaces, English letters, numbers, and punctuation for mixed speech.
 */
object BurmeseSyllableGate {

    enum class Phase {
        EMPTY,
        BASE_CONSONANT,
        IN_MEDIAL,
        IN_VOWEL,
        IN_TONE_OR_FINAL,
        EXPECTING_STACKED
    }

    data class SyllableState(
        val phase: Phase = Phase.EMPTY,
        val medialMask: Int = 0,
        val hasVowelE: Boolean = false,
        val hasUpperVowel: Boolean = false,
        val hasLowerVowel: Boolean = false,
        val hasAa: Boolean = false,
        val hasAnusvara: Boolean = false,
        val hasAsat: Boolean = false,
        val hasDotBelow: Boolean = false,
        val hasVisarga: Boolean = false
    ) {
        val hasBase: Boolean
            get() = phase != Phase.EMPTY && phase != Phase.EXPECTING_STACKED
    }

    private const val MASK_YA = 1
    private const val MASK_RA = 2
    private const val MASK_WA = 4
    private const val MASK_HA = 8

    /**
     * Attempts to advance [state] by emitting [token] (1 or more UTF-16 chars).
     * Returns the updated [SyllableState], or `null` if the sequence is invalid Myanmar orthography.
     */
    fun advance(state: SyllableState, token: String): SyllableState? {
        if (token.isEmpty()) return state
        var cur = state
        for (i in token.indices) {
            cur = advanceChar(cur, token[i]) ?: return null
        }
        return cur
    }

    fun advanceChar(state: SyllableState, ch: Char): SyllableState? {
        // Space or SentencePiece marker '▁' (\u2581), non-Myanmar letters, digits, or Myanmar digits/punct:
        // Reject only if a virama (\u1039) was left dangling without a stacked consonant.
        if (ch == ' ' || ch == '\u2581' || !isMyanmarUnicode(ch) || isMyanmarDigitOrPunct(ch)) {
            if (state.phase == Phase.EXPECTING_STACKED) return null
            return SyllableState()
        }

        // Consonant or Independent Vowel (starts new syllable, or completes stacked virama)
        if (isConsonant(ch) || isIndependentVowel(ch)) {
            return SyllableState(phase = Phase.BASE_CONSONANT)
        }

        // Medials: \u103B (ျ), \u103C (ြ), \u103D (ွ), \u103E (ှ)
        if (ch in '\u103B'..'\u103E') {
            if (state.phase != Phase.BASE_CONSONANT && state.phase != Phase.IN_MEDIAL) return null
            val bit = when (ch) {
                '\u103B' -> MASK_YA
                '\u103C' -> MASK_RA
                '\u103D' -> MASK_WA
                '\u103E' -> MASK_HA
                else -> 0
            }
            if ((state.medialMask and bit) != 0) return null
            // Reject mutually exclusive Ya + Ra
            if (bit == MASK_YA && (state.medialMask and MASK_RA) != 0) return null
            if (bit == MASK_RA && (state.medialMask and MASK_YA) != 0) return null
            return state.copy(
                phase = Phase.IN_MEDIAL,
                medialMask = state.medialMask or bit
            )
        }

        // Dependent vowels: \u102B..\u1032 + anusvara \u1036
        if (ch in '\u102B'..'\u1032' || ch == '\u1036') {
            if (state.phase != Phase.BASE_CONSONANT &&
                state.phase != Phase.IN_MEDIAL &&
                state.phase != Phase.IN_VOWEL
            ) {
                return null
            }
            return when (ch) {
                '\u1031' -> { // ေ
                    if (state.hasVowelE) null else state.copy(phase = Phase.IN_VOWEL, hasVowelE = true)
                }
                '\u102D', '\u102E', '\u1032' -> { // ိ ီ ဲ
                    if (state.hasUpperVowel) null else state.copy(phase = Phase.IN_VOWEL, hasUpperVowel = true)
                }
                '\u102F', '\u1030' -> { // ု ူ
                    if (state.hasLowerVowel) null else state.copy(phase = Phase.IN_VOWEL, hasLowerVowel = true)
                }
                '\u102B', '\u102C' -> { // ါ ာ
                    if (state.hasAa) null else state.copy(phase = Phase.IN_VOWEL, hasAa = true)
                }
                '\u1036' -> { // ံ
                    if (state.hasAnusvara) null else state.copy(phase = Phase.IN_VOWEL, hasAnusvara = true)
                }
                else -> null
            }
        }

        // Asat: \u103A (်)
        if (ch == '\u103A') {
            if (!state.hasBase || state.hasAsat) return null
            return state.copy(
                phase = Phase.IN_TONE_OR_FINAL,
                hasAsat = true
            )
        }

        // Virama: \u1039 (္) — follows base consonant or Kinzi asat (\u1004\u103A\u1039)
        if (ch == '\u1039') {
            if (state.phase != Phase.BASE_CONSONANT && !(state.phase == Phase.IN_TONE_OR_FINAL && state.hasAsat && !state.hasDotBelow && !state.hasVisarga)) {
                return null
            }
            return state.copy(phase = Phase.EXPECTING_STACKED)
        }

        // Tones: \u1037 (့), \u1038 (း)
        if (ch == '\u1037') {
            if (!state.hasBase || state.hasDotBelow || state.hasVisarga) return null
            return state.copy(
                phase = Phase.IN_TONE_OR_FINAL,
                hasDotBelow = true
            )
        }
        if (ch == '\u1038') {
            if (!state.hasBase || state.hasVisarga) return null
            return state.copy(
                phase = Phase.IN_TONE_OR_FINAL,
                hasVisarga = true
            )
        }

        // Other Myanmar marks inside U+1000..U+109F (e.g. Shan/Mon extensions \u1033-\u1035, \u1082-\u108D)
        if (!state.hasBase) return null
        return state
    }

    private fun isMyanmarUnicode(c: Char): Boolean = c in '\u1000'..'\u109F'

    private fun isMyanmarDigitOrPunct(c: Char): Boolean = c in '\u1040'..'\u104F' || c in '\u1090'..'\u109F'

    private fun isConsonant(c: Char): Boolean =
        c in '\u1000'..'\u1021' ||
            c == '\u103F' ||
            c in '\u1050'..'\u1055' ||
            c in '\u105A'..'\u1061' ||
            c in '\u1065'..'\u1066' ||
            c in '\u106E'..'\u1070' ||
            c in '\u1075'..'\u1081' ||
            c == '\u108E'

    private fun isIndependentVowel(c: Char): Boolean = c in '\u1023'..'\u102A'
}

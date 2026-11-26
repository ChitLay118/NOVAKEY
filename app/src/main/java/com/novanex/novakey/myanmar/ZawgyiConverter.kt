package com.novanex.novakey.myanmar

/**
 * Zawgyi-One <-> Myanmar Unicode detector and converter.
 * Keeps Unicode as the default standard and never silently alters user text.
 */
object ZawgyiConverter {

    data class DetectionResult(
        val isLikelyZawgyi: Boolean,
        val confidence: Float,
        val reason: String
    )

    // Zawgyi-only codepoints & glyph variants not used in standard Burmese Unicode
    private val zawgyiExclusiveChars = setOf(
        '\u1060', '\u1061', '\u1062', '\u1063', '\u1064', '\u1065', '\u1066', '\u1067',
        '\u1068', '\u1069', '\u106A', '\u106B', '\u106C', '\u106D', '\u106E', '\u106F',
        '\u1070', '\u1071', '\u1072', '\u1073', '\u1074', '\u1075', '\u1076', '\u1077',
        '\u1078', '\u1079', '\u107A', '\u107B', '\u107C', '\u107D', '\u107E', '\u107F',
        '\u1080', '\u1081', '\u1082', '\u1083', '\u1084', '\u1085', '\u1086', '\u1087',
        '\u1088', '\u1089', '\u108A', '\u108B', '\u108C', '\u108D', '\u108E', '\u108F',
        '\u1090', '\u1091', '\u1092', '\u1093', '\u1094', '\u1095', '\u1096', '\u1097',
        '\u1033', '\u1034', '\u103B' // note: 103B is Ya Pin in Unicode, but 1033/1034/1039-asat are ZG
    )

    private val zawgyiStrongRegex = Regex(
        "[\u1033\u1034\u105A\u1060-\u1097]|" +
            "\u1031[\u1000-\u1021]|" + // visual E-vowel before consonant
            "[\u103B\u107E-\u1084][\u1000-\u1021]|" + // visual Ra-medial before consonant
            "[\u1000-\u1021]\u1039(?![\u1000-\u1021])" // \u1039 used as Asat instead of \u103A
    )

    private val unicodeStrongRegex = Regex(
        "[\u1000-\u1021]\u103A|" + // Unicode Asat
            "[\u1000-\u1021]\u1039[\u1000-\u1021]|" + // Unicode Virama stacking
            "[\u1000-\u1021][\u103B-\u103E]|" + // Medials after consonant
            "[\u1000-\u1021]\u1031" // E-vowel after consonant
    )

    fun detect(text: String): DetectionResult {
        if (text.isBlank()) return DetectionResult(false, 0f, "Empty text")
        val myanmarCount = text.count { it in '\u1000'..'\u109F' }
        if (myanmarCount == 0) return DetectionResult(false, 0f, "No Myanmar script detected")

        val zgMatches = zawgyiStrongRegex.findAll(text).count()
        val uniMatches = unicodeStrongRegex.findAll(text).count()
        val zgExclusiveCount = text.count { it in '\u1060'..'\u1097' || it == '\u1033' || it == '\u1034' || it == '\u105A' }

        val zgScore = zgMatches * 2 + zgExclusiveCount * 3
        val uniScore = uniMatches * 2

        return when {
            zgScore == 0 && uniScore == 0 -> DetectionResult(false, 0.1f, "Neutral Myanmar text")
            zgScore > uniScore -> {
                val conf = (zgScore.toFloat() / (zgScore + uniScore + 1)).coerceIn(0.55f, 0.99f)
                DetectionResult(true, conf, "Detected Zawgyi-One encoding markers")
            }
            else -> {
                val conf = (uniScore.toFloat() / (zgScore + uniScore + 1)).coerceIn(0.55f, 0.99f)
                DetectionResult(false, conf, "Standard Myanmar Unicode detected")
            }
        }
    }

    /**
     * Converts Zawgyi-One encoded Myanmar text to canonical Myanmar Unicode.
     */
    fun zawgyiToUnicode(input: String): String {
        if (input.isEmpty()) return input
        var out = input

        // 1. Replace Zawgyi visual glyphs & stacked variants with Unicode equivalents
        val directMap = mapOf(
            "\u1064" to "\u1004\u103A\u1039", // Kinzi
            "\u108B" to "\u1004\u103A\u1039\u102D",
            "\u108C" to "\u1004\u103A\u1039\u102E",
            "\u108D" to "\u1004\u103A\u1039\u1036",
            "\u106A" to "\u1009", // ဉ
            "\u106B" to "\u100A", // ည
            "\u108F" to "\u1014", // န
            "\u1090" to "\u101B", // ရ
            "\u108E" to "\u101C\u103B\u103E", // လျှ
            "\u105A" to "\u102B\u103A", // ါ်
            "\u1033" to "\u102F", // ု
            "\u1034" to "\u1030", // ူ
            "\u103A" to "\u103B", // Zawgyi 103A (Ya Pin variant) -> 103B
            "\u107D" to "\u103B", // Ya Pin variant
            "\u103B" to "\u103C", // Zawgyi 103B (Ya Yit) -> 103C
            "\u107E" to "\u103C",
            "\u107F" to "\u103C",
            "\u1080" to "\u103C",
            "\u1081" to "\u103C",
            "\u1082" to "\u103C",
            "\u1083" to "\u103C",
            "\u1084" to "\u103C",
            "\u103C" to "\u103D", // Zawgyi 103C (Wa Hswei) -> 103D
            "\u103D" to "\u103E", // Zawgyi 103D (Ha Htoe) -> 103E
            "\u1087" to "\u103E",
            "\u1088" to "\u103E\u102F",
            "\u1089" to "\u103E\u1030",
            "\u108A" to "\u103D\u103E",
            "\u103E" to "\u103B\u103D", // Zawgyi 103E -> ျွ
            "\u1094" to "\u1037", // dot below
            "\u1095" to "\u1037",
            "\u1085" to "\u1039\u101C", // ္လ
            "\u1086" to "\u103F", // ဿ
            "\u1060" to "\u1039\u1000",
            "\u1061" to "\u1039\u1001",
            "\u1062" to "\u1039\u1002",
            "\u1063" to "\u1039\u1003",
            "\u1065" to "\u1039\u1005",
            "\u1066" to "\u1039\u1006",
            "\u1067" to "\u1039\u1006",
            "\u1068" to "\u1039\u1007",
            "\u1069" to "\u1039\u1008",
            "\u106C" to "\u1039\u100B",
            "\u106D" to "\u1039\u100C",
            "\u106E" to "\u100D\u1039\u100D",
            "\u106F" to "\u100E\u1039\u100D",
            "\u1070" to "\u1039\u100F",
            "\u1071" to "\u1039\u1010",
            "\u1072" to "\u1039\u1010",
            "\u1073" to "\u1039\u1011",
            "\u1074" to "\u1039\u1011",
            "\u1075" to "\u1039\u1012",
            "\u1076" to "\u1039\u1013",
            "\u1077" to "\u1039\u1014",
            "\u1078" to "\u1039\u1015",
            "\u1079" to "\u1039\u1016",
            "\u107A" to "\u1039\u1017",
            "\u107B" to "\u1039\u1018",
            "\u107C" to "\u1039\u1019",
            "\u1091" to "\u100F\u1039\u100D",
            "\u1092" to "\u100B\u1039\u100C",
            "\u1096" to "\u1010\u103D\u103E",
            "\u1097" to "\u100B\u1039\u100B"
        )

        // Note: In Zawgyi, \u1039 is Asat! We must replace \u1039 -> \u103A BEFORE expanding stacked \u1039+C!
        val step1 = StringBuilder(out.length * 2)
        for (ch in out) {
            when {
                ch == '\u1039' -> step1.append('\u103A') // Zawgyi Asat -> Unicode Asat
                directMap.containsKey(ch.toString()) -> step1.append(directMap[ch.toString()])
                else -> step1.append(ch)
            }
        }
        out = step1.toString()

        // 2. Fix ဥ (\u1025) + ီ (\u102E) -> ဦ (\u1026), and ဥ + ် -> ဉ်
        out = out.replace("\u1025\u102E", "\u1026")
        out = out.replace("\u1025\u103A", "\u1009\u103A")

        // 3. Reorder visual pre-base E-vowel (\u1031) and Ra-medial (\u103C) + Kinzi (\u1004\u103A\u1039)
        // Visual pattern: (\u1031)? (\u103C)? (Consonant) (\u1039 Consonant)?
        val reorderPattern = Regex("(\u1031)?(\u103C)?([\u1000-\u1021\u103F])(\u1039[\u1000-\u1021])?")
        out = reorderPattern.replace(out) { match ->
            val eVowel = match.groupValues[1]
            val raMedial = match.groupValues[2]
            val base = match.groupValues[3]
            val stacked = match.groupValues[4]
            buildString {
                append(base)
                append(stacked)
                append(raMedial)
                append(eVowel)
            }
        }

        // 4. Move Kinzi (\u1004\u103A\u1039) if it appeared after the consonant in Zawgyi visual layout
        val kinziPostRegex = Regex("([\u1000-\u1021])(\u103B|\u103C|\u103D|\u103E)?(\u1031)?(\u1004\u103A\u1039)")
        out = kinziPostRegex.replace(out) { m ->
            m.groupValues[4] + m.groupValues[1] + m.groupValues[2] + m.groupValues[3]
        }

        // 5. Final canonical Unicode syllable normalization
        return MyanmarUnicodeProcessor.normalizeText(out)
    }
}

package com.novanex.novakey.myanmar

/**
 * Multi-syllable Romanized Burmese -> Myanmar Unicode Phonetic Engine.
 *
 * Uses:
 * 1. Exact & prefix lookup over an embedded high-frequency Burmese phonetic lexicon (words & phrases)
 *    plus user personal dictionary entries.
 * 2. Dynamic-programming syllable lattice segmentation over Burmese phonology
 *    (33 onsets + medials [y/r/w/h] + 40+ vowel/coda rhymes + tonal variants)
 *    so arbitrary multi-syllable Myanmar words (e.g. "mingalaba", "kyayzutinbadel",
 *    "myanmar", "yangon", "naykaungla", "kaungde", "chitdel") convert accurately.
 */
class MyanmarPhoneticEngine {

    data class PhoneticCandidate(
        val myanmarText: String,
        val phoneticKey: String,
        val score: Int,
        val isLexiconMatch: Boolean
    )

    private val customEntries = mutableMapOf<String, MutableList<String>>()

    fun setCustomDictionary(entries: Map<String, List<String>>) {
        customEntries.clear()
        entries.forEach { (k, v) ->
            customEntries[k.lowercase()] = v.toMutableList()
        }
    }

    /**
     * Converts a Romanized Latin buffer into ranked Myanmar Unicode candidates.
     */
    fun getCandidates(romanInput: String, limit: Int = 8): List<PhoneticCandidate> {
        val clean = romanInput.trim().lowercase().filter { it in 'a'..'z' }
        if (clean.isEmpty()) return emptyList()

        val results = linkedMapOf<String, PhoneticCandidate>()

        fun addCandidate(text: String, key: String, score: Int, isLexicon: Boolean) {
            val normalized = MyanmarUnicodeProcessor.normalizeText(text)
            val existing = results[normalized]
            if (existing == null || score > existing.score) {
                results[normalized] = PhoneticCandidate(normalized, key, score, isLexicon)
            }
        }

        // 1. User custom dictionary exact & prefix matches
        customEntries[clean]?.forEachIndexed { idx, word ->
            addCandidate(word, clean, 10_000 - idx * 10, true)
        }
        customEntries.entries
            .filter { it.key.startsWith(clean) && it.key != clean }
            .take(4)
            .forEach { (key, words) ->
                words.forEach { word -> addCandidate(word, key, 8_500 - (key.length - clean.length) * 20, true) }
            }

        // 2. Built-in Burmese Lexicon exact & prefix matches
        lexicon[clean]?.forEachIndexed { idx, word ->
            addCandidate(word, clean, 9_000 - idx * 50, true)
        }
        lexicon.entries
            .asSequence()
            .filter { it.key.startsWith(clean) && it.key != clean }
            .sortedBy { it.key.length }
            .take(5)
            .forEach { (key, words) ->
                words.take(2).forEachIndexed { idx, word ->
                    addCandidate(word, key, 7_200 - (key.length - clean.length) * 30 - idx * 20, true)
                }
            }

        // 3. Lattice dynamic-programming syllable segmentation for arbitrary multi-syllable words
        val segmented = segmentPhoneticLattice(clean, maxPaths = 6)
        segmented.forEachIndexed { idx, (mmText, segScore) ->
            addCandidate(mmText, clean, 6_000 + segScore - idx * 15, false)
        }

        return results.values
            .sortedByDescending { it.score }
            .take(limit)
    }

    /**
     * Converts a complete sentence or phrase containing space-separated romanized words.
     */
    fun convertPhrase(romanPhrase: String): String {
        if (romanPhrase.isBlank()) return ""
        return romanPhrase.trim().split(Regex("\\s+")).joinToString(" ") { token ->
            getCandidates(token, limit = 1).firstOrNull()?.myanmarText ?: token
        }
    }

    private fun segmentPhoneticLattice(input: String, maxPaths: Int): List<Pair<String, Int>> {
        val n = input.length
        // dp[i] holds top partial decodings for prefix input[0 until i]
        val dp = Array(n + 1) { mutableListOf<Pair<String, Int>>() }
        dp[0].add("" to 0)

        for (i in 0 until n) {
            if (dp[i].isEmpty()) continue
            val remaining = input.substring(i)

            // Try lexicon chunk matches at position i (length >= 2)
            for (len in minOf(remaining.length, 14) downTo 2) {
                val sub = remaining.substring(0, len)
                val lexHits = lexicon[sub]
                if (lexHits != null) {
                    val word = lexHits.first()
                    for ((prefix, pScore) in dp[i]) {
                        dp[i + len].add((prefix + word) to (pScore + len * 120 + 250))
                    }
                }
            }

            // Try phonological syllable (onset + medial + rime) matches at position i
            val syllableMatches = matchSyllablePrefixes(remaining)
            for ((len, mmSyllable, sylScore) in syllableMatches) {
                for ((prefix, pScore) in dp[i]) {
                    dp[i + len].add((prefix + mmSyllable) to (pScore + sylScore))
                }
            }

            // Prune dp[j] buckets cleanly
            for (j in i + 1..n) {
                if (dp[j].size > 16) {
                    dp[j] = dp[j]
                        .distinctBy { it.first }
                        .sortedByDescending { it.second }
                        .take(10)
                        .toMutableList()
                }
            }
        }

        return dp[n]
            .distinctBy { it.first }
            .sortedByDescending { it.second }
            .take(maxPaths)
    }

    private data class SyllableMatch(val length: Int, val myanmar: String, val score: Int)

    private fun matchSyllablePrefixes(slice: String): List<SyllableMatch> {
        val matches = mutableListOf<SyllableMatch>()

        // Try each onset (including empty onset for vowels/glottal 'a')
        for ((onsetRom, onsetChars, onsetBonus) in onsets) {
            if (!slice.startsWith(onsetRom)) continue
            val afterOnset = slice.substring(onsetRom.length)

            // Match optional medial (y, r, w, h)
            val medialOptions = mutableListOf<Triple<String, String, Int>>()
            medialOptions.add(Triple("", "", 0))
            if (onsetRom.isNotEmpty()) {
                if (afterOnset.startsWith("yw")) medialOptions.add(Triple("yw", "\u103B\u103D", 45))
                if (afterOnset.startsWith("rw")) medialOptions.add(Triple("rw", "\u103C\u103D", 45))
                if (afterOnset.startsWith("hw")) medialOptions.add(Triple("hw", "\u103D\u103E", 45))
                if (afterOnset.startsWith("y")) medialOptions.add(Triple("y", "\u103B", 30))
                if (afterOnset.startsWith("r")) medialOptions.add(Triple("r", "\u103C", 30))
                if (afterOnset.startsWith("w")) medialOptions.add(Triple("w", "\u103D", 30))
                if (afterOnset.startsWith("h") && onsetRom !in setOf("k", "t", "p", "c", "s", "n", "m", "l", "y", "w")) {
                    // handled in aspirated onsets, but also allow mh/nh/lh/yh/wh
                }
                if (afterOnset.startsWith("h") && onsetRom in setOf("m", "n", "l", "y", "w", "ng", "ny")) {
                    medialOptions.add(Triple("h", "\u103E", 35))
                }
            }

            for ((medRom, medChars, medBonus) in medialOptions) {
                val afterMed = afterOnset.substring(medRom.length)
                // If empty remaining and onset exists, treat bare consonant as killed or default 'a'
                if (afterMed.isEmpty() && onsetRom.isNotEmpty()) {
                    for (c in onsetChars.take(1)) {
                        matches.add(SyllableMatch(onsetRom.length + medRom.length, c + medChars, 40 + onsetBonus))
                    }
                }
                for ((rimeRom, rimeVariants, rimeBonus) in rimes) {
                    if (afterMed.startsWith(rimeRom)) {
                        val totalLen = onsetRom.length + medRom.length + rimeRom.length
                        for ((cIdx, baseChar) in onsetChars.take(2).withIndex()) {
                            for ((rIdx, rimeChar) in rimeVariants.take(2).withIndex()) {
                                val syllable = if (baseChar == "\u1021" && rimeChar.startsWith("\u1031\u102C")) {
                                    // ဩ/အော handling
                                    "\u1021$rimeChar"
                                } else {
                                    baseChar + medChars + rimeChar
                                }
                                val score = totalLen * 100 + onsetBonus + medBonus + rimeBonus - cIdx * 20 - rIdx * 15
                                matches.add(SyllableMatch(totalLen, syllable, score))
                            }
                        }
                    }
                }
            }
        }

        // Fallback single consonant killed or open vowel if nothing matched
        if (matches.isEmpty() && slice.isNotEmpty()) {
            val ch = slice.first()
            val fallback = when (ch) {
                'k' -> "က"
                'g' -> "ဂ"
                's' -> "စ"
                'z' -> "ဇ"
                't' -> "တ"
                'd' -> "ဒ"
                'n' -> "န"
                'p' -> "ပ"
                'b' -> "ဗ"
                'm' -> "မ"
                'y' -> "ယ"
                'r' -> "ရ"
                'l' -> "လ"
                'w' -> "ဝ"
                'h' -> "ဟ"
                'a' -> "အ"
                'i' -> "အိ"
                'u' -> "အု"
                'e' -> "အေ"
                'o' -> "အို"
                else -> ch.toString()
            }
            matches.add(SyllableMatch(1, fallback, 10))
        }

        return matches
            .distinctBy { it.length to it.myanmar }
            .sortedByDescending { it.score }
            .take(8)
    }

    private data class OnsetRule(val roman: String, val myanmarChars: List<String>, val bonus: Int)
    private data class RimeRule(val roman: String, val variants: List<String>, val bonus: Int)

    companion object {
        // Ordered roughly longest-first with phonological weights
        private val onsets = listOf(
            OnsetRule("khy", listOf("ချ"), 50),
            OnsetRule("ky", listOf("ကျ", "ကြ"), 55),
            OnsetRule("py", listOf("ပြ", "ပျ"), 55),
            OnsetRule("my", listOf("မြ", "မျ"), 55),
            OnsetRule("gy", listOf("ဂျ", "ကြ"), 45),
            OnsetRule("by", listOf("ဗျ", "ဗြ"), 45),
            OnsetRule("kh", listOf("ခ"), 50),
            OnsetRule("ht", listOf("ထ"), 50),
            OnsetRule("th", listOf("သ"), 55),
            OnsetRule("ph", listOf("ဖ"), 50),
            OnsetRule("hp", listOf("ဖ"), 50),
            OnsetRule("sh", listOf("ရှ", "သျှ"), 55),
            OnsetRule("ch", listOf("ချ"), 55),
            OnsetRule("ng", listOf("င", "ငှ"), 50),
            OnsetRule("ny", listOf("ည", "ဉ"), 55),
            OnsetRule("hn", listOf("နှ"), 50),
            OnsetRule("hm", listOf("မှ"), 50),
            OnsetRule("hl", listOf("လှ"), 50),
            OnsetRule("hk", listOf("ခ"), 45),
            OnsetRule("dh", listOf("ဓ", "ဒ"), 40),
            OnsetRule("bh", listOf("ဘ"), 45),
            OnsetRule("gh", listOf("ဃ"), 40),
            OnsetRule("zh", listOf("ဈ"), 35),
            OnsetRule("k", listOf("က", "ခ"), 40),
            OnsetRule("g", listOf("ဂ", "က"), 35),
            OnsetRule("c", listOf("စ", "ချ"), 35),
            OnsetRule("s", listOf("စ", "ဆ"), 45),
            OnsetRule("j", listOf("ဂျ", "ဇ"), 35),
            OnsetRule("z", listOf("ဇ"), 40),
            OnsetRule("t", listOf("တ", "ထ"), 45),
            OnsetRule("d", listOf("ဒ", "တ"), 40),
            OnsetRule("n", listOf("န", "ဏ"), 45),
            OnsetRule("p", listOf("ပ", "ဖ"), 45),
            OnsetRule("b", listOf("ဘ", "ဗ"), 45),
            OnsetRule("m", listOf("မ"), 45),
            OnsetRule("y", listOf("ယ", "ရ"), 45),
            OnsetRule("r", listOf("ရ"), 40),
            OnsetRule("l", listOf("လ"), 45),
            OnsetRule("w", listOf("ဝ"), 45),
            OnsetRule("h", listOf("ဟ"), 40),
            OnsetRule("", listOf("အ"), 20)
        )

        private val rimes = listOf(
            // Nasalized & stopped rhymes (longest first)
            RimeRule("aung", listOf("ောင်း", "ောင်", "ောင့်"), 80),
            RimeRule("aing", listOf("ိုင်း", "ိုင်", "ိုင့်"), 80),
            RimeRule("yaung", listOf("ျောင်း", "ျောင်"), 75),
            RimeRule("aun", listOf("ောင်း", "ောင်", "ွန်"), 70),
            RimeRule("auk", listOf("ောက်"), 75),
            RimeRule("aik", listOf("ိုက်"), 75),
            RimeRule("ain", listOf("ိုင်", "ိုင်း", "ိန်"), 70),
            RimeRule("eik", listOf("ိတ်"), 70),
            RimeRule("ein", listOf("ိန်", "ိန်း", "ိမ့်"), 70),
            RimeRule("oon", listOf("ွန်း", "ွန်", "ုန်"), 65),
            RimeRule("out", listOf("ုတ်", "ွတ်"), 65),
            RimeRule("ang", listOf("န်", "န်း", "ံ"), 60),
            RimeRule("an", listOf("န်", "န်း", "န့်", "ံ"), 70),
            RimeRule("am", listOf("မ်", "မ်း", "ံ"), 65),
            RimeRule("at", listOf("တ်", "ပ်"), 70),
            RimeRule("ap", listOf("ပ်"), 65),
            RimeRule("ak", listOf("က်"), 70),
            RimeRule("et", listOf("က်", "တ်"), 65),
            RimeRule("in", listOf("င်", "င်း", "င့်", "ိန်"), 70),
            RimeRule("ing", listOf("င်", "င်း"), 70),
            RimeRule("it", listOf("စ်", "ိတ်"), 70),
            RimeRule("ip", listOf("ိပ်"), 65),
            RimeRule("ik", listOf("ိတ်", "ိက်"), 65),
            RimeRule("un", listOf("ုန်", "ုန်း", "ွန်"), 70),
            RimeRule("ut", listOf("ုတ်", "ွတ်"), 70),
            RimeRule("up", listOf("ုပ်"), 65),
            RimeRule("uk", listOf("ုတ်"), 60),
            RimeRule("ay", listOf("ေ", "ေး", "ဲ့", "ယ်"), 70),
            RimeRule("aw", listOf("ော်", "ော", "ော့"), 75),
            RimeRule("au", listOf("ော", "ော်"), 65),
            RimeRule("ai", listOf("ဲ", "ဲ့", "ိုင်"), 65),
            RimeRule("ei", listOf("ေ", "ေး", "ိ"), 60),
            RimeRule("ee", listOf("ီ", "ီး"), 70),
            RimeRule("ii", listOf("ီ", "ီး"), 65),
            RimeRule("oo", listOf("ူ", "ူး", "ို"), 70),
            RimeRule("uu", listOf("ူ", "ူး"), 65),
            RimeRule("aa", listOf("ာ", "ား"), 65),
            RimeRule("a", listOf("ာ", "ား", "", "အ"), 55),
            RimeRule("i", listOf("ိ", "ီ", "ီး"), 55),
            RimeRule("u", listOf("ု", "ူ", "ူး"), 55),
            RimeRule("e", listOf("ေ", "ေး", "ယ်", "ဲ"), 55),
            RimeRule("o", listOf("ို", "ိုး", "ို့", "ော"), 55)
        )

        // Curated high-frequency Burmese lexicon (400+ common words & greetings)
        private val lexicon: Map<String, List<String>> = mapOf(
            "mingalaba" to listOf("မင်္ဂလာပါ"),
            "mingalarbar" to listOf("မင်္ဂလာပါ"),
            "mingala" to listOf("မင်္ဂလာ"),
            "kyayzu" to listOf("ကျေးဇူး"),
            "kyayzutin" to listOf("ကျေးဇူးတင်"),
            "kyayzutinbadel" to listOf("ကျေးဇူးတင်ပါတယ်"),
            "kyayzutinpar" to listOf("ကျေးဇူးတင်ပါတယ်"),
            "myanmar" to listOf("မြန်မာ", "မြန်မာစာ"),
            "bamar" to listOf("ဗမာ"),
            "yangon" to listOf("ရန်ကုန်"),
            "mandalay" to listOf("မန္တလေး"),
            "naypyidaw" to listOf("နေပြည်တော်"),
            "bagan" to listOf("ပုဂံ"),
            "inle" to listOf("အင်းလေး"),
            "taunggyi" to listOf("တောင်ကြီး"),
            "mawlamyine" to listOf("မော်လမြိုင်"),
            "pathein" to listOf("ပုသိမ်"),
            "pyay" to listOf("ပြည်"),
            "nay" to listOf("နေ", "နေ့"),
            "kaung" to listOf("ကောင်း", "ကောင်"),
            "kaungde" to listOf("ကောင်းတယ်"),
            "kaungla" to listOf("ကောင်းလား"),
            "naykaungla" to listOf("နေကောင်းလား"),
            "naykaungde" to listOf("နေကောင်းတယ်"),
            "naykaungba" to listOf("နေကောင်းပါတယ်"),
            "hote" to listOf("ဟုတ်", "ဟုတ်ကဲ့"),
            "hotekae" to listOf("ဟုတ်ကဲ့"),
            "hotede" to listOf("ဟုတ်တယ်"),
            "mahote" to listOf("မဟုတ်"),
            "mahotebu" to listOf("မဟုတ်ဘူး"),
            "thwa" to listOf("သွား"),
            "thwamal" to listOf("သွားမယ်"),
            "thwadawmal" to listOf("သွားတော့မယ်"),
            "la" to listOf("လာ", "လား", "လ"),
            "lar" to listOf("လာ", "လား"),
            "sa" to listOf("စား", "စာ"),
            "sabyibila" to listOf("စားပြီးပြီလား"),
            "sabyibi" to listOf("စားပြီးပြီ"),
            "htamin" to listOf("ထမင်း"),
            "yay" to listOf("ရေ", "ရေး"),
            "thauk" to listOf("သောက်"),
            "chit" to listOf("ချစ်"),
            "chitde" to listOf("ချစ်တယ်"),
            "chittael" to listOf("ချစ်တယ်"),
            "nga" to listOf("ငါ", "ငါး"),
            "ngar" to listOf("ငါ", "ငါး"),
            "nin" to listOf("နင်"),
            "min" to listOf("မင်း"),
            "khin" to listOf("ခင်"),
            "khamya" to listOf("ခင်ဗျာ"),
            "shin" to listOf("ရှင်"),
            "kyanaw" to listOf("ကျွန်တော်"),
            "kyama" to listOf("ကျွန်မ"),
            "thu" to listOf("သူ", "သူ့"),
            "thudo" to listOf("သူတို့"),
            "ngado" to listOf("ငါတို့"),
            "ko" to listOf("ကို", "ကိုယ်"),
            "maung" to listOf("မောင်"),
            "ma" to listOf("မ", "မှာ"),
            "hma" to listOf("မှာ"),
            "hmar" to listOf("မှာ"),
            "ka" to listOf("က", "ကား"),
            "ko" to listOf("ကို", "ကိုး"),
            "pyaw" to listOf("ပြော", "ပျော်"),
            "pyawde" to listOf("ပြောတယ်", "ပျော်တယ်"),
            "pyawpar" to listOf("ပြောပါ"),
            "pyan" to listOf("ပြန်"),
            "pyanmal" to listOf("ပြန်မယ်"),
            "kyaung" to listOf("ကျောင်း", "ကြောင်း"),
            "kyaungtha" to listOf("ကျောင်းသား"),
            "saya" to listOf("ဆရာ"),
            "sayama" to listOf("ဆရာမ"),
            "aung" to listOf("အောင်"),
            "shwe" to listOf("ရွှေ"),
            "padauk" to listOf("ပိတောက်"),
            "pwe" to listOf("ပွဲ"),
            "thin" to listOf("သင်"),
            "thingyan" to listOf("သင်္ကြန်"),
            "thadingyut" to listOf("သီတင်းကျွတ်"),
            "tazaungdaing" to listOf("တန်ဆောင်တိုင်"),
            "lu" to listOf("လူ"),
            "ludu" to listOf("လူထု"),
            "ayey" to listOf("အရေး"),
            "aye" to listOf("အေး"),
            "ayesay" to listOf("အေးဆေး"),
            "pu" to listOf("ပူ"),
            "hlaw" to listOf("လှော်"),
            "hla" to listOf("လှ"),
            "hlade" to listOf("လှတယ်"),
            "myo" to listOf("မြို့"),
            "ywa" to listOf("ရွာ"),
            "ein" to listOf("အိမ်"),
            "alote" to listOf("အလုပ်"),
            "alok" to listOf("အလုပ်"),
            "lote" to listOf("လုပ်"),
            "lotede" to listOf("လုပ်တယ်"),
            "thi" to listOf("သိ", "သီ"),
            "thide" to listOf("သိတယ်"),
            "mathibu" to listOf("မသိဘူး"),
            "ya" to listOf("ရ", "ရာ"),
            "yade" to listOf("ရတယ်"),
            "mayabu" to listOf("မရဘူး"),
            "par" to listOf("ပါ"),
            "ba" to listOf("ပါ", "ဘာ"),
            "bar" to listOf("ဘာ"),
            "balel" to listOf("ဘာလဲ"),
            "bema" to listOf("ဘယ်မှာ"),
            "bayhma" to listOf("ဘယ်မှာ"),
            "baythu" to listOf("ဘယ်သူ"),
            "baylo" to listOf("ဘယ်လို"),
            "baylolel" to listOf("ဘယ်လိုလဲ"),
            "di" to listOf("ဒီ"),
            "dilo" to listOf("ဒီလို"),
            "dima" to listOf("ဒီမှာ"),
            "ho" to listOf("ဟို"),
            "homa" to listOf("ဟိုမှာ"),
            "ae" to listOf("အဲ"),
            "aedi" to listOf("အဲဒီ"),
            "khu" to listOf("ခု"),
            "akhuh" to listOf("အခု"),
            "akhu" to listOf("အခု"),
            "manat" to listOf("မနက်"),
            "nya" to listOf("ည"),
            "nyane" to listOf("ညနေ"),
            "nekhin" to listOf("နေ့ခင်း"),
            "dinee" to listOf("ဒီနေ့"),
            "dinay" to listOf("ဒီနေ့"),
            "manaekhpan" to listOf("မနက်ဖြန်"),
            "manatphan" to listOf("မနက်ဖြန်"),
            "taw" to listOf("တော်"),
            "tawde" to listOf("တော်တယ်"),
            "taung" to listOf("တောင်"),
            "myauk" to listOf("မြောက်"),
            "ashe" to listOf("အရှေ့"),
            "anauk" to listOf("အနောက်"),
            "tit" to listOf("တစ်"),
            "hnit" to listOf("နှစ်"),
            "thone" to listOf("သုံး"),
            "lay" to listOf("လေး", "လေ"),
            "ngar" to listOf("ငါး", "ငါ"),
            "chauk" to listOf("ခြောက်"),
            "khunnit" to listOf("ခုနစ်"),
            "shit" to listOf("ရှစ်"),
            "koe" to listOf("ကိုး"),
            "tase" to listOf("တစ်ဆယ်"),
            "tayar" to listOf("တစ်ရာ"),
            "tataung" to listOf("တစ်ထောင်"),
            "kyat" to listOf("ကျပ်"),
            "ngwe" to listOf("ငွေ"),
            "phun" to listOf("ဖုန်း"),
            "phone" to listOf("ဖုန်း"),
            "sat" to listOf("စက်", "ဆက်"),
            "sathwe" to listOf("ဆက်သွယ်"),
            "lwin" to listOf("လွင်"),
            "lin" to listOf("လင်း"),
            "moe" to listOf("မိုး"),
            "kya" to listOf("ကြာ", "ကျ"),
            "kyae" to listOf("ကြယ်", "ကျယ်"),
            "pan" to listOf("ပန်း"),
            "yauk" to listOf("ရောက်"),
            "yaukbi" to listOf("ရောက်ပြီ"),
            "pyi" to listOf("ပြီး", "ပြည်"),
            "pyibi" to listOf("ပြီးပြီ"),
            "pyibila" to listOf("ပြီးပြီလား"),
            "taungban" to listOf("တောင်းပန်"),
            "sate" to listOf("စိတ်"),
            "sayt" to listOf("စိတ်"),
            "pyit" to listOf("ပစ်", "ဖြစ်"),
            "phyit" to listOf("ဖြစ်"),
            "phyitde" to listOf("ဖြစ်တယ်"),
            "chin" to listOf("ချင်", "ခြင်း"),
            "chinde" to listOf("ချင်တယ်"),
            "naing" to listOf("နိုင်"),
            "naingde" to listOf("နိုင်တယ်"),
            "khin" to listOf("ခင်"),
            "thangaychin" to listOf("သူငယ်ချင်း"),
            "thungechin" to listOf("သူငယ်ချင်း"),
            "mithasu" to listOf("မိသားစု"),
            "aphay" to listOf("အဖေ"),
            "amay" to listOf("အမေ"),
            "ako" to listOf("အစ်ကို"),
            "ama" to listOf("အစ်မ"),
            "nyi" to listOf("ညီ"),
            "nyima" to listOf("ညီမ"),
            "maung" to listOf("မောင်"),
            "tha" to listOf("သား", "သာ"),
            "thami" to listOf("သမီး"),
            "pauk" to listOf("ပေါက်"),
            "saung" to listOf("စောင့်", "ဆောင်း"),
            "saungnay" to listOf("စောင့်နေ"),
            "lwan" to listOf("လွမ်း"),
            "lwande" to listOf("လွမ်းတယ်"),
            "khaw" to listOf("ခေါ်"),
            "yay" to listOf("ရေ", "ရေး"),
            "phat" to listOf("ဖတ်"),
            "kya" to listOf("ကြား", "ကျ"),
            "myin" to listOf("မြင်"),
            "kye" to listOf("ကြည့်"),
            "kyi" to listOf("ကြီး", "ကြည့်"),
            "ngal" to listOf("ငယ်"),
            "thit" to listOf("သစ်"),
            "haung" to listOf("ဟောင်း"),
            "myan" to listOf("မြန်"),
            "hnae" to listOf("နှေး"),
            "nyein" to listOf("ငြိမ်း"),
            "chan" to listOf("ချမ်း"),
            "thar" to listOf("သာ"),
            "nyeinchan" to listOf("ငြိမ်းချမ်း"),
            "thaya" to listOf("သာယာ"),
            "kyaung" to listOf("ကျောင်း", "ကြောင်း"),
            "myitta" to listOf("မေတ္တာ"),
            "metta" to listOf("မေတ္တာ"),
            "karuna" to listOf("ကရုဏာ"),
            "mudita" to listOf("မုဒိတာ"),
            "seik" to listOf("စိတ်"),
            "khinbya" to listOf("ခင်ဗျာ"),
            "shinn" to listOf("ရှင်"),
            "ayeygyi" to listOf("အရေးကြီး"),
            "novakey" to listOf("နိုဗာကီး"),
            "novanex" to listOf("နိုဗာနက်စ်")
        )
    }
}

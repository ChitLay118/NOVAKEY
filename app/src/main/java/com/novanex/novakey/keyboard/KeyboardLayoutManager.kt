package com.novanex.novakey.keyboard

import com.novanex.novakey.data.models.KeyboardLanguage
import com.novanex.novakey.data.models.KeyboardSettings
import com.novanex.novakey.multilang.DynamicKeyboardBuilder
import com.novanex.novakey.multilang.LanguageSelectorManager

/**
 * Provides NOVAKEY keyboard layouts:
 * - Myanmar Standard Unicode (5-row ergonomic layout with dotted-circle combining marks,
 *   bottom-right sub-hints, top quick-action row, and Virama stacker key)
 * - Myanmar Phonetic (QWERTY with live Burmese conversion candidates)
 * - English US QWERTY (5-row with top quick-action & punctuation keys + sub-hints)
 * - Shan, Mon, and S'gaw Karen locally bundled language packs
 * - Symbols 1 (#12) & Symbols 2 ({}_) with navigation arrows, ESC, TAB, and fractions
 */
object KeyboardLayoutManager {

    fun getRows(
        languageId: String,
        layer: KeyboardLayer,
        shiftState: ShiftState,
        settings: KeyboardSettings
    ): List<List<KeySpec>> {
        return when (layer) {
            KeyboardLayer.NUMPAD -> buildNumpad()
            KeyboardLayer.SYMBOLS_1 -> buildSymbols1(settings)
            KeyboardLayer.SYMBOLS_2 -> buildSymbols2(settings)
            KeyboardLayer.ALPHA -> when (languageId) {
                KeyboardLanguage.MYANMAR_STANDARD.id -> buildMyanmarStandard(settings)
                KeyboardLanguage.MYANMAR_PHONETIC.id -> buildQwerty(settings, isPhonetic = true)
                KeyboardLanguage.SHAN.id -> buildShanLayout(settings)
                KeyboardLanguage.MON.id -> buildMonLayout(settings)
                KeyboardLanguage.KAREN.id -> buildKarenLayout(settings)
                KeyboardLanguage.ENGLISH_US.id -> buildQwerty(settings, isPhonetic = false)
                else -> DynamicKeyboardBuilder.buildAlphaRows(
                    languageId = languageId,
                    settings = settings,
                    topActionIcons = buildTopActionIcons(),
                    bottomRowBuilder = ::buildBottomRow
                ) ?: buildQwerty(settings, isPhonetic = false)
            }
        }
    }

    private fun buildTopActionIcons(): List<KeySpec> = listOf(
        KeySpec(
            id = "qa_themes",
            label = "🔄",
            role = KeyRole.QUICK_PANEL,
            targetPanel = KeyboardPanel.THEMES,
            isDarkKey = true
        ),
        KeySpec(
            id = "qa_emotes",
            label = "✨",
            role = KeyRole.QUICK_PANEL,
            targetPanel = KeyboardPanel.EMOTES,
            isDarkKey = true
        ),
        KeySpec(
            id = "qa_tools",
            label = "⇕",
            role = KeyRole.QUICK_PANEL,
            targetPanel = KeyboardPanel.MORE_TOOLS,
            isDarkKey = true
        ),
        KeySpec(
            id = "qa_emoji",
            label = "☺",
            role = KeyRole.QUICK_PANEL,
            targetPanel = KeyboardPanel.EMOJI,
            isDarkKey = true
        ),
        KeySpec(
            id = "qa_numpad",
            label = "123",
            role = KeyRole.SWITCH_NUMPAD,
            longPressOptions = emptyList(),
            isDarkKey = true
        )
    )

    fun getNumberStripKeys(languageId: String): List<KeySpec> {
        val isMm = LanguageSelectorManager.resolveIsMyanmar(languageId) &&
            !LanguageSelectorManager.resolveIsPhonetic(languageId)
        val digits = if (isMm) {
            listOf("၁", "၂", "၃", "၄", "၅", "၆", "၇", "၈", "၉", "၀")
        } else {
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        }
        val altDigits = if (isMm) {
            listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        } else {
            listOf("၁", "၂", "၃", "၄", "၅", "၆", "၇", "၈", "၉", "၀")
        }
        return digits.mapIndexed { idx, d ->
            KeySpec(
                id = "numstrip_$d",
                label = d,
                commitText = d,
                shiftLabel = d,
                shiftCommitText = d,
                longPressOptions = listOf(altDigits[idx])
            )
        }
    }

    private fun buildMyanmarStandard(settings: KeyboardSettings): List<List<KeySpec>> {
        val rows = mutableListOf<List<KeySpec>>()

        // Row 0: 5 Quick-Action Icons + 5 Myanmar Right Keys (ဏ ရ ဂ ဝ ဟ)
        rows.add(
            buildTopActionIcons() + listOf(
                mk(
                    normalLabel = "ဏ", normalCommit = "ဏ",
                    shiftLabel = "ဩ", shiftCommit = "ဩ",
                    hint = "ဪ", shiftHint = "ဪ",
                    longPress = listOf("ဪ", "ဩ", "ဏ"),
                    isDark = true
                ),
                mk(
                    normalLabel = "ရ", normalCommit = "ရ",
                    shiftLabel = "ဋ္ဌ", shiftCommit = "ဋ္ဌ",
                    longPress = listOf("ဋ္ဌ", "ဌ"),
                    isDark = true
                ),
                mk(
                    normalLabel = "ဂ", normalCommit = "ဂ",
                    shiftLabel = "ဏ္ဍ", shiftCommit = "ဏ္ဍ",
                    longPress = listOf("ဏ္ဍ", "ဍ္ဎ", "ဠ"),
                    isDark = true
                ),
                mk(
                    normalLabel = "ဝ", normalCommit = "ဝ",
                    shiftLabel = "ဋ္ဌ", shiftCommit = "ဋ္ဌ",
                    hint = "ဋ္ဌ",
                    longPress = listOf("ဋ္ဌ", "ဌ"),
                    isDark = true
                ),
                mk(
                    normalLabel = "ဟ", normalCommit = "ဟ",
                    shiftLabel = "ဍ", shiftCommit = "ဍ",
                    hint = "ဍ",
                    longPress = listOf("ဍ", "ဎ", "ဥ"),
                    isDark = true
                )
            )
        )

        // Row 1: ဆ တ န မ အ ပ က င သ စ
        rows.add(
            listOf(
                mk("ဆ", "ဆ", "ဈ", "ဈ", hint = "ဈ", longPress = listOf("ဈ", "၁")),
                mk("တ", "တ", "ဎ", "ဎ", longPress = listOf("ဎ", "ဋ", "၂")),
                mk("န", "န", "က္က", "က္က", longPress = listOf("က္က", "န္တ", "၃")),
                mk("မ", "မ", "၎င်း", "၎င်း", longPress = listOf("၎င်း", "၎", "၄")),
                mk("အ", "အ", "ဤ", "ဤ", longPress = listOf("ဤ", "ဣ", "ဥ", "ဦ", "ဧ", "၅")),
                mk("ပ", "ပ", "၌", "၌", longPress = listOf("၌", "ပ္ပ", "၆")),
                mk("က", "က", "ဿ", "ဿ", hint = "ဿ", longPress = listOf("ဿ", "က္က", "၇")),
                mk("င", "င", "၍", "၍", longPress = listOf("၍", "င်္", "၈")),
                mk("သ", "သ", "ဥ", "ဥ", hint = "ဥ", longPress = listOf("ဥ", "ဦ", "ဿ", "၉")),
                mk("စ", "စ", "ဧ", "ဧ", longPress = listOf("ဧ", "ဇ", "ဉ", "၀"))
            )
        )

        // Row 2: 9 centered keys with dotted-circle combining mark labels (◌ေ ◌ျ ◌ိ ◌် ◌့ ◌ြ ◌ု ◌ူ ◌း)
        rows.add(
            listOf(
                mk("\u25CC\u1031", "\u1031", "ဗ", "ဗ", hint = "ဗ", longPress = listOf("ဗ", "ဧ")),
                mk("\u25CC\u103B", "\u103B", "\u25CC\u103E", "\u103E", hint = "\u25CC\u103E", longPress = listOf("\u103E", "\u103B\u103D")),
                mk("\u25CC\u102D", "\u102D", "\u25CC\u102E", "\u102E", hint = "\u25CC\u102E", longPress = listOf("\u102E", "\u102D\u102F")),
                mk("\u25CC\u103A", "\u103A", "\u25CC\u103D", "\u103D", hint = "\u25CC\u103D", longPress = listOf("\u103D", "\u1039")),
                mk("\u25CC\u1037", "\u1037", "\u25CC\u1036", "\u1036", hint = "\u25CC\u1036", longPress = listOf("\u1036", "\u1037")),
                mk("\u25CC\u103C", "\u103C", "\u25CC\u1032", "\u1032", hint = "\u25CC\u1032", longPress = listOf("\u1032", "\u103C\u103D")),
                mk("\u25CC\u102F", "\u102F", "ဒ", "ဒ", hint = "ဒ", longPress = listOf("ဒ", "\u102D\u102F")),
                mk("\u25CC\u1030", "\u1030", "ဓ", "ဓ", hint = "ဓ", longPress = listOf("ဓ", "ဦ")),
                mk("\u25CC\u1038", "\u1038", "၏", "၏", longPress = listOf("၏", "၌", "၍"))
            )
        )

        // Row 3: Shift + ဖ ထ ခ လ ဘ ည ◌ာ ယ + Backspace
        rows.add(
            listOf(
                KeySpec("shift", "⇧", role = KeyRole.SHIFT, weight = 1.4f, isDarkKey = true),
                mk("ဖ", "ဖ", "ဇ", "ဇ", hint = "ဇ"),
                mk("ထ", "ထ", "ဌ", "ဌ", hint = "ဌ"),
                mk("ခ", "ခ", "ဃ", "ဃ", hint = "ဃ"),
                mk("လ", "လ", "ဠ", "ဠ", hint = "ဠ"),
                mk("ဘ", "ဘ", "၊", "၊", hint = "၊"),
                mk("ည", "ည", "ဉ", "ဉ", hint = "ဉ"),
                mk("\u25CC\u102C", "\u102C", "\u25CC\u102B", "\u102B", hint = "\u25CC\u102B", longPress = listOf("\u102B", "\u102C\u1038")),
                mk("ယ", "ယ", "။", "။", hint = "။"),
                KeySpec("backspace", "⌫", role = KeyRole.BACKSPACE, weight = 1.4f, isDarkKey = true)
            )
        )

        // Row 4: Bottom row (Globe, Virama Stacker ◌္, #12, ◀ Unicode ▶, ., ↵)
        rows.add(buildBottomRow(isMyanmar = true, settings = settings))
        return rows
    }

    private fun buildQwerty(
        settings: KeyboardSettings,
        isPhonetic: Boolean
    ): List<List<KeySpec>> {
        val rows = mutableListOf<List<KeySpec>>()

        // Row 0: 5 Quick-Action Icons + 5 Punctuation Keys (? @ ' ( )) shifting to (! & " # %)
        rows.add(
            buildTopActionIcons() + listOf(
                KeySpec("en_qmark", "?", "?", "!", "!", longPressOptions = listOf("!", "¿"), hint = "!", shiftHint = "!", isDarkKey = true),
                KeySpec("en_at", "@", "@", "&", "&", longPressOptions = listOf("&", "#"), hint = "&", shiftHint = "&", isDarkKey = true),
                KeySpec("en_apos", "'", "'", "\"", "\"", longPressOptions = listOf("\"", "`"), hint = "\"", shiftHint = "\"", isDarkKey = true),
                KeySpec("en_lparen", "(", "(", "#", "#", longPressOptions = listOf("#", "["), hint = "#", shiftHint = "#", isDarkKey = true),
                KeySpec("en_rparen", ")", ")", "%", "%", longPressOptions = listOf("%", "]"), hint = "%", shiftHint = "%", isDarkKey = true)
            )
        )

        // Row 1: q w e r t y u i o p
        rows.add(
            listOf(
                en("q", "", listOf("1")),
                en("w", "", listOf("2")),
                en("e", "è", listOf("3", "è", "é", "ê", "ë")),
                en("r", "ř", listOf("4", "ř")),
                en("t", "ț", listOf("5", "ț")),
                en("y", "ýÿ", listOf("6", "ý", "ÿ")),
                en("u", "ū", listOf("7", "ū", "ü", "ú", "ù")),
                en("i", "ì", listOf("8", "ì", "í", "î", "ï")),
                en("o", "ö", listOf("9", "ö", "ó", "ò", "ô")),
                en("p", "%π", listOf("0", "%", "π"))
            )
        )

        // Row 2: 9 centered keys a s d f g h j k l
        rows.add(
            listOf(
                en("a", "@", listOf("@", "á", "à", "â", "ä")),
                en("s", "$", listOf("$", "ß")),
                en("d", "đ", listOf("đ", "&")),
                en("f", "^&", listOf("^", "&")),
                en("g", "`°", listOf("`", "°")),
                en("h", "_~", listOf("_", "~")),
                en("j", "\\|", listOf("\\", "|")),
                en("k", "[", listOf("[", "{")),
                en("l", "]", listOf("]", "}"))
            )
        )

        // Row 3: Shift + z x c v b n m + Backspace
        rows.add(
            listOf(
                KeySpec("shift", "⇧", role = KeyRole.SHIFT, weight = 1.45f, isDarkKey = true),
                en("z", "/", listOf("/")),
                en("x", "*", listOf("*")),
                en("c", "-", listOf("-", "ç")),
                en("v", "+", listOf("+")),
                en("b", "=", listOf("=")),
                en("n", "<", listOf("<", "ñ")),
                en("m", ">", listOf(">")),
                KeySpec("backspace", "⌫", role = KeyRole.BACKSPACE, weight = 1.45f, isDarkKey = true)
            )
        )

        // Row 4: Bottom row
        rows.add(buildBottomRow(isMyanmar = isPhonetic, settings = settings))
        return rows
    }

    private fun buildShanLayout(settings: KeyboardSettings): List<List<KeySpec>> {
        val rows = mutableListOf<List<KeySpec>>()
        rows.add(
            buildTopActionIcons() + listOf("ၸ", "ရ", "ၵ", "ဝ", "ႁ").map {
                mk(it, it, it, it, isDark = true)
            }
        )
        rows.add(listOf("ၸ", "တ", "ၼ", "မ", "ဢ", "ပ", "ၵ", "င", "သ", "ၺ").map { mk(it, it, it, it) })
        rows.add(listOf("\u25CC\u1031", "\u25CC\u103B", "\u25CC\u102D", "\u25CC\u103A", "\u25CC\u1083", "\u25CC\u1082", "\u25CC\u103C", "\u25CC\u102F", "\u25CC\u1030").mapIndexed { i, lbl ->
            val raw = listOf("\u1031", "\u103B", "\u102D", "\u103A", "\u1083", "\u1082", "\u103C", "\u102F", "\u1030")[i]
            mk(lbl, raw, lbl, raw)
        })
        rows.add(
            listOf(KeySpec("shift", "⇧", role = KeyRole.SHIFT, weight = 1.4f, isDarkKey = true)) +
                listOf("ၽ", "ထ", "ၶ", "လ", "ဝ", "ယ", "ႁ", "\u1087").map { mk(it, it, it, it) } +
                listOf(KeySpec("backspace", "⌫", role = KeyRole.BACKSPACE, weight = 1.4f, isDarkKey = true))
        )
        rows.add(buildBottomRow(isMyanmar = true, settings = settings))
        return rows
    }

    private fun buildMonLayout(settings: KeyboardSettings): List<List<KeySpec>> {
        val rows = mutableListOf<List<KeySpec>>()
        rows.add(
            buildTopActionIcons() + listOf("ဏ", "ရ", "ဂ", "ဝ", "ဟ").map {
                mk(it, it, it, it, isDark = true)
            }
        )
        rows.add(listOf("ဆ", "တ", "န", "မ", "အ", "ပ", "က", "င", "သ", "စ").map { mk(it, it, it, it) })
        rows.add(listOf("\u25CC\u1031", "\u25CC\u103B", "\u25CC\u102D", "\u25CC\u103A", "\u25CC\u102C", "\u25CC\u1033", "\u25CC\u103C", "\u25CC\u102F", "\u25CC\u1030").mapIndexed { i, lbl ->
            val raw = listOf("\u1031", "\u103B", "\u102D", "\u103A", "\u102C", "\u1033", "\u103C", "\u102F", "\u1030")[i]
            mk(lbl, raw, lbl, raw)
        })
        rows.add(
            listOf(KeySpec("shift", "⇧", role = KeyRole.SHIFT, weight = 1.4f, isDarkKey = true)) +
                listOf("ဖ", "ထ", "ခ", "လ", "ဘ", "ည", "ၚ", "ၜ").map { mk(it, it, it, it) } +
                listOf(KeySpec("backspace", "⌫", role = KeyRole.BACKSPACE, weight = 1.4f, isDarkKey = true))
        )
        rows.add(buildBottomRow(isMyanmar = true, settings = settings))
        return rows
    }

    private fun buildKarenLayout(settings: KeyboardSettings): List<List<KeySpec>> {
        val rows = mutableListOf<List<KeySpec>>()
        rows.add(
            buildTopActionIcons() + listOf("ဏ", "ရ", "ဂ", "ဝ", "ဟ").map {
                mk(it, it, it, it, isDark = true)
            }
        )
        rows.add(listOf("ဆ", "တ", "န", "မ", "အ", "ပ", "က", "င", "သ", "စ").map { mk(it, it, it, it) })
        rows.add(listOf("\u25CC\u1031", "\u25CC\u103B", "\u25CC\u102D", "\u25CC\u103A", "\u25CC\u102B", "\u25CC\u1032", "\u25CC\u103C", "\u25CC\u102F", "\u25CC\u1030").mapIndexed { i, lbl ->
            val raw = listOf("\u1031", "\u103B", "\u102D", "\u103A", "\u102B", "\u1032", "\u103C", "\u102F", "\u1030")[i]
            mk(lbl, raw, lbl, raw)
        })
        rows.add(
            listOf(KeySpec("shift", "⇧", role = KeyRole.SHIFT, weight = 1.4f, isDarkKey = true)) +
                listOf("ဖ", "ထ", "ခ", "လ", "ဘ", "ည", "ၡ", "ဃ").map { mk(it, it, it, it) } +
                listOf(KeySpec("backspace", "⌫", role = KeyRole.BACKSPACE, weight = 1.4f, isDarkKey = true))
        )
        rows.add(buildBottomRow(isMyanmar = true, settings = settings))
        return rows
    }

    /**
     * Dedicated 4-row Numpad Screen matching the user's numeric keypad layout:
     * Row 0: ( {[ | ) }] | 1 | 2 | 3 | 123
     * Row 1: +    | -    | 4 | 5 | 6 | [empty]
     * Row 2: / \  | %    | 7 | 8 | 9 | Backspace
     * Row 3: ...  | *    | 0 | . , | Enter
     */
    private fun buildNumpad(): List<List<KeySpec>> {
        val row0 = listOf(
            KeySpec("num_lparen", "(", "(", longPressOptions = listOf("{", "[", "("), weight = 0.8f, hint = "{["),
            KeySpec("num_rparen", ")", ")", longPressOptions = listOf("}", "]", ")"), weight = 0.8f, hint = "}]"),
            KeySpec("num_1", "1", "1", longPressOptions = listOf("၁"), weight = 1.5f),
            KeySpec("num_2", "2", "2", longPressOptions = listOf("၂", "½", "²"), weight = 1.5f),
            KeySpec("num_3", "3", "3", longPressOptions = listOf("၃", "³", "⅓"), weight = 1.5f),
            KeySpec("num_123_back", "123", role = KeyRole.SWITCH_ALPHA, weight = 1.5f, isDarkKey = false)
        )
        val row1 = listOf(
            KeySpec("num_plus", "+", "+", longPressOptions = listOf("±"), weight = 0.8f),
            KeySpec("num_minus", "-", "-", longPressOptions = listOf("–", "—", "_"), weight = 0.8f),
            KeySpec("num_4", "4", "4", longPressOptions = listOf("၄", "¼", "¾"), weight = 1.5f),
            KeySpec("num_5", "5", "5", longPressOptions = listOf("၅"), weight = 1.5f),
            KeySpec("num_6", "6", "6", longPressOptions = listOf("၆"), weight = 1.5f),
            KeySpec("num_spacer", "", role = KeyRole.SPACER, weight = 1.5f)
        )
        val row2 = listOf(
            KeySpec("num_slash", "/", "/", longPressOptions = listOf("\\", "÷"), weight = 0.8f, hint = "\\"),
            KeySpec("num_percent", "%", "%", longPressOptions = listOf("‰"), weight = 0.8f),
            KeySpec("num_7", "7", "7", longPressOptions = listOf("၇"), weight = 1.5f),
            KeySpec("num_8", "8", "8", longPressOptions = listOf("၈", "⅛", "⅜", "⅞"), weight = 1.5f),
            KeySpec("num_9", "9", "9", longPressOptions = listOf("၉"), weight = 1.5f),
            KeySpec("num_backspace", "⌫", role = KeyRole.BACKSPACE, weight = 1.5f, isDarkKey = true)
        )
        val row3 = listOf(
            KeySpec(
                id = "num_ellipsis",
                label = "...",
                commitText = "...",
                longPressOptions = listOf("...", "=", " ", "Ks"),
                role = KeyRole.SWITCH_SYMBOLS,
                weight = 1.6f,
                isDarkKey = true
            ),
            KeySpec("num_star", "*", "*", longPressOptions = listOf("×", "•"), weight = 1.5f),
            KeySpec("num_0", "0", "0", longPressOptions = listOf("၀", "°", "+"), weight = 1.5f),
            KeySpec("num_dot", ".", ".", longPressOptions = listOf(",", ":", ";", "။", "၊"), weight = 1.5f, hint = ","),
            KeySpec("num_enter", "↵", role = KeyRole.ENTER, weight = 1.5f, isDarkKey = true)
        )
        return listOf(row0, row1, row2, row3)
    }

    /**
     * Symbols Page 1 (#12) matching screenshot layout.
     */
    private fun buildSymbols1(settings: KeyboardSettings): List<List<KeySpec>> {
        val mmDigits = listOf("၁", "၂", "၃", "၄", "၅", "၆", "၇", "၈", "၉", "၀")
        val row0 = listOf(
            sym("1", listOf("၁")),
            sym("2", listOf("½", "²", "၂"), hint = "½²"),
            sym("3", listOf("³", "⅓", "၃")),
            sym("4", listOf("¼", "¾", "၄"), hint = "¼¾"),
            sym("5", listOf("၅")),
            sym("6", listOf("၆")),
            sym("7", listOf("၇")),
            sym("8", listOf("⅛", "⅜", "⅞", "၈"), hint = "⅛⅜⅞"),
            sym("9", listOf("၉")),
            sym("0", listOf("°", "∅", "၀"), hint = "°")
        )
        val row1 = listOf(
            sym("!"),
            sym("@"),
            sym("#"),
            sym("$", listOf("Ks", "ကျပ်", "€", "£", "¥")),
            sym("%", listOf("‰"), hint = "‰"),
            sym("^"),
            sym("&"),
            sym("*"),
            sym("("),
            sym(")")
        )
        val row2 = listOf(
            KeySpec("sym_ellipsis", "...", "...", isDarkKey = true),
            sym("\"", listOf("'", ",", "”"), hint = "‘,’"),
            sym(".", listOf(",", "။", "၊"), hint = ","),
            sym(":", listOf(";"), hint = ";"),
            sym("?", listOf("¿")),
            sym("/"),
            sym("-", listOf("–", "—"), hint = "–—"),
            sym("="),
            sym("+"),
            KeySpec("backspace", "⌫", role = KeyRole.BACKSPACE, isDarkKey = true)
        )
        val row3 = listOf(
            KeySpec("lang_switch", "🌐", role = KeyRole.SWITCH_LANGUAGE, weight = 1.25f, isDarkKey = true),
            KeySpec("sym2_toggle", "{}_", role = KeyRole.SWITCH_SYMBOLS_2, weight = 1.0f, isDarkKey = true),
            KeySpec("sym_clip", "📋", role = KeyRole.QUICK_PANEL, targetPanel = KeyboardPanel.CLIPBOARD, weight = 0.95f, isDarkKey = true),
            KeySpec("space_sym1", "#12", commitText = " ", role = KeyRole.SPACE, weight = 3.9f),
            KeySpec("period_sym1", ".", ".", longPressOptions = listOf(".", ",", "၊", "။", "!", "?"), role = KeyRole.PERIOD, weight = 1.0f, isDarkKey = true),
            KeySpec("enter_sym1", "↵", role = KeyRole.ENTER, weight = 1.45f, isDarkKey = true)
        )
        // Unused variable suppression for mmDigits check
        mmDigits.size
        return listOf(row0, row1, row2, row3)
    }

    /**
     * Symbols Page 2 ({}_) matching screenshot layout with ESC, TAB, Heart, Copyright, Registered, and Arrows.
     */
    private fun buildSymbols2(settings: KeyboardSettings): List<List<KeySpec>> {
        val row0 = listOf(
            KeySpec("s2_esc", "ESC", role = KeyRole.ESCAPE, isDarkKey = true),
            sym("~"),
            sym("±"),
            sym("×"),
            sym("÷", listOf("√"), hint = "√"),
            sym("["),
            sym("]"),
            sym("{"),
            sym("}"),
            sym("|")
        )
        val row1 = listOf(
            KeySpec("s2_tab", "⇥", role = KeyRole.TAB, isDarkKey = true),
            sym("¡"),
            sym("¿"),
            sym("❤️"),
            sym("©"),
            sym("®", listOf("™"), hint = "™"),
            KeySpec("s2_left", "‹", role = KeyRole.ARROW_LEFT, isDarkKey = true),
            KeySpec("s2_up", "⌃", role = KeyRole.ARROW_UP, isDarkKey = true),
            KeySpec("s2_down", "⌄", role = KeyRole.ARROW_DOWN, isDarkKey = true),
            KeySpec("s2_right", "›", role = KeyRole.ARROW_RIGHT, isDarkKey = true)
        )
        val row2 = listOf(
            KeySpec("s2_ellip", "...", "...", weight = 1.35f, isDarkKey = true),
            sym("`"),
            sym("°"),
            sym("•"),
            sym("\\"),
            sym("_"),
            sym("<"),
            sym(">"),
            KeySpec("backspace", "⌫", role = KeyRole.BACKSPACE, weight = 1.35f, isDarkKey = true)
        )
        val row3 = listOf(
            KeySpec("lang_switch", "🌐", role = KeyRole.SWITCH_LANGUAGE, weight = 1.25f, isDarkKey = true),
            KeySpec("sym1_back", "123", role = KeyRole.SWITCH_SYMBOLS_2, weight = 1.0f, isDarkKey = true),
            KeySpec("s2_emoji", "☺", role = KeyRole.EMOJI, weight = 0.95f, isDarkKey = true),
            KeySpec("space_sym2", "{}_", commitText = " ", role = KeyRole.SPACE, weight = 3.9f),
            KeySpec("period_sym2", ".", ".", longPressOptions = listOf(".", ",", "၊", "။"), role = KeyRole.PERIOD, weight = 1.0f, isDarkKey = true),
            KeySpec("enter_sym2", "↵", role = KeyRole.ENTER, weight = 1.45f, isDarkKey = true)
        )
        return listOf(row0, row1, row2, row3)
    }

    private fun buildBottomRow(
        isMyanmar: Boolean,
        settings: KeyboardSettings
    ): List<KeySpec> {
        val list = mutableListOf<KeySpec>()
        if (settings.showLanguageSwitchKey) {
            list.add(
                KeySpec(
                    id = "lang_switch",
                    label = "🌐",
                    role = KeyRole.SWITCH_LANGUAGE,
                    weight = 1.2f,
                    isDarkKey = true
                )
            )
        }
        if (isMyanmar && LanguageSelectorManager.resolveSupportsVirama(settings.activeLanguageId)) {
            list.add(
                KeySpec(
                    id = "virama_stack",
                    label = "\u25CC+",
                    commitText = "\u1039",
                    shiftLabel = "\u25CC\u1039",
                    shiftCommitText = "\u1039",
                    longPressOptions = listOf("\u1039", "င်္", "၊", "။"),
                    weight = 0.95f,
                    isDarkKey = true
                )
            )
        } else {
            list.add(
                KeySpec(
                    id = "sym_toggle",
                    label = "#12",
                    role = KeyRole.SWITCH_SYMBOLS,
                    weight = 0.95f,
                    isDarkKey = true
                )
            )
        }
        if (settings.showEmojiKey) {
            list.add(
                KeySpec(
                    id = "emoji_key",
                    label = "☺",
                    role = KeyRole.EMOJI,
                    weight = 0.95f,
                    isDarkKey = true
                )
            )
        }

        val badge = LanguageSelectorManager.resolveSpacebarLabel(settings.activeLanguageId)

        list.add(
            KeySpec(
                id = "space_key",
                label = badge,
                commitText = " ",
                role = KeyRole.SPACE,
                weight = 3.9f
            )
        )

        list.add(
            KeySpec(
                id = "period_key",
                label = ".",
                commitText = ".",
                shiftLabel = "။",
                shiftCommitText = "။",
                longPressOptions = if (isMyanmar) listOf("။", "၊", ".", ",", "!", "?", "…") else listOf(".", ",", "!", "?", "…", "။", "၊"),
                role = KeyRole.PERIOD,
                weight = 0.95f,
                isDarkKey = true
            )
        )
        list.add(
            KeySpec(
                id = "enter_key",
                label = "↵",
                role = KeyRole.ENTER,
                weight = 1.4f,
                isDarkKey = true
            )
        )
        return list
    }

    private fun mk(
        normalLabel: String,
        normalCommit: String,
        shiftLabel: String,
        shiftCommit: String,
        longPress: List<String> = emptyList(),
        hint: String = "",
        shiftHint: String = hint,
        isDark: Boolean = false
    ): KeySpec = KeySpec(
        id = "mk_${normalCommit}_$shiftCommit",
        label = normalLabel,
        commitText = normalCommit,
        shiftLabel = shiftLabel,
        shiftCommitText = shiftCommit,
        longPressOptions = longPress.ifEmpty { if (shiftCommit != normalCommit) listOf(shiftCommit) else emptyList() },
        hint = hint,
        shiftHint = shiftHint,
        isDarkKey = isDark
    )

    private fun en(
        lower: String,
        hint: String,
        longPress: List<String>
    ): KeySpec = KeySpec(
        id = "en_$lower",
        label = lower,
        commitText = lower,
        shiftLabel = lower.uppercase(),
        shiftCommitText = lower.uppercase(),
        longPressOptions = longPress,
        hint = hint,
        shiftHint = hint.uppercase()
    )

    private fun sym(
        ch: String,
        longPress: List<String> = emptyList(),
        hint: String = ""
    ): KeySpec = KeySpec(
        id = "sym_$ch",
        label = ch,
        commitText = ch,
        shiftLabel = ch,
        shiftCommitText = ch,
        longPressOptions = longPress,
        hint = hint
    )
}

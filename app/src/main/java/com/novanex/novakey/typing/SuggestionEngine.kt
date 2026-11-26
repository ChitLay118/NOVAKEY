package com.novanex.novakey.typing

import com.novanex.novakey.data.local.PersonalWordDao
import com.novanex.novakey.data.local.PersonalWordEntity
import kotlinx.coroutines.flow.Flow

/**
 * Offline Smart Typing & Suggestion Engine.
 * Provides:
 * - Prefix word completion (English & Myanmar)
 * - Next-word prediction (English & Myanmar)
 * - User-defined text shortcuts & text replacement
 * - Personal dictionary learning (strictly bypassed in password/sensitive fields)
 * - Undo/Redo edit snapshot history
 */
class SuggestionEngine(private val personalWordDao: PersonalWordDao) {

    val personalWordsFlow: Flow<List<PersonalWordEntity>> = personalWordDao.observeAll()

    @Volatile
    private var cachedPersonalWords: List<PersonalWordEntity> = emptyList()

    private val undoStack = ArrayDeque<String>(25)
    private val redoStack = ArrayDeque<String>(25)

    fun updateCachedPersonalWords(words: List<PersonalWordEntity>) {
        cachedPersonalWords = words
    }

    fun getWordCompletions(
        prefix: String,
        isMyanmar: Boolean,
        allowPersonal: Boolean,
        limit: Int = 5
    ): List<String> {
        if (prefix.isBlank()) return emptyList()
        val results = linkedSetOf<String>()
        val lower = prefix.lowercase()

        // 1. User text-replacement shortcuts first (if enabled)
        if (allowPersonal) {
            cachedPersonalWords
                .filter { it.isUserShortcut && it.shortcut.equals(lower, ignoreCase = true) }
                .forEach { results.add(it.word) }

            cachedPersonalWords
                .filter { !it.isUserShortcut && it.word.startsWith(prefix, ignoreCase = !isMyanmar) }
                .sortedByDescending { it.frequency }
                .take(3)
                .forEach { results.add(it.word) }
        }

        // 2. Built-in offline vocabulary
        if (isMyanmar) {
            myanmarCommonWords
                .filter { it.startsWith(prefix) && it != prefix }
                .take(limit)
                .forEach { results.add(it) }
        } else {
            englishCommonWords
                .filter { it.startsWith(lower) && it != lower }
                .take(limit)
                .forEach { word ->
                    val cased = if (prefix.firstOrNull()?.isUpperCase() == true) {
                        word.replaceFirstChar { it.uppercaseChar() }
                    } else {
                        word
                    }
                    results.add(cased)
                }
        }

        return results.take(limit)
    }

    fun getNextWordPredictions(lastWord: String, isMyanmar: Boolean): List<String> {
        val clean = lastWord.trim().lowercase()
        if (clean.isEmpty()) {
            return if (isMyanmar) {
                listOf("မင်္ဂလာပါ", "ကျေးဇူး", "ဟုတ်ကဲ့", "နေကောင်းလား")
            } else {
                listOf("Hello", "Thanks", "Okay", "Please")
            }
        }
        return if (isMyanmar) {
            myanmarNextWords[lastWord.trim()] ?: listOf("ပါ", "တယ်", "လား", "မယ်", "ဘူး")
        } else {
            englishNextWords[clean] ?: listOf("the", "to", "and", "is", "for")
        }
    }

    fun resolveShortcut(token: String, allowPersonal: Boolean): String? {
        if (!allowPersonal || token.isBlank()) return null
        return cachedPersonalWords
            .firstOrNull { it.isUserShortcut && it.shortcut.equals(token, ignoreCase = true) }
            ?.word
    }

    fun autoCorrectWord(word: String): String? {
        val lower = word.lowercase()
        val fixed = englishAutoCorrections[lower] ?: return null
        return if (word.firstOrNull()?.isUpperCase() == true) {
            fixed.replaceFirstChar { it.uppercaseChar() }
        } else {
            fixed
        }
    }

    suspend fun learnWord(word: String, language: String, isSensitiveField: Boolean) {
        if (isSensitiveField) return
        val trimmed = word.trim()
        if (trimmed.length < 2 || trimmed.length > 40) return
        if (trimmed.all { it.isDigit() }) return
        val existing = personalWordDao.findWord(trimmed, language)
        if (existing != null) {
            personalWordDao.update(
                existing.copy(frequency = existing.frequency + 1, updatedAt = System.currentTimeMillis())
            )
        } else {
            personalWordDao.insert(
                PersonalWordEntity(word = trimmed, language = language, frequency = 1)
            )
        }
    }

    suspend fun addShortcut(shortcut: String, expansion: String, language: String) {
        personalWordDao.insert(
            PersonalWordEntity(
                word = expansion.trim(),
                shortcut = shortcut.trim(),
                language = language,
                isUserShortcut = true,
                frequency = 10
            )
        )
    }

    suspend fun deleteWord(id: Long) = personalWordDao.deleteById(id)

    fun pushUndoSnapshot(text: String) {
        if (undoStack.lastOrNull() == text) return
        if (undoStack.size >= 25) undoStack.removeFirst()
        undoStack.addLast(text)
        redoStack.clear()
    }

    fun popUndo(currentText: String): String? {
        if (undoStack.isEmpty()) return null
        val prev = undoStack.removeLast()
        if (redoStack.size >= 25) redoStack.removeFirst()
        redoStack.addLast(currentText)
        return prev
    }

    fun popRedo(currentText: String): String? {
        if (redoStack.isEmpty()) return null
        val next = redoStack.removeLast()
        if (undoStack.size >= 25) undoStack.removeFirst()
        undoStack.addLast(currentText)
        return next
    }

    companion object {
        private val myanmarCommonWords = listOf(
            "မင်္ဂလာပါ", "ကျေးဇူးတင်ပါတယ်", "ကျေးဇူး", "နေကောင်းလား", "နေကောင်းပါတယ်",
            "ဟုတ်ကဲ့", "မဟုတ်ဘူး", "မြန်မာ", "မြန်မာစာ", "ရန်ကုန်", "မန္တလေး",
            "နေပြည်တော်", "စားပြီးပြီလား", "သွားမယ်", "လာမယ်", "ပြောပါ", "အေးဆေး",
            "ကောင်းတယ်", "ကောင်းလား", "ချစ်တယ်", "လွမ်းတယ်", "အလုပ်", "အိမ်",
            "ကျောင်း", "ဆရာ", "သူငယ်ချင်း", "မိသားစု", "မနက်ဖြန်", "ဒီနေ့",
            "ဘယ်မှာလဲ", "ဘာလုပ်နေလဲ", "ဘယ်လိုလဲ", "ခဏနေပါဦး", "ဂရုစိုက်ပါ",
            "ပျော်ရွှင်ပါစေ", "အောင်မြင်ပါစေ", "ကျန်းမာပါစေ", "သတိရတယ်", "တောင်းပန်ပါတယ်",
            "ခွင့်လွှတ်ပါ", "ဝမ်းသာပါတယ်", "စိတ်ချပါ", "အဆင်ပြေပါစေ"
        )

        private val myanmarNextWords = mapOf(
            "မင်္ဂလာပါ" to listOf("ခင်ဗျာ", "ရှင်", "နေကောင်းလား", "မိတ်ဆွေ"),
            "ကျေးဇူး" to listOf("တင်ပါတယ်", "အများကြီးတင်ပါတယ်", "ပါပဲ"),
            "နေကောင်း" to listOf("လား", "ပါတယ်", "ရဲ့လား"),
            "စားပြီး" to listOf("ပြီလား", "ပြီ"),
            "အဆင်" to listOf("ပြေလား", "ပြေပါတယ်", "ပြေပါစေ"),
            "ဘယ်" to listOf("မှာလဲ", "လိုလဲ", "သူလဲ", "အချိန်"),
            "ဟုတ်" to listOf("ကဲ့", "တယ်", "ပါတယ်"),
            "မဟုတ်" to listOf("ဘူး", "ပါဘူး", "သေးဘူး")
        )

        private val englishCommonWords = listOf(
            "about", "above", "across", "after", "again", "against", "almost", "alone", "along",
            "already", "also", "always", "amazing", "among", "another", "answer", "anything",
            "around", "awesome", "because", "before", "behind", "believe", "below", "between",
            "better", "birthday", "breakfast", "brother", "business", "cannot", "change", "check",
            "coffee", "coming", "complete", "confirm", "continue", "could", "country", "course",
            "create", "custom", "design", "dinner", "doctor", "doing", "download", "during",
            "early", "email", "english", "enjoy", "enough", "every", "everyone", "everything",
            "example", "excited", "family", "father", "feeling", "finally", "finish", "first",
            "follow", "forever", "forget", "forward", "friend", "friends", "future", "getting",
            "going", "good", "great", "happy", "having", "hello", "helping", "home", "hopefully",
            "house", "however", "important", "include", "inside", "instead", "internet", "keyboard",
            "knowing", "language", "later", "learn", "letter", "little", "looking", "lovely",
            "lunch", "making", "maybe", "meaning", "meeting", "message", "minute", "missing",
            "moment", "money", "morning", "mother", "music", "myanmar", "myself", "needed",
            "never", "night", "nothing", "novakey", "number", "office", "often", "okay", "online",
            "other", "outside", "paper", "party", "people", "perfect", "person", "phone", "photo",
            "picture", "place", "please", "point", "possible", "pretty", "problem", "project",
            "promise", "quick", "quiet", "quite", "ready", "really", "reason", "receive", "recent",
            "remember", "reply", "right", "running", "school", "second", "sending", "service",
            "settings", "should", "simple", "since", "sister", "sleep", "small", "smile", "someone",
            "something", "sometimes", "sorry", "sound", "special", "start", "still", "story",
            "study", "success", "sunday", "support", "sure", "system", "taking", "talking",
            "thank", "thanks", "their", "there", "these", "thing", "think", "those", "though",
            "thought", "through", "time", "today", "together", "tomorrow", "tonight", "touch",
            "travel", "trying", "under", "understand", "update", "usually", "video", "waiting",
            "water", "weather", "weekend", "welcome", "where", "which", "while", "without",
            "wonderful", "working", "world", "would", "writing", "yesterday", "young", "yourself"
        )

        private val englishNextWords = mapOf(
            "hello" to listOf("there", "friend", "everyone", "how"),
            "thank" to listOf("you", "you!", "goodness"),
            "thanks" to listOf("a lot", "so much", "for"),
            "how" to listOf("are", "is", "was", "about", "much"),
            "are" to listOf("you", "we", "they"),
            "i" to listOf("am", "will", "have", "can", "think"),
            "good" to listOf("morning", "night", "evening", "luck", "job"),
            "see" to listOf("you", "ya", "soon"),
            "have" to listOf("a", "you", "to", "fun")
        )

        private val englishAutoCorrections = mapOf(
            "teh" to "the",
            "adn" to "and",
            "recieve" to "receive",
            "seperate" to "separate",
            "occured" to "occurred",
            "untill" to "until",
            "thier" to "their",
            "beleive" to "believe",
            "definately" to "definitely",
            "tommorow" to "tomorrow",
            "wich" to "which",
            "becuase" to "because",
            "waht" to "what",
            "taht" to "that",
            "hte" to "the",
            "im" to "I'm",
            "dont" to "don't",
            "cant" to "can't",
            "wont" to "won't"
        )
    }
}

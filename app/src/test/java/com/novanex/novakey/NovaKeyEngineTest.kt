package com.novanex.novakey

import com.novanex.novakey.emoji.EmojiManager
import com.novanex.novakey.myanmar.MyanmarPhoneticEngine
import com.novanex.novakey.myanmar.MyanmarUnicodeProcessor
import com.novanex.novakey.myanmar.ZawgyiConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NovaKeyEngineTest {

    @Test
    fun `myanmar canonical reordering fixes visual e-vowel and ra-medial`() {
        // Visual order: ေ + က -> ကေ
        assertEquals("ကေ", MyanmarUnicodeProcessor.normalizeText("\u1031\u1000"))
        // Visual order: ြ + က -> ကြ
        assertEquals("ကြ", MyanmarUnicodeProcessor.normalizeText("\u103C\u1000"))
        // Out-of-order syllable: က + ေ + ျ + ာ + င + ် + း -> ကျောင်း
        val scrambled = "\u1000\u1031\u103B\u102C\u1004\u103A\u1038"
        assertEquals("ကျောင်း", MyanmarUnicodeProcessor.normalizeText(scrambled))
    }

    @Test
    fun `myanmar stacked consonants and kinzi preserve canonical order`() {
        val stacked = "\u1000\u1039\u1000" // က္က
        assertEquals(stacked, MyanmarUnicodeProcessor.normalizeText(stacked))

        val kinzi = "\u1004\u103A\u1039\u1002\u102B" // င်္ဂါ
        assertEquals(kinzi, MyanmarUnicodeProcessor.normalizeText(kinzi))
    }

    @Test
    fun `tall aa automatically replaces round aa for kha pa ga nga wa da without medials`() {
        // ခ+ာ=ခါ, ပ+ာ=ပါ, ဂ+ာ=ဂါ, င+ာ=ငါ, ဝ+ာ=ဝါ, ဒ+ာ=ဒါ
        assertEquals("ခါ", MyanmarUnicodeProcessor.normalizeText("ခ\u102C"))
        assertEquals("ပါ", MyanmarUnicodeProcessor.normalizeText("ပ\u102C"))
        assertEquals("ဂါ", MyanmarUnicodeProcessor.normalizeText("ဂ\u102C"))
        assertEquals("ငါ", MyanmarUnicodeProcessor.normalizeText("င\u102C"))
        assertEquals("ဝါ", MyanmarUnicodeProcessor.normalizeText("ဝ\u102C"))
        assertEquals("ဒါ", MyanmarUnicodeProcessor.normalizeText("ဒ\u102C"))

        // With Vowel E (ေ): ခေါ, ပေါ, ငေါ, ဒေါ်
        assertEquals("ခေါ", MyanmarUnicodeProcessor.normalizeText("ခ\u1031\u102C"))
        assertEquals("ပေါ", MyanmarUnicodeProcessor.normalizeText("\u1031ပ\u102C"))
        assertEquals("ငေါ", MyanmarUnicodeProcessor.normalizeText("\u1031င\u102C"))
        assertEquals("ဒေါ်", MyanmarUnicodeProcessor.normalizeText("\u1031ဒ\u102C\u103A"))

        // Direct fast-path resolution checks
        assertEquals("\u102B", MyanmarUnicodeProcessor.resolveTextForCluster("ခ", "\u102C"))
        assertEquals("\u102B", MyanmarUnicodeProcessor.resolveTextForCluster("င", "\u102C"))
        assertEquals("\u102B", MyanmarUnicodeProcessor.resolveTextForCluster("ငေ", "\u102C"))
        assertEquals("\u102B", MyanmarUnicodeProcessor.resolveTextForCluster("ပေ", "\u102C"))
        assertEquals("\u102B", MyanmarUnicodeProcessor.resolveTextForCluster("သဒ\u1039ဒ", "\u102C"))

        // Medials (ျ, ြ, ွ, ှ) and other consonants keep Round AA (ာ)
        assertEquals("ပျာ", MyanmarUnicodeProcessor.normalizeText("ပျ\u102C"))
        assertEquals("ပြာ", MyanmarUnicodeProcessor.normalizeText("ပြ\u102C"))
        assertEquals("ငှာ", MyanmarUnicodeProcessor.normalizeText("ငှ\u102C"))
        assertEquals("ခွာ", MyanmarUnicodeProcessor.normalizeText("ခွ\u102C"))
        assertEquals("ခြာ", MyanmarUnicodeProcessor.normalizeText("ခြ\u102C"))
        assertEquals("ကာ", MyanmarUnicodeProcessor.normalizeText("က\u102C"))
        assertEquals("\u102C", MyanmarUnicodeProcessor.resolveTextForCluster("ပြ", "\u102C"))
        assertEquals("\u102C", MyanmarUnicodeProcessor.resolveTextForCluster("ငှ", "\u102C"))
    }

    @Test
    fun `cluster aware backspace cleans stacked virama and emoji clusters`() {
        // Deleting stacked consonant removes \u1039 + consonant (2 UTF-16 chars)
        assertEquals(2, MyanmarUnicodeProcessor.computeBackspaceDeleteLength("က\u1039က"))
        // Deleting trailing mark removes 1 UTF-16 char
        assertEquals(1, MyanmarUnicodeProcessor.computeBackspaceDeleteLength("ကောင်း"))
        // Deleting surrogate pair emoji removes 2 UTF-16 chars
        assertEquals(2, MyanmarUnicodeProcessor.computeBackspaceDeleteLength("Hi 😀"))
    }

    @Test
    fun `phonetic engine converts real myanmar words and multi-syllables`() {
        val engine = MyanmarPhoneticEngine()

        assertTrue(engine.getCandidates("mingalaba").any { it.myanmarText == "မင်္ဂလာပါ" })
        assertTrue(engine.getCandidates("kyayzutinbadel").any { it.myanmarText == "ကျေးဇူးတင်ပါတယ်" })
        assertTrue(engine.getCandidates("myanmar").any { it.myanmarText == "မြန်မာ" })
        assertTrue(engine.getCandidates("yangon").any { it.myanmarText == "ရန်ကုန်" })
        assertTrue(engine.getCandidates("kaung").any { it.myanmarText == "ကောင်း" })
        assertTrue(engine.getCandidates("naykaungla").any { it.myanmarText == "နေကောင်းလား" })

        // Dynamic programming multi-syllable unknown word e.g. "kyaung"
        val dyn = engine.getCandidates("kyaung").map { it.myanmarText }
        assertTrue(dyn.any { it.contains("ကျောင်") || it.contains("ကြောင်") })
    }

    @Test
    fun `zawgyi detector and converter handles legacy text accurately`() {
        val zawgyiSample = "မဂၤလာပါ ေက်းဇူးတင္ပါတယ္"
        val detection = ZawgyiConverter.detect(zawgyiSample)
        assertTrue(detection.isLikelyZawgyi)

        val unicodeResult = ZawgyiConverter.zawgyiToUnicode(zawgyiSample)
        assertEquals("မင်္ဂလာပါ ကျေးဇူးတင်ပါတယ်", unicodeResult)

        val pureUnicode = "မင်္ဂလာပါ ကျေးဇူးတင်ပါတယ်"
        assertFalse(ZawgyiConverter.detect(pureUnicode).isLikelyZawgyi)
    }

    @Test
    fun `emoji manager searches and applies skin tones`() {
        val wave = "👋"
        val darkWave = "\uD83D\uDC4B\uD83C\uDFFF"
        val mgr = EmojiManager(FakeEmojiStatDao())
        assertEquals(darkWave, mgr.applySkinTone(wave, "\uD83C\uDFFF"))
        assertTrue(EmojiManager.catalog.values.flatten().any { it.keywords.contains("myanmar") })
    }

    private class FakeEmojiStatDao : com.novanex.novakey.data.local.EmojiStatDao {
        override fun observeAll() = kotlinx.coroutines.flow.flowOf(emptyList<com.novanex.novakey.data.local.EmojiStatEntity>())
        override suspend fun get(emoji: String) = null
        override suspend fun upsert(stat: com.novanex.novakey.data.local.EmojiStatEntity) {}
    }
}

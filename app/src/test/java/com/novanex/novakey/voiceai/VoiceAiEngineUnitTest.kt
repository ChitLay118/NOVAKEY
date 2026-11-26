package com.novanex.novakey.voiceai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

class VoiceAiEngineUnitTest {

    @Test
    fun `pcm normalization produces zero mean and unit variance`() {
        val pcm = ShortArray(1600) { idx ->
            (1000 + 8000 * sin(idx * 0.15)).toInt().toShort()
        }
        val norm = NaraAsrEngine.normalizePcmChunk(pcm)
        assertEquals(pcm.size, norm.size)

        val mean = norm.average().toFloat()
        var varSum = 0.0
        for (v in norm) {
            val d = v - mean
            varSum += d * d
        }
        val std = sqrt(varSum / norm.size).toFloat()

        assertTrue("Expected near-zero mean, got $mean", abs(mean) < 1e-4f)
        assertTrue("Expected near-unit std, got $std", abs(std - 1.0f) < 1e-3f)
    }

    @Test
    fun `audio chunker splits long utterances near quietest window between 7s and 10s`() {
        val sr = VoiceAudioRecorder.SAMPLE_RATE
        // Short audio <= 10s stays 1 chunk
        val shortPcm = ShortArray(sr * 9) { 1200 }
        assertEquals(1, VoiceAudioRecorder.splitIntoChunks(shortPcm, sr).size)

        // 16s audio with loud speech everywhere except a silent pause at [8.2s .. 8.7s]
        val longPcm = ShortArray(sr * 16) { i ->
            if (i in (sr * 82 / 10)..(sr * 87 / 10)) {
                0
            } else {
                (9000 * sin(i * 0.1)).toInt().toShort()
            }
        }
        val chunks = VoiceAudioRecorder.splitIntoChunks(longPcm, sr)
        assertEquals(2, chunks.size)
        // First chunk should terminate within [8.1s .. 8.8s]
        assertTrue(
            "Expected split near 8.45s quiet gap, got ${chunks[0].size.toFloat() / sr}s",
            chunks[0].size in (sr * 81 / 10)..(sr * 88 / 10)
        )
        assertEquals(longPcm.size, chunks[0].size + chunks[1].size)
    }

    @Test
    fun `sar json vocab parser reads blankId and id2char`() {
        val json = """
            {
              "blankId": 0,
              "id2char": {
                "0": "<blk>",
                "1": "▁",
                "2": "မ",
                "3": "င",
                "4": "်",
                "5": "a"
              }
            }
        """.trimIndent()
        val vocab = NaraVocab.fromJson(json)
        assertEquals(0, vocab.blankId)
        assertEquals(6, vocab.vocabSize)
        assertEquals("▁", vocab.charForId(1))
        assertEquals("မ", vocab.charForId(2))
        assertEquals("a", vocab.charForId(5))
    }

    @Test
    fun `burmese syllable gate validates orthography and resets on mixed text`() {
        var s = BurmeseSyllableGate.SyllableState()

        // Invalid orphan vowel / medial / asat at start
        assertNull(BurmeseSyllableGate.advance(s, "\u102C")) // ာ alone
        assertNull(BurmeseSyllableGate.advance(s, "\u103B")) // ျ alone
        assertNull(BurmeseSyllableGate.advance(s, "\u103A")) // ် alone

        // Valid Myanmar word: မင်္ဂလာပါ + space + English + Myanmar
        for (ch in "မင်္ဂလာပါ hello 2026 ကောင်း") {
            s = BurmeseSyllableGate.advance(s, ch.toString())
                ?: error("Valid character '$ch' unexpectedly rejected")
        }
        assertNotNull(s)

        // Mutually exclusive medials Ya + Ra rejected
        val afterBase = BurmeseSyllableGate.advance(BurmeseSyllableGate.SyllableState(), "က")!!
        val afterYa = BurmeseSyllableGate.advance(afterBase, "\u103B")!!
        assertNull(BurmeseSyllableGate.advance(afterYa, "\u103C"))
    }

    @Test
    fun `naralm01 binary language model supports binary search, backoff, space mapping, and cache`() {
        val vocabMap = linkedMapOf(
            "<unk>" to 0,
            "▁" to 1,
            "မ" to 2,
            "င်" to 3,
            "က" to 4
        )
        val headerJson = """
            {
              "vocab": {"<unk>":0,"▁":1,"မ":2,"င်":3,"က":4},
              "keyWidth": 2,
              "blocks": {
                "1": {"offset": 0, "count": 5},
                "2": {"offset": 50, "count": 2}
              }
            }
        """.trimIndent().toByteArray(Charsets.UTF_8)

        // Order 1 records: 5 entries * (2 + 8 = 10 bytes) = 50 bytes
        val data = ByteArrayOutputStream()
        fun writeRecord(ids: IntArray, score: Float, backoff: Float) {
            for (id in ids) {
                data.write((id ushr 8) and 0xFF)
                data.write(id and 0xFF)
            }
            val fb = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
                .putFloat(score)
                .putFloat(backoff)
                .array()
            data.write(fb)
        }

        // Order 1 sorted by ID (0..4)
        writeRecord(intArrayOf(0), -9.0f, 0.0f)
        writeRecord(intArrayOf(1), -1.0f, -0.2f)
        writeRecord(intArrayOf(2), -1.5f, -0.4f) // "မ", backoff -0.4
        writeRecord(intArrayOf(3), -2.0f, 0.0f)
        writeRecord(intArrayOf(4), -2.5f, 0.0f)

        // Order 2 sorted lexicographically: (1, 2) and (2, 3)
        writeRecord(intArrayOf(1, 2), -0.3f, 0.0f)
        writeRecord(intArrayOf(2, 3), -0.1f, 0.0f)

        val dataBytes = data.toByteArray()
        val full = ByteBuffer.allocate(8 + 4 + headerJson.size + dataBytes.size)
        full.put("NARALM01".toByteArray(Charsets.US_ASCII))
        full.put(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(headerJson.size).array())
        full.put(headerJson)
        full.put(dataBytes)
        full.rewind()

        NaraLanguageModel.fromByteBuffer(full).use { lm ->
            // Space maps to ▁ (id 1) -> unigram score -1.0
            val stepSpace = lm.scoreTransition(NaraLanguageModel.LmState.EMPTY, " ")
            assertEquals(-1.0f, stepSpace.score, 1e-4f)

            // Bigram ("▁", "မ") exists -> score -0.3
            val stepMa = lm.scoreTransition(stepSpace.nextState, "မ")
            assertEquals(-0.3f, stepMa.score, 1e-4f)

            // Bigram ("မ", "င်") exists -> score -0.1
            val stepNgin = lm.scoreTransition(stepMa.nextState, "င်")
            assertEquals(-0.1f, stepNgin.score, 1e-4f)

            // Bigram ("မ", "က") missing -> backoff("မ") (-0.4) + unigram("က") (-2.5) = -2.9
            val stepKa = lm.scoreTransition(stepMa.nextState, "က")
            assertEquals(-2.9f, stepKa.score, 1e-4f)

            // Repeating query hits cache cleanly
            val cachedKa = lm.scoreTransition(stepMa.nextState, "က")
            assertEquals(stepKa.score, cachedKa.score, 1e-4f)
            assertTrue(lm.cacheSizeForTesting() >= 4)
        }
    }

    @Test
    fun `ctc prefix beam search collapses repeats and blanks and obeys syllable gate`() {
        val vocab = NaraVocab(
            blankId = 0,
            idToChar = arrayOf("<blk>", "က", "ာ", "ခ", "▁")
        )
        val vocabSize = vocab.vocabSize
        // 5 frames: [1="က", 1="က", 0="<blk>", 2="ာ", 0="<blk>"] -> "ကာ"
        // Also frame 0 gives high logit to invalid "ာ" (id 2), which syllable gate rejects!
        val frames = 5
        val logits = FloatArray(frames * vocabSize) { -12f }

        // Frame 0: "ာ" has higher logit (10f) than "က" (8f), but "ာ" cannot start a syllable!
        logits[0 * vocabSize + 2] = 10f
        logits[0 * vocabSize + 1] = 8f
        // Frame 1: repeat "က"
        logits[1 * vocabSize + 1] = 9f
        // Frame 2: blank
        logits[2 * vocabSize + 0] = 9f
        // Frame 3: "ာ" after valid "က"
        logits[3 * vocabSize + 2] = 9f
        // Frame 4: blank
        logits[4 * vocabSize + 0] = 9f

        val decoded = NaraDecoder.decode(
            logits = logits,
            frames = frames,
            vocabSize = vocabSize,
            vocab = vocab,
            languageModel = null,
            useSyllableGate = true
        )
        assertEquals("ကာ", decoded)
    }

    @Test
    fun `model package asset validation rejects empty or bad magic files`() {
        val tmpDir = java.nio.file.Files.createTempDirectory("nara_test_").toFile()
        try {
            val badLm = File(tmpDir, "language.lm.tmp").apply {
                writeText("NOT_A_MODEL")
            }
            assertFalse(ModelPackageManager.validateTmpAsset(badLm, ModelPackageManager.FILE_LANGUAGE_LM, badLm.length()))

            val badJson = File(tmpDir, "sar.json.tmp").apply {
                writeText("html error page")
            }
            assertFalse(ModelPackageManager.validateTmpAsset(badJson, ModelPackageManager.FILE_SAR_JSON, badJson.length()))

            val goodJson = File(tmpDir, "sar.json.tmp").apply {
                writeText("""{"blankId":0,"id2char":{"0":"<blk>"}}""")
            }
            assertTrue(ModelPackageManager.validateTmpAsset(goodJson, ModelPackageManager.FILE_SAR_JSON, goodJson.length()))
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}

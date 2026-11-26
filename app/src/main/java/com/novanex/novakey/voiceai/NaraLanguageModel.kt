package com.novanex.novakey.voiceai

import com.squareup.moshi.JsonReader
import okio.Buffer
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/**
 * Memory-mapped binary ARPA-style n-gram language model (`NARALM01`) for Nara SAR.
 *
 * Binary layout:
 *  - `[0..7]`  : ASCII magic `"NARALM01"`
 *  - `[8..11]` : Little-Endian Int `headerLength`
 *  - `[12 ..< 12 + headerLength]` : UTF-8 JSON header (`vocab`, `keyWidth`, `blocks`, optional `unkId`)
 *  - N-gram blocks sorted by big-endian unsigned key (`order * keyWidth` bytes) + 2 LE floats (`score`, `backoff`)
 */
class NaraLanguageModel private constructor(
    private val channel: FileChannel?,
    private val buffer: ByteBuffer,
    private val vocabToId: Map<String, Int>,
    private val keyWidth: Int,
    private val blocks: Map<Int, LmBlock>,
    private val maxOrder: Int,
    private val unkId: Int?,
    private val unkScore: Float
) : Closeable {

    data class LmBlock(
        val order: Int,
        val offset: Long,
        val count: Long
    )

    class LmState(val tokens: IntArray) {
        private val cachedHash: Int = tokens.contentHashCode()

        fun append(tokenId: Int, maxLen: Int): LmState {
            if (maxLen <= 0) return EMPTY
            val takePrev = minOf(tokens.size, maxLen - 1)
            val next = IntArray(takePrev + 1)
            if (takePrev > 0) {
                System.arraycopy(tokens, tokens.size - takePrev, next, 0, takePrev)
            }
            next[takePrev] = tokenId
            return LmState(next)
        }

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is LmState) return false
            return tokens.contentEquals(other.tokens)
        }

        override fun hashCode(): Int = cachedHash

        companion object {
            val EMPTY = LmState(IntArray(0))
        }
    }

    data class TransitionScore(
        val score: Float,
        val nextState: LmState
    )

    private data class CacheKey(
        val state: LmState,
        val tokenId: Int
    )

    private val transitionCache = object : LinkedHashMap<CacheKey, TransitionScore>(1024, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<CacheKey, TransitionScore>?): Boolean {
            return size > TRANSITION_CACHE_CAPACITY
        }
    }

    @Volatile
    private var closed = false

    fun scoreTransition(state: LmState, rawToken: String): TransitionScore {
        if (closed || rawToken.isEmpty()) return TransitionScore(0f, state)

        val normalized = normalizeToken(rawToken)
        val directId = vocabToId[normalized]
        if (directId != null) {
            return scoreTokenId(state, directId)
        }

        // If a multi-character token is absent from LM vocab, score character-by-character if possible
        if (normalized.length > 1) {
            var curState = state
            var totalScore = 0f
            var matchedAny = false
            for (i in normalized.indices) {
                val chId = vocabToId[normalized[i].toString()] ?: unkId
                if (chId != null) {
                    val step = scoreTokenId(curState, chId)
                    totalScore += step.score
                    curState = step.nextState
                    matchedAny = true
                }
            }
            if (matchedAny) return TransitionScore(totalScore, curState)
        }

        val fallbackId = unkId ?: return TransitionScore(unkScore, LmState.EMPTY)
        return scoreTokenId(state, fallbackId)
    }

    fun scoreTokenId(state: LmState, tokenId: Int): TransitionScore {
        val key = CacheKey(state, tokenId)
        synchronized(transitionCache) {
            transitionCache[key]?.let { return it }
        }

        val maxContextLen = (maxOrder - 1).coerceAtLeast(0)
        val context = if (state.tokens.size > maxContextLen) {
            state.tokens.copyOfRange(state.tokens.size - maxContextLen, state.tokens.size)
        } else {
            state.tokens
        }

        val score = computeArpaBackoffScore(context, 0, tokenId)
        val nextState = state.append(tokenId, maxContextLen)
        val result = TransitionScore(score = score, nextState = nextState)

        synchronized(transitionCache) {
            transitionCache[key] = result
        }
        return result
    }

    private fun computeArpaBackoffScore(context: IntArray, startIdx: Int, targetId: Int): Float {
        val contextLen = context.size - startIdx
        val order = contextLen + 1
        val foundScore = lookupRecordScore(order, context, startIdx, targetId)
        if (!foundScore.isNaN()) {
            return foundScore
        }
        if (contextLen <= 0) {
            return unkScore
        }
        val backoff = lookupBackoff(contextLen, context, startIdx)
        return backoff + computeArpaBackoffScore(context, startIdx + 1, targetId)
    }

    private fun lookupRecordScore(order: Int, context: IntArray, startIdx: Int, targetId: Int): Float {
        val block = blocks[order] ?: return Float.NaN
        val recIdx = binarySearchBlock(block, context, startIdx, context.size - startIdx, targetId)
        if (recIdx < 0L) return Float.NaN
        val recSize = order * keyWidth + 8
        val scoreOffset = (block.offset + recIdx * recSize + order * keyWidth).toInt()
        return readLeFloat(scoreOffset)
    }

    private fun lookupBackoff(order: Int, context: IntArray, startIdx: Int): Float {
        val block = blocks[order] ?: return 0f
        val recIdx = binarySearchBlock(block, context, startIdx, context.size - startIdx, null)
        if (recIdx < 0L) return 0f
        val recSize = order * keyWidth + 8
        val backoffOffset = (block.offset + recIdx * recSize + order * keyWidth + 4).toInt()
        return readLeFloat(backoffOffset)
    }

    private fun binarySearchBlock(
        block: LmBlock,
        context: IntArray,
        startIdx: Int,
        contextLen: Int,
        targetId: Int?
    ): Long {
        if (block.count <= 0L) return -1L
        val expectedOrder = if (targetId != null) contextLen + 1 else contextLen
        if (expectedOrder != block.order) return -1L

        val recSize = block.order * keyWidth + 8
        var low = 0L
        var high = block.count - 1L

        while (low <= high) {
            val mid = (low + high) ushr 1
            val keyStart = (block.offset + mid * recSize).toInt()
            val cmp = compareRecordKey(keyStart, context, startIdx, contextLen, targetId)
            when {
                cmp < 0 -> low = mid + 1L
                cmp > 0 -> high = mid - 1L
                else -> return mid
            }
        }
        return -1L
    }

    private fun compareRecordKey(
        recordKeyOffset: Int,
        context: IntArray,
        startIdx: Int,
        contextLen: Int,
        targetId: Int?
    ): Int {
        var pos = recordKeyOffset
        for (i in 0 until contextLen) {
            val cmp = compareTokenBytes(pos, context[startIdx + i])
            if (cmp != 0) return cmp
            pos += keyWidth
        }
        if (targetId != null) {
            return compareTokenBytes(pos, targetId)
        }
        return 0
    }

    private fun compareTokenBytes(offset: Int, tokenId: Int): Int {
        for (b in 0 until keyWidth) {
            val shift = (keyWidth - 1 - b) * 8
            val recByte = buffer.get(offset + b).toInt() and 0xFF
            val queryByte = (tokenId ushr shift) and 0xFF
            if (recByte != queryByte) {
                return recByte - queryByte
            }
        }
        return 0
    }

    private fun readLeFloat(offset: Int): Float {
        val b0 = buffer.get(offset).toInt() and 0xFF
        val b1 = buffer.get(offset + 1).toInt() and 0xFF
        val b2 = buffer.get(offset + 2).toInt() and 0xFF
        val b3 = buffer.get(offset + 3).toInt() and 0xFF
        val bits = b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
        return Float.fromBits(bits)
    }

    fun cacheSizeForTesting(): Int = synchronized(transitionCache) { transitionCache.size }

    override fun close() {
        closed = true
        synchronized(transitionCache) {
            transitionCache.clear()
        }
        runCatching { channel?.close() }
    }

    companion object {
        private const val MAGIC = "NARALM01"
        private const val TRANSITION_CACHE_CAPACITY = 32_768

        fun normalizeToken(token: String): String = token.replace(' ', '\u2581')

        fun open(file: File): NaraLanguageModel {
            if (!file.exists() || file.length() < 16L) {
                throw IOException("Language model file missing or corrupted: ${file.absolutePath}")
            }
            val raf = RandomAccessFile(file, "r")
            val channel = raf.channel
            val mapped: MappedByteBuffer = try {
                channel.map(FileChannel.MapMode.READ_ONLY, 0L, channel.size())
            } catch (e: Exception) {
                runCatching { channel.close() }
                runCatching { raf.close() }
                throw e
            }
            return fromByteBuffer(mapped, channel)
        }

        fun fromByteBuffer(buffer: ByteBuffer, channel: FileChannel? = null): NaraLanguageModel {
            if (buffer.capacity() < 16) {
                throw IOException("NARALM01 buffer too small.")
            }
            val magicBytes = ByteArray(8)
            for (i in 0 until 8) {
                magicBytes[i] = buffer.get(i)
            }
            val magic = String(magicBytes, Charsets.US_ASCII)
            if (magic != MAGIC) {
                throw IOException("Invalid language model magic: $magic")
            }

            val headerLen = readLeInt(buffer, 8)
            if (headerLen <= 0 || 12 + headerLen > buffer.capacity()) {
                throw IOException("Invalid NARALM01 header length: $headerLen")
            }

            val headerBytes = ByteArray(headerLen)
            for (i in 0 until headerLen) {
                headerBytes[i] = buffer.get(12 + i)
            }
            val headerJson = String(headerBytes, Charsets.UTF_8)
            val parsed = parseHeader(headerJson)

            val dataStart = (12 + headerLen).toLong()
            val minBlockOffset = parsed.blocks.values.minOfOrNull { it.offset } ?: dataStart
            val offsetBase = if (minBlockOffset < dataStart) dataStart else 0L

            val resolvedBlocks = parsed.blocks.mapValues { (_, block) ->
                block.copy(offset = block.offset + offsetBase)
            }

            val maxOrder = resolvedBlocks.keys.maxOrNull() ?: parsed.maxOrderHint.coerceAtLeast(1)
            val unkId = parsed.unkId ?: parsed.vocab["<unk>"] ?: parsed.vocab["[UNK]"]

            val model = NaraLanguageModel(
                channel = channel,
                buffer = buffer,
                vocabToId = parsed.vocab,
                keyWidth = parsed.keyWidth,
                blocks = resolvedBlocks,
                maxOrder = maxOrder,
                unkId = unkId,
                unkScore = -10f
            )

            val resolvedUnkScore = if (unkId != null) {
                val found = model.lookupRecordScore(1, IntArray(0), 0, unkId)
                if (!found.isNaN()) found else -10f
            } else {
                -10f
            }

            return if (resolvedUnkScore != -10f) {
                NaraLanguageModel(
                    channel = channel,
                    buffer = buffer,
                    vocabToId = parsed.vocab,
                    keyWidth = parsed.keyWidth,
                    blocks = resolvedBlocks,
                    maxOrder = maxOrder,
                    unkId = unkId,
                    unkScore = resolvedUnkScore
                )
            } else {
                model
            }
        }

        private data class ParsedHeader(
            val vocab: Map<String, Int>,
            val keyWidth: Int,
            val blocks: Map<Int, LmBlock>,
            val maxOrderHint: Int,
            val unkId: Int?
        )

        private fun parseHeader(rawJson: String): ParsedHeader {
            val vocab = HashMap<String, Int>(2048)
            val blocks = HashMap<Int, LmBlock>(8)
            var keyWidth = 2
            var maxOrderHint = 1
            var unkId: Int? = null

            val reader = JsonReader.of(Buffer().writeUtf8(rawJson))
            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "keyWidth" -> keyWidth = reader.nextInt()
                    "order", "maxOrder" -> maxOrderHint = reader.nextInt()
                    "unkId" -> {
                        if (reader.peek() == JsonReader.Token.NUMBER) {
                            unkId = reader.nextInt()
                        } else {
                            reader.skipValue()
                        }
                    }
                    "vocab" -> {
                        when (reader.peek()) {
                            JsonReader.Token.BEGIN_OBJECT -> {
                                reader.beginObject()
                                while (reader.hasNext()) {
                                    val tok = reader.nextName()
                                    val id = if (reader.peek() == JsonReader.Token.NUMBER) {
                                        reader.nextInt()
                                    } else {
                                        reader.skipValue()
                                        -1
                                    }
                                    if (id >= 0) vocab[tok] = id
                                }
                                reader.endObject()
                            }
                            JsonReader.Token.BEGIN_ARRAY -> {
                                reader.beginArray()
                                var idx = 0
                                while (reader.hasNext()) {
                                    if (reader.peek() == JsonReader.Token.STRING) {
                                        vocab[reader.nextString()] = idx
                                    } else {
                                        reader.skipValue()
                                    }
                                    idx++
                                }
                                reader.endArray()
                            }
                            else -> reader.skipValue()
                        }
                    }
                    "blocks" -> {
                        when (reader.peek()) {
                            JsonReader.Token.BEGIN_OBJECT -> {
                                reader.beginObject()
                                while (reader.hasNext()) {
                                    val orderKey = reader.nextName().toIntOrNull()
                                    if (reader.peek() == JsonReader.Token.BEGIN_OBJECT && orderKey != null) {
                                        val b = readBlockObject(reader, defaultOrder = orderKey)
                                        blocks[b.order] = b
                                    } else {
                                        reader.skipValue()
                                    }
                                }
                                reader.endObject()
                            }
                            JsonReader.Token.BEGIN_ARRAY -> {
                                reader.beginArray()
                                var idx = 1
                                while (reader.hasNext()) {
                                    if (reader.peek() == JsonReader.Token.BEGIN_OBJECT) {
                                        val b = readBlockObject(reader, defaultOrder = idx)
                                        blocks[b.order] = b
                                    } else {
                                        reader.skipValue()
                                    }
                                    idx++
                                }
                                reader.endArray()
                            }
                            else -> reader.skipValue()
                        }
                    }
                    else -> reader.skipValue()
                }
            }
            reader.endObject()

            return ParsedHeader(
                vocab = vocab,
                keyWidth = keyWidth.coerceIn(1, 4),
                blocks = blocks,
                maxOrderHint = maxOrderHint,
                unkId = unkId
            )
        }

        private fun readBlockObject(reader: JsonReader, defaultOrder: Int): LmBlock {
            var order = defaultOrder
            var offset = 0L
            var count = 0L
            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "order" -> order = reader.nextInt()
                    "offset" -> offset = reader.nextLong()
                    "count" -> count = reader.nextLong()
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
            return LmBlock(order = order, offset = offset, count = count)
        }

        private fun readLeInt(buf: ByteBuffer, offset: Int): Int {
            val b0 = buf.get(offset).toInt() and 0xFF
            val b1 = buf.get(offset + 1).toInt() and 0xFF
            val b2 = buf.get(offset + 2).toInt() and 0xFF
            val b3 = buf.get(offset + 3).toInt() and 0xFF
            return b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
        }
    }
}

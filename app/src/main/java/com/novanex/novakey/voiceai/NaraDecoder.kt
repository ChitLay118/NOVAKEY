package com.novanex.novakey.voiceai

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * CTC Prefix Beam Search decoder for Nara SAR with per-frame `top0Logit` normalization,
 * top-K pruning, Burmese Unicode syllable validation, and NARALM01 n-gram LM scoring.
 */
object NaraDecoder {

    const val DEFAULT_TOP_K = 10
    const val DEFAULT_BEAM_WIDTH = 16
    const val DEFAULT_LM_ALPHA = 0.6f
    private const val NEG_INF = Float.NEGATIVE_INFINITY

    private class IntPrefix(val ids: IntArray) {
        private val hash: Int = ids.contentHashCode()

        fun append(id: Int): IntPrefix {
            val next = IntArray(ids.size + 1)
            System.arraycopy(ids, 0, next, 0, ids.size)
            next[ids.size] = id
            return IntPrefix(next)
        }

        fun lastOrNull(): Int? = if (ids.isEmpty()) null else ids[ids.size - 1]

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is IntPrefix) return false
            return ids.contentEquals(other.ids)
        }

        override fun hashCode(): Int = hash

        companion object {
            val EMPTY = IntPrefix(IntArray(0))
        }
    }

    private class MutableBeam(
        val prefix: IntPrefix,
        var pb: Float,
        var pnb: Float,
        var lmScore: Float,
        var lmState: NaraLanguageModel.LmState,
        var syllableState: BurmeseSyllableGate.SyllableState
    ) {
        fun combinedScore(lmAlpha: Float): Float = logSumExp(pb, pnb) + lmAlpha * lmScore
    }

    fun decode(
        logits: FloatArray,
        frames: Int,
        vocabSize: Int,
        vocab: NaraVocab,
        languageModel: NaraLanguageModel? = null,
        topK: Int = DEFAULT_TOP_K,
        beamWidth: Int = DEFAULT_BEAM_WIDTH,
        lmAlpha: Float = DEFAULT_LM_ALPHA,
        useSyllableGate: Boolean = true
    ): String {
        if (frames <= 0 || vocabSize <= 0 || logits.size < frames * vocabSize) return ""

        val blankId = vocab.blankId.coerceIn(0, vocabSize - 1)
        val kCount = min(topK, vocabSize)
        val topIds = IntArray(kCount)
        val topVals = FloatArray(kCount)

        var beams = HashMap<IntPrefix, MutableBeam>(beamWidth * 2).apply {
            put(
                IntPrefix.EMPTY,
                MutableBeam(
                    prefix = IntPrefix.EMPTY,
                    pb = 0f,
                    pnb = NEG_INF,
                    lmScore = 0f,
                    lmState = NaraLanguageModel.LmState.EMPTY,
                    syllableState = BurmeseSyllableGate.SyllableState()
                )
            )
        }

        for (t in 0 until frames) {
            val frameOffset = t * vocabSize

            // Find top-K logits and top-0 (maximum) logit in this frame
            val top0Logit = selectTopK(logits, frameOffset, vocabSize, kCount, topIds, topVals)
            val blankLp = logits[frameOffset + blankId] - top0Logit

            val nextBeams = HashMap<IntPrefix, MutableBeam>(beams.size * 4)

            for (beam in beams.values) {
                val pTotal = logSumExp(beam.pb, beam.pnb)

                // 1. Blank transition keeps the same prefix
                val sameBlank = nextBeams[beam.prefix]
                if (sameBlank == null) {
                    nextBeams[beam.prefix] = MutableBeam(
                        prefix = beam.prefix,
                        pb = pTotal + blankLp,
                        pnb = NEG_INF,
                        lmScore = beam.lmScore,
                        lmState = beam.lmState,
                        syllableState = beam.syllableState
                    )
                } else {
                    sameBlank.pb = logSumExp(sameBlank.pb, pTotal + blankLp)
                }

                // 2. Top-K character transitions
                for (i in 0 until kCount) {
                    val tokenId = topIds[i]
                    if (tokenId == blankId) continue

                    val lp = topVals[i] - top0Logit
                    val tokenStr = vocab.charForId(tokenId)
                    if (tokenStr.isEmpty()) continue

                    if (beam.prefix.lastOrNull() == tokenId) {
                        // 2a. Repeated non-blank CTC label collapses into same prefix
                        if (beam.pnb > NEG_INF) {
                            val sameRepeat = nextBeams[beam.prefix]
                            if (sameRepeat == null) {
                                nextBeams[beam.prefix] = MutableBeam(
                                    prefix = beam.prefix,
                                    pb = NEG_INF,
                                    pnb = beam.pnb + lp,
                                    lmScore = beam.lmScore,
                                    lmState = beam.lmState,
                                    syllableState = beam.syllableState
                                )
                            } else {
                                sameRepeat.pnb = logSumExp(sameRepeat.pnb, beam.pnb + lp)
                            }
                        }

                        // 2b. Duplicate character separated by blank (`pb` path) extends prefix
                        if (beam.pb > NEG_INF) {
                            extendBeamWithToken(
                                beam = beam,
                                tokenId = tokenId,
                                tokenStr = tokenStr,
                                transitionProb = beam.pb + lp,
                                languageModel = languageModel,
                                useSyllableGate = useSyllableGate,
                                nextBeams = nextBeams
                            )
                        }
                    } else {
                        extendBeamWithToken(
                            beam = beam,
                            tokenId = tokenId,
                            tokenStr = tokenStr,
                            transitionProb = pTotal + lp,
                            languageModel = languageModel,
                            useSyllableGate = useSyllableGate,
                            nextBeams = nextBeams
                        )
                    }
                }
            }

            if (nextBeams.isEmpty()) break

            val sorted = nextBeams.values
                .sortedByDescending { it.combinedScore(lmAlpha) }
                .take(beamWidth)

            beams = HashMap(sorted.size * 2)
            for (b in sorted) {
                beams[b.prefix] = b
            }
        }

        val ranked = beams.values.sortedByDescending { it.combinedScore(lmAlpha) }
        val bestBeam = ranked.firstOrNull {
            !useSyllableGate || it.syllableState.phase != BurmeseSyllableGate.Phase.EXPECTING_STACKED
        } ?: ranked.firstOrNull() ?: return ""

        val raw = buildString {
            for (id in bestBeam.prefix.ids) {
                append(vocab.charForId(id))
            }
        }
        return raw.replace('\u2581', ' ')
            .replace(Regex(" {2,}"), " ")
            .trim()
    }

    private fun extendBeamWithToken(
        beam: MutableBeam,
        tokenId: Int,
        tokenStr: String,
        transitionProb: Float,
        languageModel: NaraLanguageModel?,
        useSyllableGate: Boolean,
        nextBeams: HashMap<IntPrefix, MutableBeam>
    ) {
        val nextSyllable = if (useSyllableGate) {
            BurmeseSyllableGate.advance(beam.syllableState, tokenStr) ?: return
        } else {
            beam.syllableState
        }

        val extendedPrefix = beam.prefix.append(tokenId)
        val existing = nextBeams[extendedPrefix]
        if (existing != null) {
            existing.pnb = logSumExp(existing.pnb, transitionProb)
            return
        }

        val (stepLm, nextLmState) = if (languageModel != null) {
            val trans = languageModel.scoreTransition(beam.lmState, tokenStr)
            trans.score to trans.nextState
        } else {
            0f to beam.lmState
        }

        nextBeams[extendedPrefix] = MutableBeam(
            prefix = extendedPrefix,
            pb = NEG_INF,
            pnb = transitionProb,
            lmScore = beam.lmScore + stepLm,
            lmState = nextLmState,
            syllableState = nextSyllable
        )
    }

    private fun selectTopK(
        logits: FloatArray,
        offset: Int,
        vocabSize: Int,
        k: Int,
        outIds: IntArray,
        outVals: FloatArray
    ): Float {
        var filled = 0
        var top0 = NEG_INF

        for (i in 0 until vocabSize) {
            val v = logits[offset + i]
            if (v > top0) top0 = v

            if (filled < k) {
                var pos = filled
                while (pos > 0 && v > outVals[pos - 1]) {
                    outVals[pos] = outVals[pos - 1]
                    outIds[pos] = outIds[pos - 1]
                    pos--
                }
                outVals[pos] = v
                outIds[pos] = i
                filled++
            } else if (v > outVals[k - 1]) {
                var pos = k - 1
                while (pos > 0 && v > outVals[pos - 1]) {
                    outVals[pos] = outVals[pos - 1]
                    outIds[pos] = outIds[pos - 1]
                    pos--
                }
                outVals[pos] = v
                outIds[pos] = i
            }
        }
        return top0
    }

    fun logSumExp(a: Float, b: Float): Float {
        if (a == NEG_INF) return b
        if (b == NEG_INF) return a
        val m = max(a, b)
        val s = exp((a - m).toDouble()) + exp((b - m).toDouble())
        return (m + ln(s)).toFloat()
    }
}

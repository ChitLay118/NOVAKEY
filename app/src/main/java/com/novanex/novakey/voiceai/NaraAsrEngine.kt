package com.novanex.novakey.voiceai

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.nio.FloatBuffer
import kotlin.math.sqrt

/**
 * Lazy-loaded ONNX Runtime acoustic + language model ASR engine for Nara SAR.
 *
 * - Normalizes PCM audio to zero mean and unit variance.
 * - Loads `OrtSession` with 2 intra-op threads and `ALL_OPT` only when Mic is tapped.
 * - Automatically unloads `OrtSession` & memory-mapped `language.lm` after 30s of inactivity.
 */
class NaraAsrEngine(
    private val packageManager: ModelPackageManager
) {
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val loadMutex = Mutex()

    private var ortEnv: OrtEnvironment? = null
    private var session: OrtSession? = null
    private var vocab: NaraVocab? = null
    private var languageModel: NaraLanguageModel? = null
    private var idleUnloadJob: Job? = null

    fun preloadAsync() {
        engineScope.launch {
            runCatching {
                loadMutex.withLock {
                    idleUnloadJob?.cancel()
                    ensureLoadedLocked()
                    scheduleIdleUnloadLocked()
                }
            }
        }
    }

    suspend fun transcribe(samples: ShortArray): String = withContext(Dispatchers.Default) {
        if (samples.isEmpty()) return@withContext ""
        val chunks = VoiceAudioRecorder.splitIntoChunks(samples, VoiceAudioRecorder.SAMPLE_RATE)
        if (chunks.isEmpty()) return@withContext ""

        val decodedParts = mutableListOf<String>()
        loadMutex.withLock {
            idleUnloadJob?.cancel()
            try {
                ensureLoadedLocked()
                val env = ortEnv ?: return@withContext ""
                val ortSession = session ?: return@withContext ""
                val loadedVocab = vocab ?: return@withContext ""
                val lm = languageModel
                val inputName = ortSession.inputNames.first()

                for (chunk in chunks) {
                    if (chunk.size < MIN_CHUNK_SAMPLES && chunks.size > 1) continue
                    val normalized = normalizePcmChunk(chunk)
                    val shape = longArrayOf(1L, normalized.size.toLong())
                    val tensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(normalized), shape)

                    tensor.use { inputTensor ->
                        ortSession.run(mapOf(inputName to inputTensor)).use { result ->
                            val outTensor = result[0] as? OnnxTensor
                                ?: throw IllegalStateException("Unexpected ONNX output tensor type")
                            val outShape = outTensor.info.shape
                            val (frames, vocabSize) = resolveOutputDimensions(outShape, loadedVocab.vocabSize)
                            val floatBuf = outTensor.floatBuffer
                            val logits = FloatArray(floatBuf.remaining())
                            floatBuf.get(logits)

                            val text = NaraDecoder.decode(
                                logits = logits,
                                frames = frames,
                                vocabSize = vocabSize,
                                vocab = loadedVocab,
                                languageModel = lm
                            )
                            if (text.isNotBlank()) {
                                decodedParts.add(text)
                            }
                        }
                    }
                }
            } finally {
                scheduleIdleUnloadLocked()
            }
        }

        decodedParts.joinToString(" ").trim()
    }

    fun unloadNow() {
        engineScope.launch {
            loadMutex.withLock {
                unloadLocked()
            }
        }
    }

    private suspend fun ensureLoadedLocked() {
        if (session != null && vocab != null && languageModel != null) return
        if (!packageManager.isInstalled()) {
            throw IllegalStateException("Offline Voice AI package is not installed.")
        }

        withContext(Dispatchers.IO) {
            val env = ortEnv ?: OrtEnvironment.getEnvironment().also { ortEnv = it }
            if (vocab == null) {
                vocab = NaraVocab.fromFile(packageManager.vocabJsonFile)
            }
            if (session == null) {
                val opts = OrtSession.SessionOptions().apply {
                    setIntraOpNumThreads(2)
                    setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                }
                session = env.createSession(packageManager.acousticFile.absolutePath, opts)
            }
            if (languageModel == null) {
                languageModel = NaraLanguageModel.open(packageManager.languageModelFile)
            }
        }
    }

    private fun scheduleIdleUnloadLocked() {
        idleUnloadJob?.cancel()
        idleUnloadJob = engineScope.launch {
            delay(IDLE_UNLOAD_TIMEOUT_MS)
            loadMutex.withLock {
                unloadLocked()
            }
        }
    }

    private fun unloadLocked() {
        idleUnloadJob?.cancel()
        idleUnloadJob = null
        runCatching { session?.close() }
        session = null
        runCatching { languageModel?.close() }
        languageModel = null
        vocab = null
    }

    companion object {
        private const val IDLE_UNLOAD_TIMEOUT_MS = 30_000L
        private const val MIN_CHUNK_SAMPLES = 800 // 50ms

        /**
         * Converts 16-bit signed PCM shorts to normalized float waveform:
         * `x[i] = sample / 32768.0f`, then `(x[i] - mean) / sqrt(variance + 1e-5f)`.
         */
        fun normalizePcmChunk(samples: ShortArray): FloatArray {
            val n = samples.size
            if (n == 0) return FloatArray(0)
            val floats = FloatArray(n)
            var sum = 0.0
            for (i in 0 until n) {
                val f = samples[i] / 32768.0f
                floats[i] = f
                sum += f
            }
            val mean = (sum / n).toFloat()

            var varSum = 0.0
            for (i in 0 until n) {
                val d = (floats[i] - mean).toDouble()
                varSum += d * d
            }
            val variance = (varSum / n).toFloat()
            val invStd = 1.0f / sqrt(variance + 1e-5f)

            for (i in 0 until n) {
                floats[i] = (floats[i] - mean) * invStd
            }
            return floats
        }

        private fun resolveOutputDimensions(shape: LongArray, fallbackVocabSize: Int): Pair<Int, Int> {
            return when (shape.size) {
                3 -> shape[1].toInt() to shape[2].toInt()
                2 -> shape[0].toInt() to shape[1].toInt()
                else -> 1 to fallbackVocabSize
            }
        }
    }
}

package com.novanex.novakey.voiceai

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Captures 16 kHz Mono 16-bit PCM audio via Android AudioRecord with live RMS meter updates
 * and quiet-window chunk splitting for long utterances (> 10 seconds).
 */
class VoiceAudioRecorder {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var audioRecord: AudioRecord? = null
    private var captureJob: Job? = null
    private val pcmLock = Any()
    private var capturedSamples = ShortArray(0)
    private var sampleCount = 0

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    @SuppressLint("MissingPermission")
    fun startRecording(onError: (String) -> Unit = {}): Boolean {
        if (_isRecording.value) return true

        val minBufBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(READ_CHUNK_SAMPLES * 2)
        val bufferBytes = maxOf(minBufBytes, SAMPLE_RATE * 2) // 1 second ring buffer

        val recorder = createRecorder(bufferBytes) ?: run {
            onError("Unable to initialize microphone at 16 kHz.")
            return false
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder.release() }
            onError("Microphone hardware failed to initialize.")
            return false
        }

        synchronized(pcmLock) {
            capturedSamples = ShortArray(SAMPLE_RATE * 15)
            sampleCount = 0
        }
        _rmsLevel.value = 0f
        _elapsedMs.value = 0L
        audioRecord = recorder

        return try {
            recorder.startRecording()
            _isRecording.value = true
            val startTime = System.currentTimeMillis()
            val readBuf = ShortArray(READ_CHUNK_SAMPLES)

            captureJob = scope.launch {
                while (isActive && _isRecording.value) {
                    val read = recorder.read(readBuf, 0, readBuf.size)
                    if (read > 0) {
                        appendSamples(readBuf, read)
                        _rmsLevel.value = computeNormalizedRms(readBuf, read)
                        _elapsedMs.value = System.currentTimeMillis() - startTime
                    } else if (read < 0) {
                        break
                    }
                }
            }
            true
        } catch (e: Exception) {
            releaseRecorder()
            onError(e.localizedMessage ?: "Failed to start audio capture.")
            false
        }
    }

    fun stopAndCollect(): ShortArray {
        _isRecording.value = false
        captureJob?.cancel()
        captureJob = null
        releaseRecorder()
        _rmsLevel.value = 0f

        return synchronized(pcmLock) {
            capturedSamples.copyOf(sampleCount)
        }
    }

    fun cancel() {
        _isRecording.value = false
        captureJob?.cancel()
        captureJob = null
        releaseRecorder()
        synchronized(pcmLock) {
            capturedSamples = ShortArray(0)
            sampleCount = 0
        }
        _rmsLevel.value = 0f
        _elapsedMs.value = 0L
    }

    private fun appendSamples(chunk: ShortArray, length: Int) {
        synchronized(pcmLock) {
            if (sampleCount + length > capturedSamples.size) {
                val newCap = maxOf(capturedSamples.size * 2, sampleCount + length)
                capturedSamples = capturedSamples.copyOf(newCap)
            }
            System.arraycopy(chunk, 0, capturedSamples, sampleCount, length)
            sampleCount += length
        }
    }

    @SuppressLint("MissingPermission")
    private fun createRecorder(bufferBytes: Int): AudioRecord? {
        return runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes
            )
        }.getOrNull()?.takeIf { it.state == AudioRecord.STATE_INITIALIZED }
            ?: runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferBytes
                )
            }.getOrNull()
    }

    private fun releaseRecorder() {
        val rec = audioRecord
        audioRecord = null
        if (rec != null) {
            runCatching {
                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    rec.stop()
                }
            }
            runCatching { rec.release() }
        }
    }

    companion object {
        const val SAMPLE_RATE = 16_000
        private const val READ_CHUNK_SAMPLES = 1_600 // 100 ms
        private const val MAX_CHUNK_SECONDS = 10
        private const val QUIET_SEARCH_START_SECONDS = 7
        private const val QUIET_WINDOW_SAMPLES = 3_200 // 200 ms window
        private const val QUIET_STEP_SAMPLES = 800 // 50 ms step

        fun computeNormalizedRms(samples: ShortArray, length: Int = samples.size): Float {
            if (length <= 0) return 0f
            var sumSq = 0.0
            for (i in 0 until length) {
                val v = samples[i] / 32768.0
                sumSq += v * v
            }
            val rms = sqrt(sumSq / length).toFloat()
            // Scale speech RMS (~0.01 - 0.25) smoothly into [0f..1f]
            return (rms * 5.0f).coerceIn(0f, 1f)
        }

        /**
         * Splits audio longer than 10 seconds into sequential 8–10 second chunks
         * at the lowest-RMS quiet window between 7s and 10s of each chunk.
         */
        fun splitIntoChunks(samples: ShortArray, sampleRate: Int = SAMPLE_RATE): List<ShortArray> {
            val maxChunkSamples = MAX_CHUNK_SECONDS * sampleRate
            if (samples.isEmpty()) return emptyList()
            if (samples.size <= maxChunkSamples) return listOf(samples)

            val searchStartOffset = QUIET_SEARCH_START_SECONDS * sampleRate
            val chunks = mutableListOf<ShortArray>()
            var cursor = 0

            while (cursor < samples.size) {
                val remaining = samples.size - cursor
                if (remaining <= maxChunkSamples) {
                    chunks.add(samples.copyOfRange(cursor, samples.size))
                    break
                }

                val winStartMin = cursor + searchStartOffset
                val winStartMax = min(samples.size - QUIET_WINDOW_SAMPLES, cursor + maxChunkSamples - QUIET_WINDOW_SAMPLES)

                val splitPoint = if (winStartMax <= winStartMin) {
                    cursor + maxChunkSamples
                } else {
                    var bestPos = winStartMin + QUIET_WINDOW_SAMPLES / 2
                    var bestEnergy = Double.MAX_VALUE

                    var pos = winStartMin
                    while (pos <= winStartMax) {
                        var sumSq = 0.0
                        val endPos = pos + QUIET_WINDOW_SAMPLES
                        for (i in pos until endPos) {
                            val v = samples[i].toDouble()
                            sumSq += v * v
                        }
                        if (sumSq < bestEnergy) {
                            bestEnergy = sumSq
                            bestPos = pos + QUIET_WINDOW_SAMPLES / 2
                        }
                        pos += QUIET_STEP_SAMPLES
                    }
                    bestPos.coerceIn(cursor + searchStartOffset, cursor + maxChunkSamples)
                }

                chunks.add(samples.copyOfRange(cursor, splitPoint))
                cursor = splitPoint
            }
            return chunks
        }
    }
}

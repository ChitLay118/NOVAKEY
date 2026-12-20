package com.novanex.novakey.voiceai

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlin.math.abs

/**
 * Lightweight wrapper around Android's built-in [SpeechRecognizer] for
 * zero-download Voice Typing (Lite). All [SpeechRecognizer] interactions
 * are strictly dispatched on the main thread.
 */
class SystemSpeechRecognizerHelper(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var activeSessionId: Long = 0L
    private var isListeningActive: Boolean = false

    fun isAvailable(): Boolean {
        return runCatching { SpeechRecognizer.isRecognitionAvailable(context) }
            .getOrDefault(false)
    }

    fun startListening(
        languageTag: String,
        onReady: () -> Unit,
        onRmsChanged: (Float) -> Unit,
        onPartialText: (String) -> Unit,
        onFinalText: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        runOnMain {
            destroyInternal()
            if (!isAvailable()) {
                onError("Android Speech Recognition is not available on this device.")
                return@runOnMain
            }

            val sessionId = ++activeSessionId
            isListeningActive = true

            val created = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }
                .getOrElse { err ->
                    isListeningActive = false
                    onError(err.localizedMessage ?: "Could not start Android Speech Recognition.")
                    return@runOnMain
                }

            recognizer = created
            created.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (sessionId != activeSessionId) return
                    onReady()
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    if (sessionId != activeSessionId) return
                    // Normalize typical Android rmsdB range (-2..10 dB) into 0..1 for waveform UI
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    onRmsChanged(normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    if (sessionId != activeSessionId) return
                    onRmsChanged(0f)
                }

                override fun onError(error: Int) {
                    if (sessionId != activeSessionId) return
                    val wasActive = isListeningActive
                    isListeningActive = false
                    destroyInternal()
                    if (!wasActive || error == SpeechRecognizer.ERROR_CLIENT) return
                    onError(mapErrorMessage(error))
                }

                override fun onResults(results: Bundle?) {
                    if (sessionId != activeSessionId) return
                    isListeningActive = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
                    destroyInternal()
                    if (best.isNotEmpty()) {
                        onFinalText(best)
                    } else {
                        onError("No speech detected. Speak clearly and try again.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (sessionId != activeSessionId) return
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val partial = matches?.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
                    if (partial.isNotEmpty()) {
                        onPartialText(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            }

            runCatching { created.startListening(intent) }.onFailure { err ->
                isListeningActive = false
                destroyInternal()
                onError(err.localizedMessage ?: "Failed to listen with Android Speech Recognition.")
            }
        }
    }

    fun stopListening() {
        runOnMain {
            if (isListeningActive) {
                runCatching { recognizer?.stopListening() }
            }
        }
    }

    fun cancel() {
        runOnMain {
            activeSessionId++
            isListeningActive = false
            runCatching { recognizer?.cancel() }
            destroyInternal()
        }
    }

    private fun destroyInternal() {
        val current = recognizer
        recognizer = null
        if (current != null) {
            runCatching { current.destroy() }
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    companion object {
        fun mapErrorMessage(error: Int): String = when (error) {
            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Please try again."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed for Voice Typing."
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error. Check connection or switch to Nara SAR (Offline AI)."
            SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Speak clearly and try again."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech service is busy. Please try again."
            SpeechRecognizer.ERROR_SERVER -> "Speech service error. Please try again."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard. Tap Try Again."
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Selected language is unavailable in System Speech. Try switching language or Nara SAR."
            SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> "Too many requests. Please wait a moment and try again."
            else -> "Speech recognition failed (code ${abs(error)}). Please try again."
        }
    }
}

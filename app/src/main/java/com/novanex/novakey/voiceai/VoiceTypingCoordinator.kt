package com.novanex.novakey.voiceai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class VoiceUiState {
    data object Idle : VoiceUiState()
    data object PromptDownload : VoiceUiState()
    data object Listening : VoiceUiState()
    data object Transcribing : VoiceUiState()
    data class Error(val message: String) : VoiceUiState()
}

/**
 * Coordinates runtime permissions, model package availability, microphone recording,
 * and Nara SAR offline speech-to-text transcription for both the IME and companion UI.
 */
class VoiceTypingCoordinator(
    private val context: Context,
    val packageManager: ModelPackageManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val recorder = VoiceAudioRecorder()
    private val asrEngine = NaraAsrEngine(packageManager)

    private val _uiState = MutableStateFlow<VoiceUiState>(VoiceUiState.Idle)
    val uiState: StateFlow<VoiceUiState> = _uiState.asStateFlow()

    private val _hasPermissionFlow = MutableStateFlow(hasRecordAudioPermission())
    val hasPermissionFlow: StateFlow<Boolean> = _hasPermissionFlow.asStateFlow()

    val rmsLevel: StateFlow<Float> = recorder.rmsLevel
    val elapsedMs: StateFlow<Long> = recorder.elapsedMs

    private var pendingAutoStartAfterPermission = false

    fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun refreshPermissionState() {
        _hasPermissionFlow.value = hasRecordAudioPermission()
    }

    fun onMicTapped(onRequestPermission: () -> Unit) {
        when (_uiState.value) {
            is VoiceUiState.Listening -> return
            is VoiceUiState.Transcribing -> return
            is VoiceUiState.PromptDownload -> {
                _uiState.value = VoiceUiState.Idle
                return
            }
            else -> Unit
        }

        if (!packageManager.isInstalled()) {
            _uiState.value = VoiceUiState.PromptDownload
            return
        }

        val granted = hasRecordAudioPermission()
        _hasPermissionFlow.value = granted
        if (!granted) {
            pendingAutoStartAfterPermission = true
            onRequestPermission()
            return
        }

        startListening()
    }

    fun onPermissionResult(granted: Boolean) {
        _hasPermissionFlow.value = granted
        if (granted && pendingAutoStartAfterPermission) {
            pendingAutoStartAfterPermission = false
            startListening()
        } else if (!granted) {
            pendingAutoStartAfterPermission = false
            _uiState.value = VoiceUiState.Error("Microphone permission is needed for Voice Typing.")
        }
    }

    fun startListening() {
        if (!packageManager.isInstalled()) {
            _uiState.value = VoiceUiState.PromptDownload
            return
        }
        if (!hasRecordAudioPermission()) {
            _hasPermissionFlow.value = false
            _uiState.value = VoiceUiState.Error("Microphone permission not granted.")
            return
        }

        // Pre-warm ONNX session + LM while user speaks so inference returns promptly
        asrEngine.preloadAsync()

        val started = recorder.startRecording { err ->
            _uiState.value = VoiceUiState.Error(err)
        }
        if (started) {
            _uiState.value = VoiceUiState.Listening
        }
    }

    fun stopAndTranscribe(onCommittedText: (String) -> Unit) {
        val samples = recorder.stopAndCollect()
        if (samples.size < MIN_UTTERANCE_SAMPLES) {
            _uiState.value = VoiceUiState.Error("No speech detected. Speak clearly and try again.")
            return
        }

        _uiState.value = VoiceUiState.Transcribing
        scope.launch {
            try {
                val transcript = asrEngine.transcribe(samples)
                if (transcript.isNotBlank()) {
                    onCommittedText(transcript)
                    _uiState.value = VoiceUiState.Idle
                } else {
                    _uiState.value = VoiceUiState.Error("Could not recognize speech. Please try again.")
                }
            } catch (e: Exception) {
                _uiState.value = VoiceUiState.Error(
                    e.localizedMessage ?: "Voice transcription failed."
                )
            }
        }
    }

    fun cancelVoice() {
        pendingAutoStartAfterPermission = false
        recorder.cancel()
        _uiState.value = VoiceUiState.Idle
    }

    fun dismissPrompt() {
        if (_uiState.value is VoiceUiState.PromptDownload || _uiState.value is VoiceUiState.Error) {
            _uiState.value = VoiceUiState.Idle
        }
    }

    fun deleteModelPackage() {
        cancelVoice()
        packageManager.deletePackage {
            asrEngine.unloadNow()
        }
    }

    fun shutdown() {
        cancelVoice()
        asrEngine.unloadNow()
    }

    companion object {
        private const val MIN_UTTERANCE_SAMPLES = 1_600 // 100 ms
    }
}

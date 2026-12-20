package com.novanex.novakey.voiceai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.novanex.novakey.data.models.VoiceTypingEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed class VoiceUiState {
    data object Idle : VoiceUiState()
    data object PromptDownload : VoiceUiState()
    data object Listening : VoiceUiState()
    data object Transcribing : VoiceUiState()
    data class Error(val message: String) : VoiceUiState()
}

/**
 * Coordinates runtime permissions, engine selection (Voice Typing Lite vs Nara SAR Offline AI),
 * microphone recording, and speech-to-text transcription for both the IME and companion UI.
 */
class VoiceTypingCoordinator(
    private val context: Context,
    val packageManager: ModelPackageManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val recorder = VoiceAudioRecorder()
    private val asrEngine = NaraAsrEngine(packageManager)
    private val systemSpeech = SystemSpeechRecognizerHelper(context)

    private val _selectedEngine = MutableStateFlow(VoiceTypingEngine.SYSTEM_LITE)
    val selectedEngine: StateFlow<VoiceTypingEngine> = _selectedEngine.asStateFlow()

    private val _isSystemSpeechAvailable = MutableStateFlow(systemSpeech.isAvailable())
    val isSystemSpeechAvailable: StateFlow<Boolean> = _isSystemSpeechAvailable.asStateFlow()

    private val _uiState = MutableStateFlow<VoiceUiState>(VoiceUiState.Idle)
    val uiState: StateFlow<VoiceUiState> = _uiState.asStateFlow()

    private val _hasPermissionFlow = MutableStateFlow(hasRecordAudioPermission())
    val hasPermissionFlow: StateFlow<Boolean> = _hasPermissionFlow.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _liteLanguageTag = MutableStateFlow(LANG_MYANMAR)
    val liteLanguageTag: StateFlow<String> = _liteLanguageTag.asStateFlow()

    private val _liteRmsLevel = MutableStateFlow(0f)
    private val _liteElapsedMs = MutableStateFlow(0L)
    private var liteTimerJob: Job? = null

    val rmsLevel: StateFlow<Float> = combine(
        _selectedEngine,
        recorder.rmsLevel,
        _liteRmsLevel
    ) { engine, recRms, liteRms ->
        if (engine == VoiceTypingEngine.SYSTEM_LITE) liteRms else recRms
    }.stateIn(scope, SharingStarted.Eagerly, 0f)

    val elapsedMs: StateFlow<Long> = combine(
        _selectedEngine,
        recorder.elapsedMs,
        _liteElapsedMs
    ) { engine, recMs, liteMs ->
        if (engine == VoiceTypingEngine.SYSTEM_LITE) liteMs else recMs
    }.stateIn(scope, SharingStarted.Eagerly, 0L)

    private var pendingAutoStartAfterPermission = false
    private var activeLiteCommitCallback: ((String) -> Unit)? = null

    fun setEngine(engine: VoiceTypingEngine) {
        if (_selectedEngine.value == engine) return
        cancelVoice()
        _selectedEngine.value = engine
        if (engine == VoiceTypingEngine.SYSTEM_LITE) {
            refreshSystemSpeechAvailability()
        }
    }

    fun syncPreferredLiteLanguage(activeLanguageId: String) {
        if (_uiState.value is VoiceUiState.Listening) return
        _liteLanguageTag.value = if (activeLanguageId == "en_us") LANG_ENGLISH else LANG_MYANMAR
    }

    fun toggleLiteLanguage() {
        val next = if (_liteLanguageTag.value == LANG_MYANMAR) LANG_ENGLISH else LANG_MYANMAR
        _liteLanguageTag.value = next
        val commitCb = activeLiteCommitCallback
        if (_selectedEngine.value == VoiceTypingEngine.SYSTEM_LITE &&
            _uiState.value is VoiceUiState.Listening &&
            commitCb != null
        ) {
            cancelVoice()
            startLiteListening(commitCb)
        }
    }

    fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun refreshPermissionState() {
        _hasPermissionFlow.value = hasRecordAudioPermission()
    }

    fun refreshSystemSpeechAvailability() {
        _isSystemSpeechAvailable.value = systemSpeech.isAvailable()
    }

    fun onMicTapped(onRequestPermission: () -> Unit) {
        onMicTapped(onRequestPermission = onRequestPermission, onCommittedText = {})
    }

    fun onMicTapped(
        onRequestPermission: () -> Unit,
        onCommittedText: (String) -> Unit
    ) {
        when (_uiState.value) {
            is VoiceUiState.Listening -> return
            is VoiceUiState.Transcribing -> return
            is VoiceUiState.PromptDownload -> {
                _uiState.value = VoiceUiState.Idle
                return
            }
            else -> Unit
        }

        if (_selectedEngine.value == VoiceTypingEngine.SYSTEM_LITE) {
            val available = systemSpeech.isAvailable()
            _isSystemSpeechAvailable.value = available
            if (!available) {
                _uiState.value = VoiceUiState.Error(
                    "Android System Speech is unavailable on this device. Switch to Nara SAR (Offline AI) in Settings."
                )
                return
            }
            val granted = hasRecordAudioPermission()
            _hasPermissionFlow.value = granted
            if (!granted) {
                pendingAutoStartAfterPermission = true
                activeLiteCommitCallback = onCommittedText
                onRequestPermission()
                return
            }
            startLiteListening(onCommittedText)
            return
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
            if (_selectedEngine.value == VoiceTypingEngine.SYSTEM_LITE) {
                val cb = activeLiteCommitCallback
                if (cb != null) {
                    startLiteListening(cb)
                }
            } else {
                startListening()
            }
        } else if (!granted) {
            pendingAutoStartAfterPermission = false
            activeLiteCommitCallback = null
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

        _partialText.value = ""
        // Pre-warm ONNX session + LM while user speaks so inference returns promptly
        asrEngine.preloadAsync()

        val started = recorder.startRecording { err ->
            _uiState.value = VoiceUiState.Error(err)
        }
        if (started) {
            _uiState.value = VoiceUiState.Listening
        }
    }

    private fun startLiteListening(onCommittedText: (String) -> Unit) {
        if (!hasRecordAudioPermission()) {
            _hasPermissionFlow.value = false
            _uiState.value = VoiceUiState.Error("Microphone permission not granted.")
            return
        }

        activeLiteCommitCallback = onCommittedText
        _partialText.value = ""
        _liteRmsLevel.value = 0f
        _liteElapsedMs.value = 0L
        _uiState.value = VoiceUiState.Listening
        startLiteTimer()

        systemSpeech.startListening(
            languageTag = _liteLanguageTag.value,
            onReady = {
                if (_uiState.value is VoiceUiState.Listening) {
                    _liteRmsLevel.value = 0.08f
                }
            },
            onRmsChanged = { level ->
                _liteRmsLevel.value = level
            },
            onPartialText = { text ->
                _partialText.value = text
            },
            onFinalText = { transcript ->
                stopLiteTimer()
                _liteRmsLevel.value = 0f
                _partialText.value = ""
                val cb = activeLiteCommitCallback ?: onCommittedText
                activeLiteCommitCallback = null
                if (transcript.isNotBlank()) {
                    cb(transcript)
                    _uiState.value = VoiceUiState.Idle
                } else {
                    _uiState.value = VoiceUiState.Error("No speech detected. Speak clearly and try again.")
                }
            },
            onError = { message ->
                stopLiteTimer()
                _liteRmsLevel.value = 0f
                _partialText.value = ""
                activeLiteCommitCallback = null
                _uiState.value = VoiceUiState.Error(message)
            }
        )
    }

    fun stopAndTranscribe(onCommittedText: (String) -> Unit) {
        if (_selectedEngine.value == VoiceTypingEngine.SYSTEM_LITE) {
            activeLiteCommitCallback = onCommittedText
            systemSpeech.stopListening()
            return
        }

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
        activeLiteCommitCallback = null
        stopLiteTimer()
        _liteRmsLevel.value = 0f
        _liteElapsedMs.value = 0L
        _partialText.value = ""
        systemSpeech.cancel()
        recorder.cancel()
        _uiState.value = VoiceUiState.Idle
    }

    fun dismissPrompt() {
        if (_uiState.value is VoiceUiState.PromptDownload || _uiState.value is VoiceUiState.Error) {
            _uiState.value = VoiceUiState.Idle
        }
    }

    fun deleteModelPackage() {
        if (_selectedEngine.value == VoiceTypingEngine.NARA_SAR) {
            cancelVoice()
        }
        packageManager.deletePackage {
            asrEngine.unloadNow()
        }
    }

    fun shutdown() {
        cancelVoice()
        asrEngine.unloadNow()
    }

    private fun startLiteTimer() {
        stopLiteTimer()
        val startMs = System.currentTimeMillis()
        liteTimerJob = scope.launch {
            while (isActive) {
                _liteElapsedMs.value = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
                delay(200L)
            }
        }
    }

    private fun stopLiteTimer() {
        liteTimerJob?.cancel()
        liteTimerJob = null
    }

    companion object {
        private const val MIN_UTTERANCE_SAMPLES = 1_600 // 100 ms
        const val LANG_MYANMAR = "my-MM"
        const val LANG_ENGLISH = "en-US"
    }
}

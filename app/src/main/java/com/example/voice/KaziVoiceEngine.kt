package com.example.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.preferences.VoiceLanguageMode
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "KaziVoiceEngine"

enum class VoiceState {
    IDLE,
    WAKE_LISTENING,
    COMMAND_LISTENING,
    SPEAKING
}

class KaziVoiceEngine(
    private val context: Context,
    private val onCommandRecognized: (String) -> Unit,
    private val onWakeWordTriggered: () -> Unit,
    private val onVoiceError: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _voiceState = MutableStateFlow(VoiceState.IDLE)
    val voiceState: StateFlow<VoiceState> = _voiceState.asStateFlow()

    private val _normalizedRms = MutableStateFlow(0f)
    val normalizedRms: StateFlow<Float> = _normalizedRms.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _urduTtsAvailable = MutableStateFlow(false)
    val urduTtsAvailable: StateFlow<Boolean> = _urduTtsAvailable.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false

    private var currentLanguageMode = VoiceLanguageMode.AUTO
    private var wakeWordEnabled = false
    private var continuousMode = true
    private var speechRate = 1.0f
    private var ttsEnabled = true
    private var isStoppingManually = false
    private var audioFocusRequest: AudioFocusRequest? = null

    init {
        initTts()
    }

    private fun initTts() {
        textToSpeech = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsReady = true
                val urduLocale = Locale("ur", "PK")
                val availability = textToSpeech?.isLanguageAvailable(urduLocale) ?: TextToSpeech.LANG_NOT_SUPPORTED
                _urduTtsAvailable.value = availability >= TextToSpeech.LANG_AVAILABLE
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _voiceState.value = VoiceState.SPEAKING
                    }

                    override fun onDone(utteranceId: String?) {
                        mainHandler.post {
                            abandonAudioFocus()
                            if (_voiceState.value == VoiceState.SPEAKING) {
                                _voiceState.value = VoiceState.IDLE
                            }
                            if (utteranceId == "kazi_wake_ack") {
                                startCommandListening()
                            } else if (continuousMode && wakeWordEnabled) {
                                scheduleWakeWordRestart(450L)
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post {
                            abandonAudioFocus()
                            _voiceState.value = VoiceState.IDLE
                        }
                    }
                })
            } else {
                Log.w(TAG, "TextToSpeech initialization failed with status=$status")
            }
        }
    }

    fun updateConfig(
        languageMode: VoiceLanguageMode,
        wakeWord: Boolean,
        continuous: Boolean,
        ttsOn: Boolean,
        rate: Float
    ) {
        currentLanguageMode = languageMode
        val wakeChanged = wakeWordEnabled != wakeWord
        wakeWordEnabled = wakeWord
        continuousMode = continuous
        ttsEnabled = ttsOn
        speechRate = rate
        if (wakeChanged) {
            if (wakeWordEnabled && _voiceState.value == VoiceState.IDLE) {
                startWakeWordMonitoring()
            } else if (!wakeWordEnabled && _voiceState.value == VoiceState.WAKE_LISTENING) {
                stopListeningInternal()
            }
        }
    }

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun startCommandListening() {
        mainHandler.post {
            if (!hasMicPermission()) {
                onVoiceError("مائیکروفون کی اجازت درکار ہے۔ Settings سے Microphone permission آن کریں۔")
                return@post
            }
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onVoiceError("اس ڈیوائس پر Speech Recognition سروس دستیاب نہیں ہے۔ آپ نیچے ٹائپ کر کے حکم دے سکتے ہیں۔")
                return@post
            }

            // Voice Interruption: immediately stop any ongoing TTS
            stopSpeakingInternal()
            isStoppingManually = false
            _partialTranscript.value = ""
            startRecognizerSession(isWakeMode = false)
        }
    }

    fun startWakeWordMonitoring() {
        mainHandler.post {
            if (!wakeWordEnabled || !hasMicPermission()) return@post
            if (_voiceState.value == VoiceState.COMMAND_LISTENING || _voiceState.value == VoiceState.SPEAKING) return@post
            if (!SpeechRecognizer.isRecognitionAvailable(context)) return@post
            isStoppingManually = false
            startRecognizerSession(isWakeMode = true)
        }
    }

    fun stopAllVoice() {
        mainHandler.post {
            isStoppingManually = true
            mainHandler.removeCallbacksAndMessages(null)
            stopSpeakingInternal()
            stopListeningInternal()
            _normalizedRms.value = 0f
            _partialTranscript.value = ""
            _voiceState.value = VoiceState.IDLE
        }
    }

    fun interruptAndListen() {
        startCommandListening()
    }

    fun speak(text: String, languageTag: String = "ur", isWakeAck: Boolean = false) {
        if (!ttsEnabled || text.isBlank() || !isTtsReady) {
            if (isWakeAck) {
                mainHandler.post { startCommandListening() }
            }
            return
        }
        mainHandler.post {
            stopListeningInternal()
            requestAudioFocus()
            val tts = textToSpeech ?: return@post
            val targetLocale = when {
                languageTag == "ur" && _urduTtsAvailable.value -> Locale("ur", "PK")
                else -> Locale.US
            }
            tts.language = targetLocale
            tts.setSpeechRate(speechRate)
            val utteranceId = if (isWakeAck) "kazi_wake_ack" else "kazi_reply_${System.currentTimeMillis()}"
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }
    }

    private fun stopSpeakingInternal() {
        runCatching { textToSpeech?.stop() }
        abandonAudioFocus()
        if (_voiceState.value == VoiceState.SPEAKING) {
            _voiceState.value = VoiceState.IDLE
        }
    }

    private fun stopListeningInternal() {
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
        _normalizedRms.value = 0f
        if (_voiceState.value == VoiceState.COMMAND_LISTENING || _voiceState.value == VoiceState.WAKE_LISTENING) {
            _voiceState.value = VoiceState.IDLE
        }
    }

    private fun startRecognizerSession(isWakeMode: Boolean) {
        stopListeningInternal()
        if (!isWakeMode) {
            requestAudioFocus()
        }

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer
        _voiceState.value = if (isWakeMode) VoiceState.WAKE_LISTENING else VoiceState.COMMAND_LISTENING

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _normalizedRms.value = normalized
            }

            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                _normalizedRms.value = 0f
            }

            override fun onError(error: Int) {
                _normalizedRms.value = 0f
                val wasCommand = !isWakeMode
                stopListeningInternal()
                abandonAudioFocus()

                if (isStoppingManually) return

                if (isWakeMode) {
                    if (wakeWordEnabled) {
                        val backoff = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1200L else 600L
                        scheduleWakeWordRestart(backoff)
                    }
                } else if (wasCommand) {
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH,
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "کوئی آواز سنائی نہیں دی۔ مائیک دبا کر دوبارہ بولیں۔"
                        SpeechRecognizer.ERROR_AUDIO -> "مائیکروفون آڈیو ریکارڈ نہیں ہو سکا۔"
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "نیٹ ورک کی وجہ سے آواز پہچاننے میں رکاوٹ آئی۔"
                        else -> "آواز سمجھنے میں مسئلہ آیا (Code: $error)۔"
                    }
                    onVoiceError(msg)
                    if (wakeWordEnabled) scheduleWakeWordRestart(1000L)
                }
            }

            override fun onResults(results: Bundle?) {
                _normalizedRms.value = 0f
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val best = matches.firstOrNull().orEmpty().trim()
                stopListeningInternal()
                abandonAudioFocus()

                if (isWakeMode) {
                    if (matchesWakeWord(matches)) {
                        _partialTranscript.value = ""
                        onWakeWordTriggered()
                    } else if (wakeWordEnabled && !isStoppingManually) {
                        scheduleWakeWordRestart(350L)
                    }
                } else {
                    _partialTranscript.value = ""
                    if (best.isNotBlank()) {
                        onCommandRecognized(best)
                    } else {
                        onVoiceError("کوئی واضح جملہ نہیں سنائی دیا۔")
                    }
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (!isWakeMode) {
                    _partialTranscript.value = partial
                } else if (partial.isNotBlank() && matchesWakeWord(listOf(partial))) {
                    stopListeningInternal()
                    _partialTranscript.value = ""
                    onWakeWordTriggered()
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isWakeMode) "en-US" else currentLanguageMode.speechLocale)
            if (isWakeMode) {
                // Prefer on-device recognition for local wake word privacy
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1000L)
            } else {
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            }
        }

        runCatching {
            recognizer.startListening(intent)
        }.onFailure { err ->
            Log.e(TAG, "Failed to start SpeechRecognizer", err)
            stopListeningInternal()
            if (!isWakeMode) {
                onVoiceError("Speech Recognition شروع نہیں ہو سکی: ${err.localizedMessage}")
            }
        }
    }

    private fun matchesWakeWord(candidates: List<String>): Boolean {
        val wakeTokens = listOf("kazi", "qazi", "khazi", "قاضی", "کازی", "کازی اے آئی")
        return candidates.any { phrase ->
            val lower = phrase.lowercase()
            wakeTokens.any { token -> lower.contains(token) }
        }
    }

    private fun scheduleWakeWordRestart(delayMs: Long) {
        mainHandler.removeCallbacks(wakeRestartRunnable)
        mainHandler.postDelayed(wakeRestartRunnable, delayMs)
    }

    private val wakeRestartRunnable = Runnable {
        if (wakeWordEnabled && !isStoppingManually && _voiceState.value == VoiceState.IDLE) {
            startWakeWordMonitoring()
        }
    }

    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val focusReq = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .build()
            audioFocusRequest = focusReq
            audioManager.requestAudioFocus(focusReq)
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            audioFocusRequest = null
        }
    }

    fun release() {
        stopAllVoice()
        runCatching { textToSpeech?.shutdown() }
        textToSpeech = null
    }
}

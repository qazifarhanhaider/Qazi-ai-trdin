package com.example.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import com.example.automation.DeviceControlExecutor
import com.example.automation.KaziScreenCaptureManager
import com.example.data.ai.KaziAiBrain
import com.example.data.ai.PlannedAction
import com.example.data.ai.PlannedActionType
import com.example.data.ai.ScreenAnalysisResult
import com.example.data.local.KaziDatabase
import com.example.data.local.TradingAnalysisEntity
import com.example.data.preferences.KaziPreferencesRepository
import com.example.data.preferences.KaziSettings
import com.example.data.repository.KaziRepository
import com.example.service.AccessibilityBridge
import com.example.service.KaziFloatingService
import com.example.voice.KaziVoiceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "KaziAppCoordinator"

sealed interface AssistantPhase {
    data object Idle : AssistantPhase
    data object Thinking : AssistantPhase
    data object AnalyzingScreen : AssistantPhase
    data object AnalyzingChart : AssistantPhase
    data class Error(val message: String) : AssistantPhase
}

data class PendingConfirmation(
    val action: PlannedAction,
    val promptUrdu: String,
    val originalCommand: String
)

class KaziAppCoordinator private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val database = KaziDatabase.getInstance(appContext)
    val aiBrain = KaziAiBrain()
    val repository = KaziRepository(database.kaziDao(), aiBrain)
    val preferences = KaziPreferencesRepository(appContext)
    val screenCaptureManager = KaziScreenCaptureManager(appContext)
    val executor = DeviceControlExecutor(appContext)

    val settingsState: StateFlow<KaziSettings> = preferences.settingsFlow.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = KaziSettings()
    )

    private val _assistantPhase = MutableStateFlow<AssistantPhase>(AssistantPhase.Idle)
    val assistantPhase: StateFlow<AssistantPhase> = _assistantPhase.asStateFlow()

    private val _latestReply = MutableStateFlow("السلام علیکم! میں Kazi AI ہوں۔ مائیک دبائیں یا 'Kazi AI' بولیں۔")
    val latestReply: StateFlow<String> = _latestReply.asStateFlow()

    private val _latestTranscript = MutableStateFlow("")
    val latestTranscript: StateFlow<String> = _latestTranscript.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _lastScreenAnalysis = MutableStateFlow<ScreenAnalysisResult?>(null)
    val lastScreenAnalysis: StateFlow<ScreenAnalysisResult?> = _lastScreenAnalysis.asStateFlow()

    private val _latestTradingAnalysis = MutableStateFlow<TradingAnalysisEntity?>(null)
    val latestTradingAnalysis: StateFlow<TradingAnalysisEntity?> = _latestTradingAnalysis.asStateFlow()

    private val _isFloatingServiceRunning = MutableStateFlow(false)
    val isFloatingServiceRunning: StateFlow<Boolean> = _isFloatingServiceRunning.asStateFlow()

    val voiceEngine: KaziVoiceEngine = KaziVoiceEngine(
        context = appContext,
        onCommandRecognized = { spokenText ->
            handleSpokenOrTypedCommand(spokenText)
        },
        onWakeWordTriggered = {
            val wakeAck = "جی بتائیں، کیا کرنا ہے؟"
            _latestReply.value = wakeAck
            voiceEngine.speak(wakeAck, languageTag = "ur", isWakeAck = true)
        },
        onVoiceError = { errMsg ->
            _latestReply.value = errMsg
        }
    )

    init {
        scope.launch {
            preferences.settingsFlow.collect { s ->
                voiceEngine.updateConfig(
                    languageMode = s.voiceLanguage,
                    wakeWord = s.wakeWordEnabled,
                    continuous = s.continuousConversation,
                    ttsOn = s.ttsEnabled,
                    rate = s.ttsSpeechRate
                )
            }
        }
    }

    fun setFloatingServiceRunning(running: Boolean) {
        _isFloatingServiceRunning.value = running
    }

    fun startFloatingAssistant() {
        val intent = Intent(appContext, KaziFloatingService::class.java).apply {
            action = KaziFloatingService.ACTION_SHOW_OVERLAY
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.startForegroundService(intent)
        } else {
            appContext.startService(intent)
        }
        scope.launch { preferences.setFloatingIconEnabled(true) }
    }

    fun stopFloatingAssistant() {
        val intent = Intent(appContext, KaziFloatingService::class.java).apply {
            action = KaziFloatingService.ACTION_STOP_SERVICE
        }
        appContext.startService(intent)
        scope.launch { preferences.setFloatingIconEnabled(false) }
    }

    fun handleSpokenOrTypedCommand(userText: String, includeScreenImage: Boolean = false) {
        val clean = userText.trim()
        if (clean.isBlank()) return

        // Check if user is answering an active confirmation prompt verbally
        val pending = _pendingConfirmation.value
        if (pending != null) {
            val lower = clean.lowercase()
            val isYes = listOf("جی ہاں", "ہاں", "بھیج دو", "بھیج دیں", "yes", "ok", "confirm", "send", "han", "haan", "bhej do").any {
                lower.contains(it)
            }
            val isNo = listOf("نہیں", "منسوخ", "cancel", "no", "stop", "mat", "nahi").any {
                lower.contains(it)
            }
            if (isYes) {
                confirmPendingAction()
                return
            } else if (isNo) {
                cancelPendingAction()
                return
            }
        }

        _latestTranscript.value = clean
        scope.launch {
            _assistantPhase.value = AssistantPhase.Thinking
            repository.addMessage(role = "user", content = clean)

            try {
                val settings = preferences.settingsFlow.first()
                val accSnapshot = AccessibilityBridge.activeService?.captureScreenHierarchy(
                    redactSensitive = settings.privacyRedactSensitive
                ) ?: AccessibilityBridge.latestSnapshot.value

                val screenBitmap = if (includeScreenImage) {
                    screenCaptureManager.captureCurrentScreen()
                } else {
                    null
                }

                val brainResponse = repository.askAssistantBrain(
                    userPrompt = clean,
                    currentAppPackage = AccessibilityBridge.currentPackage.value,
                    screenTextSummary = accSnapshot?.summaryText.orEmpty(),
                    screenBitmap = screenBitmap,
                    requireConfirmBeforeSend = settings.requireConfirmationBeforeSend
                )

                val replyBuffer = StringBuilder(brainResponse.replyText)
                val executedSummaries = mutableListOf<String>()

                for (action in brainResponse.plannedActions) {
                    if (action.type == PlannedActionType.NONE) continue

                    if (action.type == PlannedActionType.ANALYZE_SCREEN) {
                        val screenRes = performScreenAnalysisInternal(clean)
                        if (screenRes != null) {
                            replyBuffer.clear()
                            replyBuffer.append(screenRes.answerUrdu)
                            executedSummaries.add("Screen Analyzed")
                        }
                        continue
                    }

                    if (action.type == PlannedActionType.ANALYZE_TRADING_CHART) {
                        val chartBitmap = screenCaptureManager.captureCurrentScreen()
                        if (chartBitmap != null) {
                            _assistantPhase.value = AssistantPhase.AnalyzingChart
                            val analysis = repository.analyzeAndSaveTradingChart(
                                chartBitmap = chartBitmap,
                                userQuestion = clean,
                                timeframeHint = settings.defaultTradingTimeframe,
                                sourceType = "SCREEN_CAPTURE"
                            )
                            _latestTradingAnalysis.value = analysis
                            val signalLabel = when (analysis.signal) {
                                "POSSIBLE_UP" -> "ممکنہ Up (ضمانت نہیں)"
                                "POSSIBLE_DOWN" -> "ممکنہ Down (ضمانت نہیں)"
                                else -> "کوئی واضح سگنل نہیں"
                            }
                            replyBuffer.clear()
                            replyBuffer.append(
                                "$signalLabel (${analysis.confidencePercent}%)\n" +
                                    "ٹائم فریم: ${analysis.timeframe}\n" +
                                    "وجوہات: ${analysis.reasonsUrdu}\n" +
                                    "انتباہ: ${analysis.risksUrdu}"
                            )
                            executedSummaries.add("Chart Analyzed: ${analysis.signal}")
                        } else {
                            replyBuffer.append("\n\nچارٹ کی تصویر حاصل نہیں ہو سکی۔ براہِ کرم Screen Capture اجازت دیں یا Trading ٹیب سے چارٹ اسکرین شاٹ منتخب کریں۔")
                        }
                        continue
                    }

                    if (action.requiresConfirmation) {
                        val prompt = action.confirmationPromptUrdu.ifBlank {
                            "کیا آپ واقعی '${action.target}' کے لیے '${action.payload}' کا عمل مکمل کرنا چاہتے ہیں؟"
                        }
                        _pendingConfirmation.value = PendingConfirmation(
                            action = action,
                            promptUrdu = prompt,
                            originalCommand = clean
                        )
                        repository.logAutomation(
                            commandText = clean,
                            actionType = action.type.name,
                            targetApp = action.target,
                            status = "AWAITING_CONFIRMATION",
                            details = prompt
                        )
                        executedSummaries.add("Awaiting confirmation")
                        continue
                    }

                    val result = executor.executeAction(action)
                    repository.logAutomation(
                        commandText = clean,
                        actionType = action.type.name,
                        targetApp = result.appTarget.ifBlank { action.target },
                        status = result.statusCode,
                        details = result.messageUrdu
                    )
                    if (result.messageUrdu.isNotBlank()) {
                        replyBuffer.append("\n").append(result.messageUrdu)
                    }
                    if (result.success) {
                        executedSummaries.add(action.type.name)
                    }
                }

                val finalReply = replyBuffer.toString().trim()
                _latestReply.value = finalReply
                repository.addMessage(
                    role = "assistant",
                    content = finalReply,
                    languageTag = brainResponse.detectedLanguage,
                    actionSummary = executedSummaries.joinToString(", ")
                )
                _assistantPhase.value = AssistantPhase.Idle

                val ttsText = _pendingConfirmation.value?.promptUrdu ?: brainResponse.spokenText
                voiceEngine.speak(ttsText, languageTag = brainResponse.detectedLanguage)
            } catch (e: Exception) {
                Log.e(TAG, "Command processing failed", e)
                val errMsg = e.localizedMessage ?: "AI سروس سے رابطہ کرنے میں مسئلہ پیش آیا۔"
                _assistantPhase.value = AssistantPhase.Error(errMsg)
                _latestReply.value = errMsg
                repository.addMessage(role = "system", content = "خرابی: $errMsg")
            }
        }
    }

    fun confirmPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        scope.launch {
            val result = executor.executeAction(pending.action)
            repository.logAutomation(
                commandText = pending.originalCommand,
                actionType = pending.action.type.name,
                targetApp = result.appTarget.ifBlank { pending.action.target },
                status = result.statusCode,
                details = result.messageUrdu
            )
            _latestReply.value = result.messageUrdu
            repository.addMessage(
                role = "assistant",
                content = result.messageUrdu,
                actionSummary = "Confirmed: ${pending.action.type.name}"
            )
            voiceEngine.speak(result.messageUrdu, languageTag = "ur")
        }
    }

    fun cancelPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        scope.launch {
            val msg = "کارروائی آپ کے حکم پر منسوخ کر دی گئی۔"
            repository.logAutomation(
                commandText = pending.originalCommand,
                actionType = pending.action.type.name,
                targetApp = pending.action.target,
                status = "CANCELLED",
                details = msg
            )
            _latestReply.value = msg
            repository.addMessage(role = "assistant", content = msg)
            voiceEngine.speak(msg, languageTag = "ur")
        }
    }

    fun triggerScreenAnalysis(query: String = "موجودہ اسکرین کا تفصیلی تجزیہ کریں اور اہم نام، نمبر یا آپشنز بتائیں۔") {
        scope.launch {
            _assistantPhase.value = AssistantPhase.AnalyzingScreen
            try {
                val res = performScreenAnalysisInternal(query)
                if (res != null) {
                    _latestReply.value = res.answerUrdu
                    repository.addMessage(
                        role = "assistant",
                        content = res.answerUrdu,
                        actionSummary = "Screen Analysis"
                    )
                    voiceEngine.speak(res.spokenSummary, languageTag = "ur")
                } else {
                    val noCapMsg = "اسکرین پڑھنے کے لیے Screen Capture یا Accessibility Service کی اجازت درکار ہے۔ Settings سے اجازت فعال کریں۔"
                    _latestReply.value = noCapMsg
                    repository.addMessage(role = "system", content = noCapMsg)
                }
                _assistantPhase.value = AssistantPhase.Idle
            } catch (e: Exception) {
                Log.e(TAG, "Screen analysis error", e)
                val errMsg = e.localizedMessage ?: "اسکرین تجزیہ ناکام ہوا۔"
                _assistantPhase.value = AssistantPhase.Error(errMsg)
                _latestReply.value = errMsg
            }
        }
    }

    private suspend fun performScreenAnalysisInternal(query: String): ScreenAnalysisResult? {
        val settings = preferences.settingsFlow.first()
        val accService = AccessibilityBridge.activeService
        val snapshot = accService?.captureScreenHierarchy(settings.privacyRedactSensitive)
        val bitmap = screenCaptureManager.captureCurrentScreen()

        if (bitmap == null && (snapshot == null || snapshot.summaryText.isBlank())) {
            return null
        }

        val result = repository.analyzeScreen(
            query = query,
            screenBitmap = bitmap,
            screenTextSummary = snapshot?.summaryText.orEmpty()
        )
        _lastScreenAnalysis.value = result
        if (result.highlightTargetText.isNotBlank()) {
            accService?.findBoundsByText(result.highlightTargetText)
        }
        return result
    }

    suspend fun analyzeChartBitmap(
        bitmap: Bitmap,
        question: String,
        timeframeHint: String,
        sourceType: String
    ): Result<TradingAnalysisEntity> {
        _assistantPhase.value = AssistantPhase.AnalyzingChart
        return try {
            val scaled = screenCaptureManager.scaleBitmapForVision(bitmap)
            val entity = repository.analyzeAndSaveTradingChart(
                chartBitmap = scaled,
                userQuestion = question,
                timeframeHint = timeframeHint,
                sourceType = sourceType
            )
            _latestTradingAnalysis.value = entity
            _assistantPhase.value = AssistantPhase.Idle
            Result.success(entity)
        } catch (e: Exception) {
            Log.e(TAG, "Trading analysis failed", e)
            val errMsg = e.localizedMessage ?: "چارٹ تجزیہ میں خرابی پیش آئی۔"
            _assistantPhase.value = AssistantPhase.Error(errMsg)
            Result.failure(e)
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: KaziAppCoordinator? = null

        fun getInstance(context: Context): KaziAppCoordinator {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: KaziAppCoordinator(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}

package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.automation.ActionExecutionResult
import com.example.automation.ContactMatch
import com.example.core.AssistantPhase
import com.example.core.KaziAppCoordinator
import com.example.core.KaziPermissionStatus
import com.example.core.PendingConfirmation
import com.example.core.PermissionHelper
import com.example.data.ai.PlannedAction
import com.example.data.ai.PlannedActionType
import com.example.data.ai.ScreenAnalysisResult
import com.example.data.local.AiMemoryEntity
import com.example.data.local.AutomationLogEntity
import com.example.data.local.ConversationMessageEntity
import com.example.data.local.TradingAnalysisEntity
import com.example.data.preferences.KaziSettings
import com.example.data.preferences.VoiceLanguageMode
import com.example.service.AccessibilityBridge
import com.example.service.CapturedNotification
import com.example.service.NotificationBridge
import com.example.service.ScreenSnapshot
import com.example.voice.VoiceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class KaziViewModel(application: Application) : AndroidViewModel(application) {

    private val coordinator = KaziAppCoordinator.getInstance(application)
    val screenCaptureManager = coordinator.screenCaptureManager

    val settings: StateFlow<KaziSettings> = coordinator.settingsState
    val assistantPhase: StateFlow<AssistantPhase> = coordinator.assistantPhase
    val voiceState: StateFlow<VoiceState> = coordinator.voiceEngine.voiceState
    val normalizedRms: StateFlow<Float> = coordinator.voiceEngine.normalizedRms
    val partialTranscript: StateFlow<String> = coordinator.voiceEngine.partialTranscript
    val latestReply: StateFlow<String> = coordinator.latestReply
    val pendingConfirmation: StateFlow<PendingConfirmation?> = coordinator.pendingConfirmation
    val lastScreenAnalysis: StateFlow<ScreenAnalysisResult?> = coordinator.lastScreenAnalysis
    val latestTradingAnalysis: StateFlow<TradingAnalysisEntity?> = coordinator.latestTradingAnalysis
    val isFloatingRunning: StateFlow<Boolean> = coordinator.isFloatingServiceRunning

    val messages: StateFlow<List<ConversationMessageEntity>> = coordinator.repository.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<AiMemoryEntity>> = coordinator.repository.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tradingAnalyses: StateFlow<List<TradingAnalysisEntity>> = coordinator.repository.tradingAnalyses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val automationLogs: StateFlow<List<AutomationLogEntity>> = coordinator.repository.automationLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val accessibilityConnected: StateFlow<Boolean> = AccessibilityBridge.isConnected
    val currentPackage: StateFlow<String> = AccessibilityBridge.currentPackage
    val latestSnapshot: StateFlow<ScreenSnapshot?> = AccessibilityBridge.latestSnapshot
    val recentNotifications: StateFlow<List<CapturedNotification>> = NotificationBridge.recentNotifications
    val hasScreenCaptureConsent: StateFlow<Boolean> = coordinator.screenCaptureManager.hasProjectionConsent

    private val _permissionStatus = MutableStateFlow(
        PermissionHelper.checkStatus(application, hasScreenCaptureConsent.value)
    )
    val permissionStatus: StateFlow<KaziPermissionStatus> = _permissionStatus.asStateFlow()

    private val _selectedChartBitmap = MutableStateFlow<Bitmap?>(null)
    val selectedChartBitmap: StateFlow<Bitmap?> = _selectedChartBitmap.asStateFlow()

    private val _selectedChartSource = MutableStateFlow("PHOTO_PICKER")
    val selectedChartSource: StateFlow<String> = _selectedChartSource.asStateFlow()

    private val _tradingError = MutableStateFlow<String?>(null)
    val tradingError: StateFlow<String?> = _tradingError.asStateFlow()

    private val _contactSearchResults = MutableStateFlow<List<ContactMatch>>(emptyList())
    val contactSearchResults: StateFlow<List<ContactMatch>> = _contactSearchResults.asStateFlow()

    private val _controlFeedback = MutableStateFlow<String?>(null)
    val controlFeedback: StateFlow<String?> = _controlFeedback.asStateFlow()

    init {
        refreshPermissions()
        viewModelScope.launch {
            hasScreenCaptureConsent.collect {
                refreshPermissions()
            }
        }
    }

    fun refreshPermissions() {
        _permissionStatus.value = PermissionHelper.checkStatus(
            getApplication(),
            coordinator.screenCaptureManager.hasProjectionConsent.value
        )
    }

    fun sendTextCommand(text: String, includeScreen: Boolean = false) {
        coordinator.handleSpokenOrTypedCommand(text, includeScreen)
    }

    fun toggleVoiceListening() {
        when (voiceState.value) {
            VoiceState.COMMAND_LISTENING -> coordinator.voiceEngine.stopAllVoice()
            else -> coordinator.voiceEngine.interruptAndListen()
        }
    }

    fun stopAllVoice() {
        coordinator.voiceEngine.stopAllVoice()
    }

    fun confirmPendingAction() = coordinator.confirmPendingAction()

    fun cancelPendingAction() = coordinator.cancelPendingAction()

    fun analyzeCurrentScreen(query: String = "موجودہ اسکرین کو پڑھیں اور اہم معلومات اور رابطے بتائیں۔") {
        coordinator.triggerScreenAnalysis(query)
    }

    fun startFloatingIcon() {
        coordinator.startFloatingAssistant()
    }

    fun stopFloatingIcon() {
        coordinator.stopFloatingAssistant()
    }

    fun loadChartFromUri(uri: Uri) {
        viewModelScope.launch {
            _tradingError.value = null
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = getApplication<Application>().contentResolver
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        val source = ImageDecoder.createSource(resolver, uri)
                        ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                            decoder.isMutableRequired = true
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        MediaStore.Images.Media.getBitmap(resolver, uri)
                    }
                }.getOrNull()
            }
            if (bitmap != null) {
                _selectedChartBitmap.value = coordinator.screenCaptureManager.scaleBitmapForVision(bitmap)
                _selectedChartSource.value = "PHOTO_PICKER"
            } else {
                _tradingError.value = "منتخب کی گئی چارٹ تصویر لوڈ نہیں ہو سکی۔"
            }
        }
    }

    fun captureLiveScreenForChart() {
        viewModelScope.launch {
            _tradingError.value = null
            val bmp = coordinator.screenCaptureManager.captureCurrentScreen()
            if (bmp != null) {
                _selectedChartBitmap.value = bmp
                _selectedChartSource.value = "SCREEN_CAPTURE"
            } else {
                _tradingError.value = "لائیو اسکرین کیپچر دستیاب نہیں ہے۔ براہِ کرم Screen Capture اجازت دیں یا Gallery سے چارٹ منتخب کریں۔"
            }
        }
    }

    fun analyzeSelectedChart(question: String, timeframe: String) {
        val bitmap = _selectedChartBitmap.value
        if (bitmap == null) {
            _tradingError.value = "پہلے اسکرین کیپچر کریں یا چارٹ کی تصویر منتخب کریں۔"
            return
        }
        viewModelScope.launch {
            _tradingError.value = null
            val result = coordinator.analyzeChartBitmap(
                bitmap = bitmap,
                question = question,
                timeframeHint = timeframe,
                sourceType = _selectedChartSource.value
            )
            result.onFailure { err ->
                _tradingError.value = err.localizedMessage ?: "چارٹ تجزیہ ناکام ہوا۔"
            }
        }
    }

    fun executeDirectControl(action: PlannedAction) {
        viewModelScope.launch {
            if (action.requiresConfirmation) {
                coordinator.handleSpokenOrTypedCommand(
                    "WhatsApp پر ${action.target} کو پیغام بھیجنے کی تیاری کریں: ${action.payload}"
                )
                return@launch
            }
            val result: ActionExecutionResult = coordinator.executor.executeAction(action)
            _controlFeedback.value = result.messageUrdu
            coordinator.repository.logAutomation(
                commandText = "Control Center: ${action.type.name}",
                actionType = action.type.name,
                targetApp = result.appTarget.ifBlank { action.target },
                status = result.statusCode,
                details = result.messageUrdu
            )
        }
    }

    fun searchContacts(query: String) {
        val res = coordinator.executor.searchContacts(query)
        if (res == null) {
            _controlFeedback.value = "Contacts پڑھنے کی اجازت نہیں ہے۔ Settings میں Contacts permission دیں۔"
            _contactSearchResults.value = emptyList()
        } else {
            _contactSearchResults.value = res
            _controlFeedback.value = if (res.isEmpty()) "کوئی رابطہ نہیں ملا۔" else "${res.size} رابطے ملے۔"
        }
    }

    fun prepareWhatsAppWithConfirm(contact: String, message: String) {
        if (contact.isBlank() || message.isBlank()) {
            _controlFeedback.value = "رابطے کا نام/نمبر اور میسج دونوں درج کریں۔"
            return
        }
        coordinator.handleSpokenOrTypedCommand("WhatsApp پر $contact کو میسج بھیجو: $message")
    }

    fun addMemory(key: String, value: String) {
        viewModelScope.launch {
            coordinator.repository.saveMemory(key, value, category = "manual")
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            coordinator.repository.deleteMemory(id)
        }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch { coordinator.preferences.setWakeWordEnabled(enabled) }
    }

    fun setVoiceLanguage(mode: VoiceLanguageMode) {
        viewModelScope.launch { coordinator.preferences.setVoiceLanguage(mode) }
    }

    fun setTtsEnabled(enabled: Boolean) {
        viewModelScope.launch { coordinator.preferences.setTtsEnabled(enabled) }
    }

    fun setTtsSpeechRate(rate: Float) {
        viewModelScope.launch { coordinator.preferences.setTtsSpeechRate(rate) }
    }

    fun setContinuousConversation(enabled: Boolean) {
        viewModelScope.launch { coordinator.preferences.setContinuousConversation(enabled) }
    }

    fun setRequireConfirmationBeforeSend(enabled: Boolean) {
        viewModelScope.launch { coordinator.preferences.setRequireConfirmationBeforeSend(enabled) }
    }

    fun setPrivacyRedactSensitive(enabled: Boolean) {
        viewModelScope.launch { coordinator.preferences.setPrivacyRedactSensitive(enabled) }
    }

    fun setDefaultTradingTimeframe(tf: String) {
        viewModelScope.launch { coordinator.preferences.setDefaultTradingTimeframe(tf) }
    }

    fun clearAllConversation() {
        viewModelScope.launch { coordinator.repository.clearConversation() }
    }

    fun clearTradingHistory() {
        viewModelScope.launch { coordinator.repository.clearTradingHistory() }
    }

    fun clearMemories() {
        viewModelScope.launch { coordinator.repository.clearMemories() }
    }

    fun clearControlFeedback() {
        _controlFeedback.value = null
    }
}

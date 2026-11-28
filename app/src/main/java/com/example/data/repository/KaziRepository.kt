package com.example.data.repository

import android.graphics.Bitmap
import com.example.data.ai.KaziAiBrain
import com.example.data.ai.KaziBrainResponse
import com.example.data.ai.ScreenAnalysisResult
import com.example.data.local.AiMemoryEntity
import com.example.data.local.AutomationLogEntity
import com.example.data.local.ConversationMessageEntity
import com.example.data.local.KaziDao
import com.example.data.local.TradingAnalysisEntity
import kotlinx.coroutines.flow.Flow

class KaziRepository(
    private val dao: KaziDao,
    private val aiBrain: KaziAiBrain
) {
    val messages: Flow<List<ConversationMessageEntity>> = dao.observeMessages()
    val memories: Flow<List<AiMemoryEntity>> = dao.observeMemories()
    val tradingAnalyses: Flow<List<TradingAnalysisEntity>> = dao.observeTradingAnalyses()
    val automationLogs: Flow<List<AutomationLogEntity>> = dao.observeAutomationLogs()

    suspend fun addMessage(
        role: String,
        content: String,
        languageTag: String = "ur",
        actionSummary: String = ""
    ) {
        dao.insertMessage(
            ConversationMessageEntity(
                role = role,
                content = content,
                languageTag = languageTag,
                actionSummary = actionSummary
            )
        )
    }

    suspend fun clearConversation() = dao.clearMessages()

    suspend fun saveMemory(key: String, value: String, category: String = "preference") {
        if (key.isBlank() || value.isBlank()) return
        dao.insertMemory(
            AiMemoryEntity(
                memoryKey = key.trim(),
                memoryValue = value.trim(),
                category = category
            )
        )
    }

    suspend fun deleteMemory(id: Long) = dao.deleteMemoryById(id)

    suspend fun clearMemories() = dao.clearMemories()

    suspend fun logAutomation(
        commandText: String,
        actionType: String,
        targetApp: String,
        status: String,
        details: String
    ) {
        dao.insertAutomationLog(
            AutomationLogEntity(
                commandText = commandText,
                actionType = actionType,
                targetApp = targetApp,
                status = status,
                details = details
            )
        )
    }

    suspend fun clearTradingHistory() = dao.clearTradingAnalyses()

    suspend fun askAssistantBrain(
        userPrompt: String,
        currentAppPackage: String,
        screenTextSummary: String,
        screenBitmap: Bitmap?,
        requireConfirmBeforeSend: Boolean
    ): KaziBrainResponse {
        val recent = dao.getRecentMessagesOnce()
        val mems = dao.getMemoriesOnce()
        val response = aiBrain.processAssistantTurn(
            userPrompt = userPrompt,
            recentMessages = recent,
            memories = mems,
            currentAppPackage = currentAppPackage,
            screenTextSummary = screenTextSummary,
            screenBitmap = screenBitmap,
            requireConfirmBeforeSend = requireConfirmBeforeSend
        )
        if (response.memoryKey.isNotBlank() && response.memoryValue.isNotBlank()) {
            saveMemory(response.memoryKey, response.memoryValue, category = "learned")
        }
        return response
    }

    suspend fun analyzeScreen(
        query: String,
        screenBitmap: Bitmap?,
        screenTextSummary: String
    ): ScreenAnalysisResult {
        return aiBrain.analyzeScreenForQuery(
            query = query,
            screenBitmap = screenBitmap,
            screenTextSummary = screenTextSummary
        )
    }

    suspend fun analyzeAndSaveTradingChart(
        chartBitmap: Bitmap,
        userQuestion: String,
        timeframeHint: String,
        sourceType: String
    ): TradingAnalysisEntity {
        val analysis = aiBrain.analyzeTradingChart(
            chartBitmap = chartBitmap,
            userQuestion = userQuestion,
            timeframeHint = timeframeHint,
            sourceType = sourceType
        )
        dao.insertTradingAnalysis(analysis)
        return analysis
    }
}

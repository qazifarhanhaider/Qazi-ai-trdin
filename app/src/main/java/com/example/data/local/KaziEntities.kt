package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "conversation_messages")
data class ConversationMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user", "assistant", "system"
    val content: String,
    val languageTag: String = "ur",
    val actionSummary: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "ai_memories")
data class AiMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memoryKey: String,
    val memoryValue: String,
    val category: String = "preference",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "trading_analyses")
data class TradingAnalysisEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val assetLabel: String,
    val timeframe: String,
    val signal: String, // "POSSIBLE_UP", "POSSIBLE_DOWN", "NO_CLEAR_SIGNAL"
    val confidencePercent: Int,
    val candlestickPatterns: String,
    val supportResistance: String,
    val trendDirection: String,
    val movingAverages: String,
    val rsiStatus: String,
    val macdStatus: String,
    val bollingerBands: String,
    val tradingVolume: String,
    val priceAction: String,
    val marketStructure: String,
    val breakoutReversal: String,
    val previousCandles: String,
    val currentCandle: String,
    val availableTimeframes: String,
    val volatility: String,
    val reasonsUrdu: String,
    val risksUrdu: String,
    val sourceType: String, // "SCREEN_CAPTURE", "PHOTO_PICKER"
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "automation_logs")
data class AutomationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val commandText: String,
    val actionType: String,
    val targetApp: String,
    val status: String, // "EXECUTED", "AWAITING_CONFIRMATION", "CANCELLED", "BLOCKED_BY_PERMISSION", "FAILED"
    val details: String,
    val timestamp: Long = System.currentTimeMillis()
)

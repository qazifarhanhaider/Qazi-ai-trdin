package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface KaziDao {

    @Query("SELECT * FROM conversation_messages ORDER BY timestamp ASC LIMIT 120")
    fun observeMessages(): Flow<List<ConversationMessageEntity>>

    @Query("SELECT * FROM conversation_messages ORDER BY timestamp DESC LIMIT 12")
    suspend fun getRecentMessagesOnce(): List<ConversationMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ConversationMessageEntity): Long

    @Query("DELETE FROM conversation_messages")
    suspend fun clearMessages()

    @Query("SELECT * FROM ai_memories ORDER BY updatedAt DESC")
    fun observeMemories(): Flow<List<AiMemoryEntity>>

    @Query("SELECT * FROM ai_memories ORDER BY updatedAt DESC LIMIT 20")
    suspend fun getMemoriesOnce(): List<AiMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: AiMemoryEntity): Long

    @Query("DELETE FROM ai_memories WHERE id = :id")
    suspend fun deleteMemoryById(id: Long)

    @Query("DELETE FROM ai_memories")
    suspend fun clearMemories()

    @Query("SELECT * FROM trading_analyses ORDER BY timestamp DESC LIMIT 50")
    fun observeTradingAnalyses(): Flow<List<TradingAnalysisEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTradingAnalysis(analysis: TradingAnalysisEntity): Long

    @Query("DELETE FROM trading_analyses")
    suspend fun clearTradingAnalyses()

    @Query("SELECT * FROM automation_logs ORDER BY timestamp DESC LIMIT 60")
    fun observeAutomationLogs(): Flow<List<AutomationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAutomationLog(log: AutomationLogEntity): Long

    @Query("DELETE FROM automation_logs")
    suspend fun clearAutomationLogs()
}

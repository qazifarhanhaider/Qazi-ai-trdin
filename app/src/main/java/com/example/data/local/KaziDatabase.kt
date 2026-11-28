package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ConversationMessageEntity::class,
        AiMemoryEntity::class,
        TradingAnalysisEntity::class,
        AutomationLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class KaziDatabase : RoomDatabase() {
    abstract fun kaziDao(): KaziDao

    companion object {
        @Volatile
        private var INSTANCE: KaziDatabase? = null

        fun getInstance(context: Context): KaziDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KaziDatabase::class.java,
                    "kazi_ai_database"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

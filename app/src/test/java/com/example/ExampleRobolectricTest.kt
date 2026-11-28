package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.PrivacyRedactor
import com.example.data.local.AiMemoryEntity
import com.example.data.local.ConversationMessageEntity
import com.example.data.local.KaziDatabase
import com.example.data.local.TradingAnalysisEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches Kazi AI`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Kazi AI", appName)
    }

    @Test
    fun `privacy redactor masks OTP codes and passwords`() {
        val raw = "Your OTP: 482910 and password=mySecret123"
        val redacted = PrivacyRedactor.redactSensitiveText(raw, enabled = true)
        assertFalse(redacted.contains("482910"))
        assertFalse(redacted.contains("mySecret123"))
        assertTrue(redacted.contains("REDACTED"))
    }

    @Test
    fun `room database persists messages memories and trading history`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, KaziDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.kaziDao()
            dao.insertMessage(ConversationMessageEntity(role = "user", content = "Kazi AI WhatsApp کھولو"))
            dao.insertMemory(AiMemoryEntity(memoryKey = "user_name", memoryValue = "فرحان"))
            dao.insertTradingAnalysis(
                TradingAnalysisEntity(
                    assetLabel = "EUR/USD",
                    timeframe = "5s",
                    signal = "NO_CLEAR_SIGNAL",
                    confidencePercent = 40,
                    candlestickPatterns = "Doji consolidation",
                    supportResistance = "Support 1.0840",
                    trendDirection = "Sideways",
                    movingAverages = "اس چارٹ تصویر میں نظر نہیں آ رہا",
                    rsiStatus = "اس چارٹ تصویر میں نظر نہیں آ رہا",
                    macdStatus = "اس چارٹ تصویر میں نظر نہیں آ رہا",
                    bollingerBands = "اس چارٹ تصویر میں نظر نہیں آ رہا",
                    tradingVolume = "اس چارٹ تصویر میں نظر نہیں آ رہا",
                    priceAction = "Small bodies",
                    marketStructure = "Range-bound",
                    breakoutReversal = "No confirmed breakout",
                    previousCandles = "Alternating red/green",
                    currentCandle = "Neutral wick",
                    availableTimeframes = "5s",
                    volatility = "Low",
                    reasonsUrdu = "مارکیٹ واضح سمت میں نہیں ہے۔",
                    risksUrdu = "5 سیکنڈ کی کینڈل کی سمت کی کوئی ضمانت نہیں۔",
                    sourceType = "PHOTO_PICKER"
                )
            )

            assertEquals(1, dao.observeMessages().first().size)
            assertEquals("فرحان", dao.observeMemories().first().first().memoryValue)
            assertEquals("NO_CLEAR_SIGNAL", dao.observeTradingAnalyses().first().first().signal)
        } finally {
            db.close()
        }
    }
}

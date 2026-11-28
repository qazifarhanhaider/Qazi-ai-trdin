package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.AiMemoryEntity
import com.example.data.local.ConversationMessageEntity
import com.example.data.local.TradingAnalysisEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "KaziAiBrain"

enum class PlannedActionType {
    NONE,
    OPEN_APP,
    FIND_CONTACT,
    SEARCH_WHATSAPP,
    PREPARE_WHATSAPP_MESSAGE,
    FIND_ON_SCREEN,
    CLICK_ON_SCREEN,
    SCROLL_DOWN,
    SCROLL_UP,
    TYPE_TEXT,
    PRESS_BACK,
    PRESS_HOME,
    READ_NOTIFICATIONS,
    OPEN_SETTINGS,
    OPEN_WIFI_SETTINGS,
    OPEN_BLUETOOTH_SETTINGS,
    SET_ALARM,
    ANALYZE_SCREEN,
    ANALYZE_TRADING_CHART
}

data class PlannedAction(
    val type: PlannedActionType,
    val target: String = "",
    val payload: String = "",
    val requiresConfirmation: Boolean = false,
    val confirmationPromptUrdu: String = ""
)

data class KaziBrainResponse(
    val replyText: String,
    val spokenText: String,
    val detectedLanguage: String,
    val memoryKey: String = "",
    val memoryValue: String = "",
    val plannedActions: List<PlannedAction> = emptyList()
)

data class ScreenAnalysisResult(
    val answerUrdu: String,
    val spokenSummary: String,
    val detectedEntities: List<String>,
    val highlightTargetText: String
)

class KaziAiBrain {

    private val assistantSchema = Schema.obj(
        properties = mapOf(
            "replyText" to Schema.string(description = "Natural response matching user's language (Urdu script, English, or Roman Urdu). Never pretend an unconfirmed message was already sent."),
            "spokenText" to Schema.string(description = "Concise, natural TTS-friendly spoken version of the reply."),
            "detectedLanguage" to Schema.enumeration(
                values = listOf("ur", "en", "roman-ur"),
                description = "Detected language of the user's request"
            ),
            "memoryKey" to Schema.string(description = "Optional short fact key to remember (e.g. user_name, favorite_contact), or empty string."),
            "memoryValue" to Schema.string(description = "Optional fact value to remember (e.g. Farhan), or empty string."),
            "plannedActions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "type" to Schema.enumeration(
                            values = PlannedActionType.entries.map { it.name },
                            description = "Android action to perform"
                        ),
                        "target" to Schema.string(description = "App name, contact name, screen text target, or setting name"),
                        "payload" to Schema.string(description = "Message body, search query, text to type, or alarm time HH:mm"),
                        "requiresConfirmation" to Schema.boolean(description = "MUST be true for sending WhatsApp messages, calling, or sensitive device actions"),
                        "confirmationPromptUrdu" to Schema.string(description = "Clear Urdu confirmation prompt before executing sensitive action")
                    )
                ),
                description = "Ordered list of device actions to execute"
            )
        )
    )

    private val screenAnalysisSchema = Schema.obj(
        properties = mapOf(
            "answerUrdu" to Schema.string(description = "Accurate, clear answer in Urdu (or user's language) describing only what is truly observed on the screen."),
            "spokenSummary" to Schema.string(description = "Brief TTS summary of findings."),
            "detectedEntities" to Schema.array(
                items = Schema.string(),
                description = "Contacts, phone numbers, buttons, or key items genuinely visible on screen"
            ),
            "highlightTargetText" to Schema.string(description = "Exact visible label or name to highlight on screen, or empty string if none")
        )
    )

    private val tradingSchema = Schema.obj(
        properties = mapOf(
            "assetLabel" to Schema.string(description = "Detected asset/pair name visible in the chart, or 'نامعلوم اثاثہ (Chart)' if unreadable"),
            "visibleTimeframe" to Schema.string(description = "Timeframe visible on chart or provided hint"),
            "signal" to Schema.enumeration(
                values = listOf("POSSIBLE_UP", "POSSIBLE_DOWN", "NO_CLEAR_SIGNAL"),
                description = "Probabilistic directional bias only, NEVER guaranteed"
            ),
            "confidencePercent" to Schema.integer(description = "Honest confidence 0..100; use <=45 when chart is noisy or unclear"),
            "candlestickPatterns" to Schema.string(),
            "supportResistance" to Schema.string(),
            "trendDirection" to Schema.string(),
            "movingAverages" to Schema.string(),
            "rsiStatus" to Schema.string(),
            "macdStatus" to Schema.string(),
            "bollingerBands" to Schema.string(),
            "tradingVolume" to Schema.string(),
            "priceAction" to Schema.string(),
            "marketStructure" to Schema.string(),
            "breakoutReversal" to Schema.string(),
            "previousCandles" to Schema.string(),
            "currentCandle" to Schema.string(),
            "availableTimeframes" to Schema.string(),
            "volatility" to Schema.string(),
            "reasonsUrdu" to Schema.string(description = "Clear Urdu explanation of observed evidence"),
            "risksUrdu" to Schema.string(description = "Clear Urdu warning of risks, false breakouts, and 5-second candle randomness")
        )
    )

    private val assistantModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.35f
                responseMimeType = "application/json"
                responseSchema = assistantSchema
            }
        )
    }

    private val screenVisionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.2f
                responseMimeType = "application/json"
                responseSchema = screenAnalysisSchema
            }
        )
    }

    private val tradingVisionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.15f
                responseMimeType = "application/json"
                responseSchema = tradingSchema
            }
        )
    }

    suspend fun processAssistantTurn(
        userPrompt: String,
        recentMessages: List<ConversationMessageEntity>,
        memories: List<AiMemoryEntity>,
        currentAppPackage: String,
        screenTextSummary: String,
        screenBitmap: Bitmap? = null,
        requireConfirmBeforeSend: Boolean = true
    ): KaziBrainResponse {
        val memoryContext = if (memories.isEmpty()) {
            "No saved user memories yet."
        } else {
            memories.joinToString("\n") { "- ${it.memoryKey}: ${it.memoryValue}" }
        }

        val historyContext = if (recentMessages.isEmpty()) {
            "No prior turns."
        } else {
            recentMessages.reversed().joinToString("\n") { "${it.role.uppercase()}: ${it.content}" }
        }

        val systemInstruction = """
            You are Kazi AI (کازی اے آئی), an intelligent, honest, security-first Android Voice Personal Assistant.
            Languages: You fluently understand and reply in Urdu (اردو), English, and Roman Urdu, matching the user's language naturally.
            
            STRICT SAFETY & HONESTY RULES:
            1. NEVER claim you already sent a WhatsApp message, SMS, or executed a financial trade unless confirmed. If the user asks to send a WhatsApp message, plan PREPARE_WHATSAPP_MESSAGE with requiresConfirmation=${requireConfirmBeforeSend} and ask in Urdu e.g. "یہ میسج بھیجنے کے لیے تیار ہے، کیا بھیج دوں؟".
            2. NEVER fabricate phone numbers, notifications, or live market data. Only reference what is in memory, contacts, notifications, or screen context.
            3. You cannot execute trades or financial transactions. Refuse auto-trading politely.
            4. Android 10+ does not allow third-party apps to toggle Wi-Fi or Bluetooth silently in background; for Wi-Fi/Bluetooth commands, use OPEN_WIFI_SETTINGS / OPEN_BLUETOOTH_SETTINGS and clearly explain that the system settings panel is being opened.
            5. If the user asks about what is currently on screen ("اسکرین دیکھو", "Analyze کرو", "فرحان کا نمبر کہاں ہے"), use ANALYZE_SCREEN or FIND_ON_SCREEN.
            6. If the user asks to analyze a trading chart ("اس چارٹ کو Analyze کرو", "اگلی 5 سیکنڈ کی کینڈل"), use ANALYZE_TRADING_CHART.
            7. If user reveals personal preference or name (e.g., "میرا نام فرحان ہے"), populate memoryKey & memoryValue.

            Saved AI Memories:
            $memoryContext

            Recent Conversation:
            $historyContext

            Active Foreground Package: $currentAppPackage
            Visible Screen Context (privacy-redacted):
            ${screenTextSummary.ifBlank { "Accessibility screen tree not currently attached." }}
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) {
                if (screenBitmap != null) {
                    assistantModel.generateContent(
                        content {
                            text(systemInstruction)
                            image(screenBitmap)
                            text("User command: $userPrompt")
                        }
                    )
                } else {
                    assistantModel.generateContent("$systemInstruction\n\nUser command: $userPrompt")
                }
            }

            val rawJson = response.text ?: throw IllegalStateException("AI returned empty response.")
            val json = JSONObject(rawJson)
            val actionsJson = json.optJSONArray("plannedActions")
            val actions = buildList {
                if (actionsJson != null) {
                    for (i in 0 until actionsJson.length()) {
                        val obj = actionsJson.getJSONObject(i)
                        val typeStr = obj.optString("type", "NONE")
                        val actionType = PlannedActionType.entries.firstOrNull { it.name == typeStr }
                            ?: PlannedActionType.NONE
                        val mustConfirm = obj.optBoolean("requiresConfirmation", false) ||
                            (requireConfirmBeforeSend && actionType == PlannedActionType.PREPARE_WHATSAPP_MESSAGE)
                        add(
                            PlannedAction(
                                type = actionType,
                                target = obj.optString("target", ""),
                                payload = obj.optString("payload", ""),
                                requiresConfirmation = mustConfirm,
                                confirmationPromptUrdu = obj.optString("confirmationPromptUrdu", "")
                            )
                        )
                    }
                }
            }

            KaziBrainResponse(
                replyText = json.optString("replyText"),
                spokenText = json.optString("spokenText").ifBlank { json.optString("replyText") },
                detectedLanguage = json.optString("detectedLanguage", "ur"),
                memoryKey = json.optString("memoryKey", ""),
                memoryValue = json.optString("memoryValue", ""),
                plannedActions = actions
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Assistant inference timed out", e)
            throw IllegalStateException("جواب موصول ہونے میں 60 سیکنڈ سے زیادہ وقت لگا۔ براہِ کرم دوبارہ کوشش کریں۔", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Assistant inference failed", e)
            throw e
        }
    }

    suspend fun analyzeScreenForQuery(
        query: String,
        screenBitmap: Bitmap?,
        screenTextSummary: String
    ): ScreenAnalysisResult {
        val prompt = """
            You are Kazi AI Screen Vision Analyzer.
            Analyze the provided Android screen screenshot and/or Accessibility UI text tree to answer the user's request accurately.
            STRICT RULES:
            - Only report contacts, numbers, chats, buttons, or details that are genuinely visible in the image or Accessibility text.
            - Never invent or guess hidden phone numbers or messages.
            - If the user asks where a contact or button is, return its exact visible label in `highlightTargetText`.
            - Respond naturally in Urdu (with English terms where helpful).

            Accessibility Screen Nodes:
            ${screenTextSummary.ifBlank { "No accessibility nodes available." }}

            User Request: $query
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) {
                if (screenBitmap != null) {
                    screenVisionModel.generateContent(
                        content {
                            image(screenBitmap)
                            text(prompt)
                        }
                    )
                } else {
                    screenVisionModel.generateContent(prompt)
                }
            }
            val raw = response.text ?: throw IllegalStateException("Screen analysis returned empty response.")
            val json = JSONObject(raw)
            val entitiesArray = json.optJSONArray("detectedEntities")
            val entities = buildList {
                if (entitiesArray != null) {
                    for (i in 0 until entitiesArray.length()) {
                        add(entitiesArray.optString(i))
                    }
                }
            }
            ScreenAnalysisResult(
                answerUrdu = json.optString("answerUrdu"),
                spokenSummary = json.optString("spokenSummary").ifBlank { json.optString("answerUrdu") },
                detectedEntities = entities,
                highlightTargetText = json.optString("highlightTargetText", "")
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Screen analysis timed out", e)
            throw IllegalStateException("اسکرین تجزیہ کا وقت ختم ہو گیا۔ دوبارہ کوشش کریں۔", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Screen analysis failed", e)
            throw e
        }
    }

    suspend fun analyzeTradingChart(
        chartBitmap: Bitmap,
        userQuestion: String,
        timeframeHint: String,
        sourceType: String
    ): TradingAnalysisEntity {
        val prompt = """
            You are Kazi AI Trading Chart Technical Analyst.
            Examine ONLY the provided trading chart image carefully across all 15 technical dimensions.
            User Question: $userQuestion
            User Timeframe Hint: $timeframeHint

            CRITICAL HONESTY & COMPLIANCE RULES:
            1. NEVER fabricate RSI, MACD, Moving Average values, volume numbers, or prices that are NOT visibly shown in the chart image.
            2. If an indicator (e.g., RSI, MACD, Bollinger Bands, Volume, Moving Averages) is NOT drawn on the chart image, explicitly write in Urdu: "اس چارٹ تصویر میں یہ انڈیکیٹر موجود نہیں / نظر نہیں آ رہا" for that field.
            3. NEVER guarantee the next 5-second candle direction! 5-second candles have high noise and randomness.
            4. Classify `signal` strictly as one of: POSSIBLE_UP (ممکنہ Up), POSSIBLE_DOWN (ممکنہ Down), or NO_CLEAR_SIGNAL (کوئی واضح سگنل نہیں).
            5. Include honest `confidencePercent` (0-100), clear Urdu reasons based strictly on visible candles/levels, and clear Urdu risk warnings.
            6. Fill all 15 fields in clear Urdu with standard technical terms.
        """.trimIndent()

        return try {
            val response = withTimeout(60_000L) {
                tradingVisionModel.generateContent(
                    content {
                        image(chartBitmap)
                        text(prompt)
                    }
                )
            }
            val raw = response.text ?: throw IllegalStateException("Trading analysis returned empty output.")
            val json = JSONObject(raw)
            TradingAnalysisEntity(
                assetLabel = json.optString("assetLabel", "Chart"),
                timeframe = json.optString("visibleTimeframe", timeframeHint),
                signal = json.optString("signal", "NO_CLEAR_SIGNAL"),
                confidencePercent = json.optInt("confidencePercent", 35).coerceIn(0, 100),
                candlestickPatterns = json.optString("candlestickPatterns"),
                supportResistance = json.optString("supportResistance"),
                trendDirection = json.optString("trendDirection"),
                movingAverages = json.optString("movingAverages"),
                rsiStatus = json.optString("rsiStatus"),
                macdStatus = json.optString("macdStatus"),
                bollingerBands = json.optString("bollingerBands"),
                tradingVolume = json.optString("tradingVolume"),
                priceAction = json.optString("priceAction"),
                marketStructure = json.optString("marketStructure"),
                breakoutReversal = json.optString("breakoutReversal"),
                previousCandles = json.optString("previousCandles"),
                currentCandle = json.optString("currentCandle"),
                availableTimeframes = json.optString("availableTimeframes"),
                volatility = json.optString("volatility"),
                reasonsUrdu = json.optString("reasonsUrdu"),
                risksUrdu = json.optString("risksUrdu"),
                sourceType = sourceType,
                timestamp = System.currentTimeMillis()
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Trading chart analysis timed out", e)
            throw IllegalStateException("چارٹ تجزیہ 60 سیکنڈ میں مکمل نہ ہو سکا۔ دوبارہ کوشش کریں۔", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Trading chart analysis failed", e)
            throw e
        }
    }
}

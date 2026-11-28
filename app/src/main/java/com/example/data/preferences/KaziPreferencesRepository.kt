package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kaziDataStore: DataStore<Preferences> by preferencesDataStore(name = "kazi_settings")

enum class VoiceLanguageMode(val code: String, val labelUrdu: String, val speechLocale: String) {
    AUTO("auto", "خودکار (اردو + English)", "ur-PK"),
    URDU("ur", "اردو (Urdu)", "ur-PK"),
    ENGLISH("en", "English", "en-US"),
    ROMAN_URDU("roman-ur", "Roman Urdu", "en-PK")
}

data class KaziSettings(
    val wakeWordEnabled: Boolean = true,
    val wakeWordPhrase: String = "Kazi AI",
    val voiceLanguage: VoiceLanguageMode = VoiceLanguageMode.AUTO,
    val ttsEnabled: Boolean = true,
    val ttsSpeechRate: Float = 1.0f,
    val continuousConversation: Boolean = true,
    val floatingIconEnabled: Boolean = false,
    val requireConfirmationBeforeSend: Boolean = true,
    val privacyRedactSensitive: Boolean = true,
    val defaultTradingTimeframe: String = "5s / 1m"
)

class KaziPreferencesRepository(private val context: Context) {

    private object Keys {
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val WAKE_WORD_PHRASE = stringPreferencesKey("wake_word_phrase")
        val VOICE_LANGUAGE = stringPreferencesKey("voice_language")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val TTS_SPEECH_RATE = floatPreferencesKey("tts_speech_rate")
        val CONTINUOUS_CONVERSATION = booleanPreferencesKey("continuous_conversation")
        val FLOATING_ICON_ENABLED = booleanPreferencesKey("floating_icon_enabled")
        val REQUIRE_CONFIRMATION_SEND = booleanPreferencesKey("require_confirmation_send")
        val PRIVACY_REDACT_SENSITIVE = booleanPreferencesKey("privacy_redact_sensitive")
        val DEFAULT_TRADING_TIMEFRAME = stringPreferencesKey("default_trading_timeframe")
    }

    val settingsFlow: Flow<KaziSettings> = context.kaziDataStore.data.map { prefs ->
        val langCode = prefs[Keys.VOICE_LANGUAGE] ?: VoiceLanguageMode.AUTO.code
        val lang = VoiceLanguageMode.entries.firstOrNull { it.code == langCode } ?: VoiceLanguageMode.AUTO
        KaziSettings(
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: true,
            wakeWordPhrase = prefs[Keys.WAKE_WORD_PHRASE] ?: "Kazi AI",
            voiceLanguage = lang,
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            ttsSpeechRate = prefs[Keys.TTS_SPEECH_RATE] ?: 1.0f,
            continuousConversation = prefs[Keys.CONTINUOUS_CONVERSATION] ?: true,
            floatingIconEnabled = prefs[Keys.FLOATING_ICON_ENABLED] ?: false,
            requireConfirmationBeforeSend = prefs[Keys.REQUIRE_CONFIRMATION_SEND] ?: true,
            privacyRedactSensitive = prefs[Keys.PRIVACY_REDACT_SENSITIVE] ?: true,
            defaultTradingTimeframe = prefs[Keys.DEFAULT_TRADING_TIMEFRAME] ?: "5s / 1m"
        )
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.kaziDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setVoiceLanguage(mode: VoiceLanguageMode) {
        context.kaziDataStore.edit { it[Keys.VOICE_LANGUAGE] = mode.code }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.kaziDataStore.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    suspend fun setTtsSpeechRate(rate: Float) {
        context.kaziDataStore.edit { it[Keys.TTS_SPEECH_RATE] = rate.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setContinuousConversation(enabled: Boolean) {
        context.kaziDataStore.edit { it[Keys.CONTINUOUS_CONVERSATION] = enabled }
    }

    suspend fun setFloatingIconEnabled(enabled: Boolean) {
        context.kaziDataStore.edit { it[Keys.FLOATING_ICON_ENABLED] = enabled }
    }

    suspend fun setRequireConfirmationBeforeSend(enabled: Boolean) {
        context.kaziDataStore.edit { it[Keys.REQUIRE_CONFIRMATION_SEND] = enabled }
    }

    suspend fun setPrivacyRedactSensitive(enabled: Boolean) {
        context.kaziDataStore.edit { it[Keys.PRIVACY_REDACT_SENSITIVE] = enabled }
    }

    suspend fun setDefaultTradingTimeframe(timeframe: String) {
        context.kaziDataStore.edit { it[Keys.DEFAULT_TRADING_TIMEFRAME] = timeframe }
    }
}

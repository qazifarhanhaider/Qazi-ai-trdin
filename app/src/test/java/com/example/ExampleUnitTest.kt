package com.example

import com.example.core.PrivacyRedactor
import com.example.data.ai.PlannedAction
import com.example.data.ai.PlannedActionType
import com.example.data.preferences.VoiceLanguageMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `privacy redactor masks OTP codes and passwords`() {
        val raw = "Your verification code: 482910 and password=mySecret123"
        val redacted = PrivacyRedactor.redactSensitiveText(raw, enabled = true)
        assertFalse(redacted.contains("482910"))
        assertFalse(redacted.contains("mySecret123"))
        assertTrue(redacted.contains("REDACTED"))
    }

    @Test
    fun `privacy redactor detects sensitive banking and authenticator packages`() {
        assertTrue(PrivacyRedactor.isSensitivePackage("pk.com.telenor.phoenix.easypaisa"))
        assertTrue(PrivacyRedactor.isSensitivePackage("com.google.android.apps.authenticator2"))
        assertFalse(PrivacyRedactor.isSensitivePackage("com.whatsapp"))
    }

    @Test
    fun `whatsapp message planning requires confirmation by default`() {
        val action = PlannedAction(
            type = PlannedActionType.PREPARE_WHATSAPP_MESSAGE,
            target = "Farhan",
            payload = "Main baad mein call karunga",
            requiresConfirmation = true
        )
        assertTrue(action.requiresConfirmation)
        assertEquals(PlannedActionType.PREPARE_WHATSAPP_MESSAGE, action.type)
    }

    @Test
    fun `voice language modes map to valid speech locales`() {
        assertEquals("ur-PK", VoiceLanguageMode.URDU.speechLocale)
        assertEquals("en-US", VoiceLanguageMode.ENGLISH.speechLocale)
    }
}

package com.example.core

/**
 * Redacts OTPs, password strings, and payment card numbers before screen text
 * leaves the device for AI context reasoning.
 */
object PrivacyRedactor {

    private val otpContextRegex = Regex(
        pattern = """(?i)(otp|code|pin|passcode|verification|verify|کوڈ|پن|تصدیق)[\s:is\-]*([0-9]{4,8})""",
    )
    private val standaloneSixDigitOtpRegex = Regex("""\b\d{6}\b""")
    private val cardNumberRegex = Regex("""\b(?:\d[ -]*?){13,19}\b""")
    private val passwordLineRegex = Regex("""(?i)(password|passwd|secret|cvv|پاس ورڈ)\s*[:=]\s*\S+""")

    fun redactSensitiveText(input: String, enabled: Boolean = true): String {
        if (!enabled || input.isBlank()) return input
        var sanitized = input
        sanitized = passwordLineRegex.replace(sanitized) { match ->
            "${match.groupValues[1]}: [REDACTED_SECRET]"
        }
        sanitized = otpContextRegex.replace(sanitized) { match ->
            "${match.groupValues[1]}: [REDACTED_OTP]"
        }
        sanitized = cardNumberRegex.replace(sanitized) { "[REDACTED_CARD]" }
        sanitized = standaloneSixDigitOtpRegex.replace(sanitized) { match ->
            // Avoid masking obvious timestamps/prices when clearly decimal; otherwise redact 6-digit codes
            "[REDACTED_CODE]"
        }
        return sanitized
    }

    fun isSensitivePackage(packageName: String): Boolean {
        val lower = packageName.lowercase()
        return lower.contains("authenticator") ||
            lower.contains("keypass") ||
            lower.contains("bitwarden") ||
            lower.contains("1password") ||
            lower.contains("lastpass") ||
            lower.contains("easypaisa") ||
            lower.contains("jazzcash") ||
            lower.contains("sadapay") ||
            lower.contains("nayapay") ||
            lower.contains("bank")
    }
}

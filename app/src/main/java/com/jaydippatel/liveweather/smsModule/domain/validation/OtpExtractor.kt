package com.jaydippatel.liveweather.smsModule.domain.validation

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OtpExtractor @Inject constructor() {

    fun extractOtp(body: String): String? {
        if (body.isBlank()) return null
        val lower = body.lowercase()
        val hasKeyword = OTP_KEYWORDS.any { lower.contains(it) }
        if (!hasKeyword) return null

        val explicitMatch = EXPLICIT_CODE_REGEX.find(body)?.groupValues?.getOrNull(1)
        if (explicitMatch != null) return explicitMatch

        return GENERIC_CODE_REGEX.findAll(body)
            .map { it.value }
            .firstOrNull { candidate ->
                candidate.length in 4..8 && !isLikelyYear(candidate)
            }
    }

    private fun isLikelyYear(token: String): Boolean {
        if (token.length != 4) return false
        val year = token.toIntOrNull() ?: return false
        return year in 1900..2099
    }

    private companion object {
        val OTP_KEYWORDS = listOf(
            "otp", "code", "pin", "verification", "verify", "passcode", "auth", "2fa", "security"
        )
        val EXPLICIT_CODE_REGEX = Regex(
            pattern = "(?:otp|code|pin|passcode|verification)\\s*(?:is|:|-)?\\s*(\\d{4,8})\\b",
            option = RegexOption.IGNORE_CASE
        )
        val GENERIC_CODE_REGEX = Regex("\\b\\d{4,8}\\b")
    }
}

package com.jaydippatel.liveweather.smsModule.domain.validation

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SenderReplyabilityChecker @Inject constructor() {

    fun canReply(address: String): Boolean = !isNoReplySender(address)

    fun isNoReplySender(address: String): Boolean {
        val clean = address.trim()
        if (clean.isEmpty()) return false
        if (clean.any { it.isLetter() }) return true
        if (clean.contains("-")) return true

        val digitsOnly = clean.replace("+", "").replace(" ", "")
        if (digitsOnly.length in SHORT_CODE_MIN_DIGITS..SHORT_CODE_MAX_DIGITS &&
            digitsOnly.all { it.isDigit() }
        ) {
            return true
        }

        val upper = clean.uppercase()
        return NO_REPLY_KEYWORDS.any { upper.contains(it) }
    }

    private companion object {
        const val SHORT_CODE_MIN_DIGITS = 3
        const val SHORT_CODE_MAX_DIGITS = 6
        val NO_REPLY_KEYWORDS = listOf(
            "OTP", "INFO", "ALERT", "VERIFY", "BANK", "NOREPLY", "NO-REPLY", "NOTICE", "CODE"
        )
    }
}

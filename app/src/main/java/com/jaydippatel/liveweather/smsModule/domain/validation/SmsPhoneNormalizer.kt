package com.jaydippatel.liveweather.smsModule.domain.validation

object SmsPhoneNormalizer {

    fun normalize(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val digits = trimmed.filter { it.isDigit() }
        return if (digits.length > 10) digits.takeLast(10) else digits.ifEmpty { trimmed }
    }
}

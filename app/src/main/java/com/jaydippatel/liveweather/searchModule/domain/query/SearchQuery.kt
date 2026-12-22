package com.jaydippatel.liveweather.searchModule.domain.query

import com.jaydippatel.liveweather.searchModule.core.SearchConstants

data class SearchQuery(
    val raw: String,
    val text: String,
    val escapedLike: String,
    val digits: String,
    val isPhoneLike: Boolean
) {
    val isEmpty: Boolean get() = text.isEmpty()

    companion object {
        fun parse(raw: String): SearchQuery {
            val text = raw.trim().replace(WHITESPACE, " ")
            val digits = text.filter { it.isDigit() }
            val phoneLike = digits.length >= SearchConstants.MIN_PHONE_DIGITS &&
                text.all { it.isDigit() || it in PHONE_PUNCTUATION }
            return SearchQuery(
                raw = raw,
                text = text,
                escapedLike = escapeLike(text),
                digits = digits,
                isPhoneLike = phoneLike
            )
        }

        fun escapeLike(value: String): String {
            return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_")
        }

        fun normalizePhone(raw: String): String {
            val digits = raw.filter { it.isDigit() }
            return if (digits.length > 10) digits.takeLast(10) else digits
        }

        private val WHITESPACE = Regex("\\s+")
        private val PHONE_PUNCTUATION = setOf('+', '-', '(', ')', '.', '/', ' ')
    }
}

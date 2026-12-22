package com.jaydippatel.liveweather.searchModule.domain.query

object SearchRanker {

    fun score(query: SearchQuery, vararg fields: String?): Int {
        var best = NO_MATCH
        for (field in fields) {
            val value = field?.trim().orEmpty()
            if (value.isEmpty()) continue
            best = minOf(best, scoreField(query, value))
        }
        return best
    }

    fun matches(query: SearchQuery, vararg fields: String?): Boolean =
        score(query, *fields) != NO_MATCH

    private fun scoreField(query: SearchQuery, field: String): Int {
        if (field.equals(query.text, ignoreCase = true)) return EXACT
        if (field.startsWith(query.text, ignoreCase = true)) return PREFIX
        if (field.contains(query.text, ignoreCase = true)) return CONTAINS
        if (query.digits.length >= 3) {
            val fieldDigits = field.filter { it.isDigit() }
            val queryKey = SearchQuery.normalizePhone(query.digits)
            val fieldKey = SearchQuery.normalizePhone(fieldDigits)
            if (queryKey.isNotEmpty() && fieldKey == queryKey) return EXACT
            if (query.digits.isNotEmpty() && fieldDigits.contains(query.digits)) return PHONE
            if (queryKey.isNotEmpty() && fieldKey.contains(queryKey)) return PHONE
        }
        return NO_MATCH
    }

    const val EXACT = 0
    const val PREFIX = 1
    const val CONTAINS = 2
    const val PHONE = 3
    const val NO_MATCH = 99
}

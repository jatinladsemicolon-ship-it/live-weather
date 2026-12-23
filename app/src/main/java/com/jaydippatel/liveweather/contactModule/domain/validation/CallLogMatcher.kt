package com.jaydippatel.liveweather.contactModule.domain.validation

import com.jaydippatel.liveweather.contactModule.core.PhoneNumberNormalizer
import com.jaydippatel.liveweather.contactModule.domain.model.CallLogEntry
import kotlin.math.abs

object CallLogMatcher {
    private const val SLACK_MILLIS = 12_000L
    private const val ZERO_DURATION_SLACK_MILLIS = 60_000L

    fun matches(
        entry: CallLogEntry,
        number: String,
        timestampMillis: Long,
        durationSeconds: Long
    ): Boolean {
        if (!PhoneNumberNormalizer.areEqual(entry.number, number)) return false
        val durationMs = durationSeconds.coerceAtLeast(0L) * 1_000L
        val startSlack = if (durationSeconds <= 0L) ZERO_DURATION_SLACK_MILLIS else SLACK_MILLIS
        val callEnd = timestampMillis + durationMs
        val entryEnd = entry.timestampMillis + entry.durationSeconds.coerceAtLeast(0L) * 1_000L
        val startClose = abs(entry.timestampMillis - timestampMillis) <= startSlack
        val endClose = abs(entry.timestampMillis - callEnd) <= SLACK_MILLIS
        val entryEndClose = abs(entryEnd - callEnd) <= SLACK_MILLIS
        return startClose || endClose || entryEndClose
    }
}

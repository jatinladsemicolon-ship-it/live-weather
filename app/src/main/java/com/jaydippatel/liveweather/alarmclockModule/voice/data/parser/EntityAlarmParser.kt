package com.jaydippatel.liveweather.alarmclockModule.voice.data.parser

import com.jaydippatel.liveweather.alarmclockModule.voice.data.parser.packs.EnglishPack
import com.jaydippatel.liveweather.alarmclockModule.voice.data.parser.packs.HindiPack
import com.jaydippatel.liveweather.alarmclockModule.voice.data.parser.packs.HinglishPack
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.AlarmDraft
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.AmPm
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.LanguagePack
import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.Relative
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.VoiceAlarmParser
import javax.inject.Inject

class EntityAlarmParser @Inject constructor(
    private val detector: LanguageDetector
) : VoiceAlarmParser {

    private val allPacks: List<LanguagePack> = listOf(EnglishPack, HindiPack, HinglishPack)

    override fun parse(text: String): AlarmDraft {
        if (text.isBlank()) return AlarmDraft(confidence = 0f)
        val primary = detector.detect(text)
        val normalized = Normalizer.normalize(text, primary)
        val merged = mergedVocab()

        var working = normalized
        val amPm = extractAmPm(working, merged.amPm)
        val relative = extractRelative(working, merged.relative)
        val days = extractDays(working, merged.days)
        working = stripKnownPhrases(working, merged)

        var (hour, minute) = extractTime(working, merged.numbers)
        if (hour == null && containsWord(normalized, "noon")) {
            hour = 12
            minute = 0
        }
        val label = extractLabel(working, merged)

        val hasTime = hour != null
        val confidence = when {
            hasTime && minute != null && amPm != null -> 0.95f
            hasTime && (minute != null || amPm != null) -> 0.85f
            hasTime -> 0.7f
            else -> 0.2f
        }
        return AlarmDraft(
            hour = if (hasTime) hour else null,
            minute = if (hasTime) minute ?: 0 else null,
            amPm = amPm ?: inferAmPm(hour),
            repeatDays = days,
            isTomorrow = relative == Relative.TOMORROW,
            label = label,
            confidence = confidence
        ).let { draft ->
            if (relative == Relative.DAILY) {
                draft.copy(repeatDays = Alarm.EVERY_DAY)
            } else {
                draft
            }
        }
    }

    private fun inferAmPm(hour: Int?): AmPm? {
        if (hour == null) return null
        if (hour == 0 || hour in 13..23) return if (hour < 12) AmPm.AM else AmPm.PM
        return null
    }

    private data class MergedVocab(
        val numbers: Map<String, Int>,
        val amPm: Map<String, AmPm>,
        val days: Map<String, Set<Int>>,
        val relative: Map<String, Relative>,
        val fillers: Set<String>
    )

    private fun mergedVocab(): MergedVocab {
        val numbers = mutableMapOf<String, Int>()
        val amPm = mutableMapOf<String, AmPm>()
        val days = mutableMapOf<String, Set<Int>>()
        val relative = mutableMapOf<String, Relative>()
        val fillers = mutableSetOf<String>()
        allPacks.forEach { pack ->
            numbers.putAll(pack.numberWords())
            amPm.putAll(pack.amPmWords())
            days.putAll(pack.dayWords())
            relative.putAll(pack.relativeWords())
            fillers.addAll(pack.fillerWords())
        }
        return MergedVocab(numbers, amPm, days, relative, fillers)
    }

    private fun extractAmPm(text: String, map: Map<String, AmPm>): AmPm? {
        val lowered = text.lowercase()
        Regex("""\bp[\s.]*m\.?\b""").find(lowered)?.let { return AmPm.PM }
        Regex("""(?<=\d)\s*p[\s.]*m\.?\b""").find(lowered)?.let { return AmPm.PM }
        Regex("""\ba[\s.]*m\.?\b""").find(lowered)?.let { return AmPm.AM }
        Regex("""(?<=\d)\s*a[\s.]*m\.?\b""").find(lowered)?.let { return AmPm.AM }
        map.entries.sortedByDescending { it.key.length }.forEach { (word, value) ->
            if (containsWord(text, word)) return value
        }
        return null
    }

    private fun extractRelative(text: String, map: Map<String, Relative>): Relative? {
        map.entries.sortedByDescending { it.key.length }.forEach { (word, value) ->
            if (containsWord(text, word)) return value
        }
        return null
    }

    private fun extractDays(text: String, map: Map<String, Set<Int>>): Set<Int> {
        val days = mutableSetOf<Int>()
        map.entries.sortedByDescending { it.key.length }.forEach { (word, value) ->
            if (containsWord(text, word)) days.addAll(value)
        }
        return days
    }

    private fun stripKnownPhrases(text: String, vocab: MergedVocab): String {
        var result = text
        (vocab.amPm.keys + vocab.relative.keys + vocab.days.keys + vocab.fillers)
            .sortedByDescending { it.length }
            .forEach { phrase ->
                result = result.replace(Regex("(?i)(?<![\\p{L}\\p{N}])${Regex.escape(phrase)}(?![\\p{L}\\p{N}])"), " ")
            }
        return result.replace(Regex("\\s+"), " ").trim()
    }

    private fun extractTime(text: String, numbers: Map<String, Int>): Pair<Int?, Int?> {
        Regex("(\\d{1,2})\\s*:\\s*(\\d{2})").find(text)?.let { match ->
            val h = match.groupValues[1].toInt()
            val m = match.groupValues[2].toInt()
            if (h in 0..23 && m in 0..59) return h to m
        }
        Regex("\\b(\\d{3,4})\\b").find(text)?.let { match ->
            val raw = match.groupValues[1]
            val h = raw.dropLast(2).toInt()
            val m = raw.takeLast(2).toInt()
            if (h in 0..23 && m in 0..59) return h to m
        }
        val tokens = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        val numericTokens = tokens.mapNotNull { tokenToNumber(it, numbers) }
        when {
            numericTokens.size >= 2 -> {
                val h = numericTokens[0]
                val m = numericTokens[1]
                if (h in 0..23 && m in 0..59) return h to m
            }
            numericTokens.size == 1 -> {
                val h = numericTokens[0]
                if (h in 0..23) return h to 0
            }
        }
        val spoken = spokenHourMinute(tokens, numbers)
        if (spoken.first != null) return spoken
        return null to null
    }

    private fun spokenHourMinute(
        tokens: List<String>,
        numbers: Map<String, Int>
    ): Pair<Int?, Int?> {
        val values = tokens.map { tokenToNumber(it, numbers) }
        val hourIndex = values.indexOfFirst { it != null && it in 0..23 }
        if (hourIndex < 0) return null to null
        val hour = values[hourIndex] ?: return null to null
        val rest = values.drop(hourIndex + 1).filterNotNull()
        val minute = when {
            rest.size >= 2 -> rest.take(2).sum().takeIf { it in 0..59 }
            rest.size == 1 -> rest[0].takeIf { it in 0..59 }
            else -> 0
        }
        return hour to minute
    }

    private fun tokenToNumber(token: String, numbers: Map<String, Int>): Int? {
        token.toIntOrNull()?.let { return it }
        return numbers[token.lowercase()]
    }

    private fun extractLabel(text: String, vocab: MergedVocab): String? {
        val leftovers = text.split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .filter { tokenToNumber(it, vocab.numbers) == null }
            .filter { it.lowercase() !in vocab.fillers }
            .filter { !it.all { ch -> ch.isDigit() } }
            .filter { !it.contains(":") }
        if (leftovers.size in 1..3) {
            val joined = leftovers.joinToString(" ")
            if (joined.length in 2..24) return joined
        }
        return null
    }

    private fun containsWord(text: String, phrase: String): Boolean {
        val padded = " ${text.lowercase()} "
        return padded.contains(" ${phrase.lowercase()} ")
    }
}

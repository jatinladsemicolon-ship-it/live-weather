package com.jaydippatel.liveweather.alarmclockModule.voice.data.parser

import com.jaydippatel.liveweather.alarmclockModule.voice.domain.LanguagePack

object Normalizer {

    private val digitMap = mapOf(
        '०' to '0', '१' to '1', '२' to '2', '३' to '3', '४' to '4',
        '५' to '5', '६' to '6', '७' to '7', '८' to '8', '९' to '9'
    )

    fun normalize(text: String, pack: LanguagePack): String {
        var lowered = text.lowercase()
            .map { digitMap[it] ?: it }
            .joinToString("")
        lowered = canonicalizeMeridiem(lowered)
            .replace(Regex("[.,!?']"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        var result = lowered
        pack.relativeWords().keys.sortedByDescending { it.length }.forEach { phrase ->
            result = result.replace(phrase, " $phrase ")
        }
        return result.replace(Regex("\\s+"), " ").trim()
    }

    private fun canonicalizeMeridiem(text: String): String {
        return text
            .replace(Regex("""([ap])\s*\.\s*m\.?"""), "$1m")
            .replace(Regex("""\bp\s+m\b"""), "pm")
            .replace(Regex("""\ba\s+m\b"""), "am")
            .replace(Regex("""(\d)\s*([ap]m)\b"""), "$1 $2")
    }
}

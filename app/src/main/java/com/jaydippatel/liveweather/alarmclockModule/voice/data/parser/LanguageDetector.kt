package com.jaydippatel.liveweather.alarmclockModule.voice.data.parser

import com.jaydippatel.liveweather.alarmclockModule.voice.data.parser.packs.EnglishPack
import com.jaydippatel.liveweather.alarmclockModule.voice.data.parser.packs.HindiPack
import com.jaydippatel.liveweather.alarmclockModule.voice.data.parser.packs.HinglishPack
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.LanguagePack
import javax.inject.Inject

class LanguageDetector @Inject constructor() {
    private val packs: List<LanguagePack> = listOf(EnglishPack, HindiPack, HinglishPack)
    fun detect(text: String): LanguagePack {
        if (text.any { it in '\u0900'..'\u097F' }) return HindiPack
        val lowered = text.lowercase()
        val scores = packs.associateWith { pack ->
            val keys = pack.numberWords().keys + pack.amPmWords().keys +
                pack.dayWords().keys + pack.relativeWords().keys
            keys.count { key -> lowered.contains(key) }
        }
        val hinglishHits = scores[HinglishPack] ?: 0
        val englishHits = scores[EnglishPack] ?: 0
        return when {
            hinglishHits > englishHits -> HinglishPack
            englishHits > 0 -> EnglishPack
            else -> EnglishPack
        }
    }
}

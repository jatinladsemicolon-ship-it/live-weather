package com.jaydippatel.liveweather.alarmclockModule.voice.data.parser.packs

import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.AmPm
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.LanguagePack
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.Relative

object HinglishPack : LanguagePack {
    override val locale: String = "hi-Latn"

    override fun numberWords(): Map<String, Int> = mapOf(
        "ek" to 1, "do" to 2, "teen" to 3, "tin" to 3, "chaar" to 4, "char" to 4,
        "paanch" to 5, "panch" to 5, "chhe" to 6, "che" to 6, "chhah" to 6,
        "saat" to 7, "sat" to 7, "aath" to 8, "ath" to 8, "nau" to 9,
        "das" to 10, "gyarah" to 11, "gyaarah" to 11, "barah" to 12, "baarah" to 12
    )

    override fun amPmWords(): Map<String, AmPm> = mapOf(
        "subah" to AmPm.AM, "subha" to AmPm.AM, "savere" to AmPm.AM, "saverey" to AmPm.AM,
        "shaam" to AmPm.PM, "sham" to AmPm.PM, "raat" to AmPm.PM, "rat" to AmPm.PM,
        "dopahar" to AmPm.PM, "dopahair" to AmPm.PM, "am" to AmPm.AM, "pm" to AmPm.PM
    )

    override fun dayWords(): Map<String, Set<Int>> = mapOf(
        "somvar" to setOf(Alarm.MONDAY),
        "somwaar" to setOf(Alarm.MONDAY),
        "mangalvar" to setOf(Alarm.TUESDAY),
        "mangalwaar" to setOf(Alarm.TUESDAY),
        "budhvar" to setOf(Alarm.WEDNESDAY),
        "budhwaar" to setOf(Alarm.WEDNESDAY),
        "guruvar" to setOf(Alarm.THURSDAY),
        "guruwaar" to setOf(Alarm.THURSDAY),
        "shukravar" to setOf(Alarm.FRIDAY),
        "shukravaar" to setOf(Alarm.FRIDAY),
        "shanivar" to setOf(Alarm.SATURDAY),
        "shanivaar" to setOf(Alarm.SATURDAY),
        "ravivar" to setOf(Alarm.SUNDAY),
        "ravivaar" to setOf(Alarm.SUNDAY)
    )

    override fun relativeWords(): Map<String, Relative> = mapOf(
        "kal" to Relative.TOMORROW,
        "aaj" to Relative.TODAY,
        "roz" to Relative.DAILY,
        "roj" to Relative.DAILY,
        "har roz" to Relative.DAILY,
        "har din" to Relative.DAILY,
        "everyday" to Relative.DAILY
    )

    override fun fillerWords(): List<String> = listOf(
        "ka", "ko", "ke", "ki", "baje", "bajje", "par", "pe", "set", "alarm",
        "lagao", "laga", "please", "wake", "me"
    )
}

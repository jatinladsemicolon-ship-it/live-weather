package com.jaydippatel.liveweather.alarmclockModule.voice.data.parser.packs

import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.AmPm
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.LanguagePack
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.Relative

object EnglishPack : LanguagePack {
    override val locale: String = "en"

    override fun numberWords(): Map<String, Int> = mapOf(
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
        "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
        "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14,
        "fifteen" to 15, "sixteen" to 16, "seventeen" to 17, "eighteen" to 18,
        "nineteen" to 19, "twenty" to 20, "thirty" to 30, "forty" to 40,
        "fifty" to 50, "zero" to 0, "oh" to 0
    )

    override fun amPmWords(): Map<String, AmPm> = mapOf(
        "am" to AmPm.AM, "a.m" to AmPm.AM, "a.m." to AmPm.AM,
        "morning" to AmPm.AM, "in the morning" to AmPm.AM,
        "pm" to AmPm.PM, "p.m" to AmPm.PM, "p.m." to AmPm.PM,
        "evening" to AmPm.PM, "in the evening" to AmPm.PM,
        "night" to AmPm.PM, "at night" to AmPm.PM,
        "afternoon" to AmPm.PM, "in the afternoon" to AmPm.PM,
        "noon" to AmPm.PM
    )

    override fun dayWords(): Map<String, Set<Int>> = mapOf(
        "monday" to setOf(Alarm.MONDAY),
        "tuesday" to setOf(Alarm.TUESDAY),
        "wednesday" to setOf(Alarm.WEDNESDAY),
        "thursday" to setOf(Alarm.THURSDAY),
        "friday" to setOf(Alarm.FRIDAY),
        "saturday" to setOf(Alarm.SATURDAY),
        "sunday" to setOf(Alarm.SUNDAY),
        "weekdays" to Alarm.WEEKDAYS,
        "weekend" to setOf(Alarm.SATURDAY, Alarm.SUNDAY)
    )

    override fun relativeWords(): Map<String, Relative> = mapOf(
        "today" to Relative.TODAY,
        "tomorrow" to Relative.TOMORROW,
        "everyday" to Relative.DAILY,
        "daily" to Relative.DAILY,
        "every day" to Relative.DAILY
    )

    override fun fillerWords(): List<String> = listOf(
        "set", "alarm", "an", "a", "the", "at", "for", "please", "wake", "me", "up",
        "o'clock", "oclock", "clock", "reminder"
    )
}

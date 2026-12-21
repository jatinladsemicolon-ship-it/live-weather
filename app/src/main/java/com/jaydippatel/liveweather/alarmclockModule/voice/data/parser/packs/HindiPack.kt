package com.jaydippatel.liveweather.alarmclockModule.voice.data.parser.packs

import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.AmPm
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.LanguagePack
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.Relative

object HindiPack : LanguagePack {
    override val locale: String = "hi"

    override fun numberWords(): Map<String, Int> = mapOf(
        "एक" to 1, "दो" to 2, "तीन" to 3, "चार" to 4, "पाँच" to 5, "पांच" to 5,
        "छह" to 6, "छे" to 6, "सात" to 7, "आठ" to 8, "नौ" to 9, "दस" to 10,
        "ग्यारह" to 11, "बारह" to 12
    )

    override fun amPmWords(): Map<String, AmPm> = mapOf(
        "सुबह" to AmPm.AM, "सवेरे" to AmPm.AM,
        "शाम" to AmPm.PM, "रात" to AmPm.PM, "दोपहर" to AmPm.PM
    )

    override fun dayWords(): Map<String, Set<Int>> = mapOf(
        "सोमवार" to setOf(Alarm.MONDAY),
        "मंगलवार" to setOf(Alarm.TUESDAY),
        "बुधवार" to setOf(Alarm.WEDNESDAY),
        "गुरुवार" to setOf(Alarm.THURSDAY),
        "शुक्रवार" to setOf(Alarm.FRIDAY),
        "शनिवार" to setOf(Alarm.SATURDAY),
        "रविवार" to setOf(Alarm.SUNDAY)
    )

    override fun relativeWords(): Map<String, Relative> = mapOf(
        "कल" to Relative.TOMORROW,
        "आज" to Relative.TODAY,
        "रोज़" to Relative.DAILY,
        "रोज" to Relative.DAILY,
        "हर रोज़" to Relative.DAILY,
        "हर दिन" to Relative.DAILY
    )

    override fun fillerWords(): List<String> = listOf(
        "का", "को", "के", "की", "बजे", "पर", "पे", "अलार्म", "लगाओ", "लगा"
    )
}

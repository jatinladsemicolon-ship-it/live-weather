package com.jaydippatel.liveweather.alarmclockModule.voice.domain

interface LanguagePack {
    val locale: String
    fun numberWords(): Map<String, Int>
    fun amPmWords(): Map<String, AmPm>
    fun dayWords(): Map<String, Set<Int>>
    fun relativeWords(): Map<String, Relative>
    fun fillerWords(): List<String>
}

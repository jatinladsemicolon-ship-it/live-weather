package com.jaydippatel.liveweather.alarmclockModule.domain.model

data class Alarm(
    val id: Int,
    val title: String,
    val hour: Int,
    val minute: Int,
    val isAm: Boolean,
    val days: Set<Int>,
    val isEnabled: Boolean,
    val isVibrationEnabled: Boolean,
    val snoozeMinutes: Int,
    val ringtoneUri: String,
    val ringtoneName: String
) {
    companion object {
        const val MONDAY = 1
        const val TUESDAY = 2
        const val WEDNESDAY = 3
        const val THURSDAY = 4
        const val FRIDAY = 5
        const val SATURDAY = 6
        const val SUNDAY = 7

        val WEEKDAYS: Set<Int> = setOf(MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY)
        val MON_SAT: Set<Int> = setOf(
            MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY
        )
        val MON_WED: Set<Int> = setOf(MONDAY, TUESDAY, WEDNESDAY)
        val EVERY_DAY: Set<Int> = setOf(
            MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY
        )

        const val SILENT_URI = "silent"
        const val DEFAULT_SNOOZE_MINUTES = 10
        const val NEW_ALARM_ID = -1
    }
}

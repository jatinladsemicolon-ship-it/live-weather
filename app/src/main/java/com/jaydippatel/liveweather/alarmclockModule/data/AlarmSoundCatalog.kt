package com.jaydippatel.liveweather.alarmclockModule.data

import android.content.Context
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.domain.model.AlarmSound
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmSoundCatalog @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun sounds(): List<AlarmSound> {
        val pkg = context.packageName
        fun resource(name: String, resId: Int) = AlarmSound(
            name = name,
            uri = "android.resource://$pkg/$resId"
        )
        return listOf(
            resource("Default (Morning Dew)", R.raw.alarm),
            AlarmSound(name = "Silent", uri = Alarm.SILENT_URI),
            resource("Gentle Delay", R.raw.delay),
            resource("The Giver", R.raw.giver),
            resource("Wind Chimes", R.raw.chimes),
            resource("Galaxy Echo", R.raw.samsung),
            resource("Classic Phone", R.raw.ring_ring),
            resource("Soft Ting", R.raw.ting_ring),
            resource("Standard Ringtone", R.raw.alarm_ringtone),
            resource("Old School Clock", R.raw.alarm_clock_old),
            resource("Modern Clock", R.raw.alarm_clock_2021)
        )
    }

    fun defaultSound(): AlarmSound = sounds().first { it.name == "Default (Morning Dew)" }
}

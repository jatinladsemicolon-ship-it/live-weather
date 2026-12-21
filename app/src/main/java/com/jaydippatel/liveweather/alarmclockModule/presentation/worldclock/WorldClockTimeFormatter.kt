package com.jaydippatel.liveweather.alarmclockModule.presentation.worldclock

import android.content.Context
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.alarmclockModule.domain.model.WorldClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object WorldClockTimeFormatter {

    fun toLocalUi(nowMillis: Long, context: Context): WorldClockUiState {
        val date = Date(nowMillis)
        val localTz = TimeZone.getDefault()
        return WorldClockUiState(
            nowMillis = nowMillis,
            localTimeHourMinute = formatPattern(date, "hh:mm:", localTz.id),
            localSeconds = formatPattern(date, "ss", localTz.id),
            localAmPm = formatPattern(date, "a", localTz.id),
            localTimezone = context.getString(
                R.string.alarm_clock_timezone_wrap,
                localTz.getDisplayName(localTz.inDaylightTime(date), TimeZone.LONG, Locale.getDefault())
            ),
            localDate = formatPattern(date, "EEE, dd MMM", localTz.id)
        )
    }

    fun toItemUi(clock: WorldClock, nowMillis: Long, context: Context): WorldClockItemUi {
        val date = Date(nowMillis)
        return WorldClockItemUi(
            id = clock.id,
            cityLine = context.getString(R.string.alarm_clock_city_country, clock.cityName, clock.country),
            timezoneId = clock.timezoneId,
            timeText = formatPattern(date, "h:mm a", clock.timezoneId),
            dateText = formatPattern(date, "EEE, MMM dd", clock.timezoneId),
            offsetText = formatCompactOffset(nowMillis, clock.timezoneId, context)
        )
    }

    fun formatPattern(date: Date, pattern: String, timezoneId: String): String {
        return SimpleDateFormat(pattern, Locale.getDefault()).apply {
            timeZone = TimeZone.getTimeZone(timezoneId)
        }.format(date)
    }

    fun formatCompactOffset(nowMillis: Long, timezoneId: String, context: Context): String {
        val localTz = TimeZone.getDefault()
        val targetTz = TimeZone.getTimeZone(timezoneId)
        val diffMillis = targetTz.getOffset(nowMillis) - localTz.getOffset(nowMillis)
        if (diffMillis == 0) {
            return context.getString(R.string.alarm_clock_offset_zero)
        }
        val absMillis = kotlin.math.abs(diffMillis)
        val hours = (absMillis / (1000 * 60 * 60)).toInt()
        val minutes = ((absMillis / (1000 * 60)) % 60).toInt()
        val sign = if (diffMillis > 0) "+" else "-"
        return if (minutes == 0) {
            context.getString(R.string.alarm_clock_offset_h, sign, hours)
        } else {
            context.getString(R.string.alarm_clock_offset_hm, sign, hours, minutes)
        }
    }
}

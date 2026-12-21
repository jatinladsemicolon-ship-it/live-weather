package com.jaydippatel.liveweather.alarmclockModule.voice

import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.AlarmDraft
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.AmPm
import com.jaydippatel.liveweather.alarmclockModule.voice.presentation.AlarmDraftMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AlarmDraftMapperTest {

    private val mapper = AlarmDraftMapper()
    private val nowMillis = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 14, 10, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun mapsHourMinuteAndDoesNotLeaveDaysEmpty() {
        val prefill = mapper.toPrefill(
            AlarmDraft(hour = 7, minute = 30, amPm = AmPm.AM, confidence = 0.9f),
            nowMillis
        )
        assertNotNull(prefill)
        assertEquals(7, prefill!!.hour)
        assertEquals(30, prefill.minute)
        assertTrue(prefill.isAm)
        assertTrue(prefill.days.isNotEmpty())
    }

    @Test
    fun tomorrowIsSingleWeekday() {
        val prefill = mapper.toPrefill(
            AlarmDraft(hour = 6, minute = 0, amPm = AmPm.AM, isTomorrow = true, confidence = 0.9f),
            nowMillis
        )
        val tomorrow = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_MONTH, 1)
        }
        val expected = when (tomorrow.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> Alarm.MONDAY
            Calendar.TUESDAY -> Alarm.TUESDAY
            Calendar.WEDNESDAY -> Alarm.WEDNESDAY
            Calendar.THURSDAY -> Alarm.THURSDAY
            Calendar.FRIDAY -> Alarm.FRIDAY
            Calendar.SATURDAY -> Alarm.SATURDAY
            else -> Alarm.SUNDAY
        }
        assertEquals(setOf(expected), prefill!!.days)
    }

    @Test
    fun dailyUsesEveryDay() {
        val prefill = mapper.toPrefill(
            AlarmDraft(
                hour = 6,
                minute = 0,
                amPm = AmPm.AM,
                repeatDays = Alarm.EVERY_DAY,
                confidence = 0.9f
            ),
            nowMillis
        )
        assertEquals(Alarm.EVERY_DAY, prefill!!.days)
    }

    @Test
    fun lowConfidenceSkipsPrefill() {
        val prefill = mapper.toPrefill(AlarmDraft(confidence = 0.2f), nowMillis)
        assertNull(prefill)
    }

    @Test
    fun twentyFourHourMapsToTwelveHourWheel() {
        val prefill = mapper.toPrefill(
            AlarmDraft(hour = 19, minute = 5, confidence = 0.9f),
            nowMillis
        )
        assertEquals(7, prefill!!.hour)
        assertEquals(false, prefill.isAm)
    }

    @Test
    fun spokenPmMapsToPmWheel() {
        val prefill = mapper.toPrefill(
            AlarmDraft(hour = 7, minute = 30, amPm = AmPm.PM, confidence = 0.9f),
            nowMillis
        )
        assertEquals(7, prefill!!.hour)
        assertEquals(false, prefill.isAm)
    }
}

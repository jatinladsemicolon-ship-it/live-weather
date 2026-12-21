package com.jaydippatel.liveweather.calendarModule

import com.jaydippatel.liveweather.calendarModule.domain.model.CalendarDayKey
import com.jaydippatel.liveweather.calendarModule.domain.model.CalendarDaySpan
import com.jaydippatel.liveweather.calendarModule.domain.model.CalendarStripEntry
import com.jaydippatel.liveweather.calendarModule.domain.model.DeviceCalendarEvent
import com.jaydippatel.liveweather.calendarModule.domain.usecase.BuildCalendarMonthUseCase
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildCalendarMonthUseCaseTest {

    private val buildMonth = BuildCalendarMonthUseCase()

    @Test
    fun november2026StartsOnSundayAndShowsTrailingDecemberDays() {
        val page = buildMonth.page(2026, 11, emptyList())

        assertEquals(5, page.weeks.size)
        assertEquals(CalendarDayKey(2026, 11, 1), page.weeks.first().first().key)
        assertTrue(page.weeks.first().first().inMonth)
        assertEquals(CalendarDayKey(2026, 12, 5), page.weeks.last().last().key)
        assertFalse(page.weeks.last().last().inMonth)
    }

    @Test
    fun eventIsPlacedOnItsGridDay() {
        val event = DeviceCalendarEvent(
            eventId = 7L,
            title = "Meeting",
            day = CalendarDayKey(2026, 11, 9),
            allDay = false,
            startMinuteOfDay = 600,
            color = 0xFF43A047.toInt()
        )

        val page = buildMonth.page(2026, 11, listOf(event))

        assertEquals(listOf(event), page.weeks[1][1].events)
    }

    @Test
    fun december2026KeepsLeadingDaysFromNovember() {
        val page = buildMonth.page(2026, 12, emptyList())

        assertEquals(CalendarDayKey(2026, 11, 29), page.weeks.first().first().key)
        assertFalse(page.weeks.first().first().inMonth)
        assertEquals(CalendarDayKey(2026, 12, 1), page.weeks.first()[2].key)
        assertTrue(page.weeks.first()[2].inMonth)
    }

    @Test
    fun stripInsertsTheNewYearBeforeJanuary() {
        val strip = buildMonth.strip(2026, 11, radius = 8)
        val yearIndex = strip.indexOfFirst { entry ->
            entry is CalendarStripEntry.Year && entry.year == 2027
        }
        val januaryIndex = strip.indexOfFirst { entry ->
            entry is CalendarStripEntry.Month && entry.year == 2027 && entry.month == 1
        }

        assertTrue(yearIndex >= 0)
        assertEquals(yearIndex + 1, januaryIndex)
    }

    @Test
    fun timedEventCrossingMidnightCoversBothLocalDays() {
        val days = CalendarDaySpan.coveredDays(
            beginMillis = localMillis(2026, Calendar.NOVEMBER, 9, 22, 0),
            endMillis = localMillis(2026, Calendar.NOVEMBER, 10, 1, 0),
            allDay = false,
            rangeStart = CalendarDayKey(2026, 11, 1),
            rangeEndExclusive = CalendarDayKey(2026, 12, 1)
        )

        assertEquals(
            listOf(CalendarDayKey(2026, 11, 9), CalendarDayKey(2026, 11, 10)),
            days
        )
    }

    @Test
    fun allDayEventUsesUtcDatesAndAnExclusiveEnd() {
        val days = CalendarDaySpan.coveredDays(
            beginMillis = utcMillis(2026, Calendar.NOVEMBER, 9),
            endMillis = utcMillis(2026, Calendar.NOVEMBER, 11),
            allDay = true,
            rangeStart = CalendarDayKey(2026, 11, 1),
            rangeEndExclusive = CalendarDayKey(2026, 12, 1)
        )

        assertEquals(
            listOf(CalendarDayKey(2026, 11, 9), CalendarDayKey(2026, 11, 10)),
            days
        )
    }

    private fun localMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance().apply {
            clear()
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun utcMillis(year: Int, month: Int, day: Int): Long {
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}

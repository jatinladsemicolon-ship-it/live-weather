package com.jaydippatel.liveweather.calendarModule.domain.usecase

import com.jaydippatel.liveweather.calendarModule.domain.model.CalendarDayCell
import com.jaydippatel.liveweather.calendarModule.domain.model.CalendarDayKey
import com.jaydippatel.liveweather.calendarModule.domain.model.CalendarGridRange
import com.jaydippatel.liveweather.calendarModule.domain.model.CalendarMonthPage
import com.jaydippatel.liveweather.calendarModule.domain.model.CalendarStripEntry
import com.jaydippatel.liveweather.calendarModule.domain.model.DeviceCalendarEvent
import java.util.Calendar
import javax.inject.Inject

/**
 * Builds a Sunday-first month grid, including the leading and trailing days needed to
 * complete the first and last weeks. Event chips are supplied by the caller.
 */
class BuildCalendarMonthUseCase @Inject constructor() {

    private val cellCache = HashMap<Int, List<Cell>>()

    fun page(
        year: Int,
        month: Int,
        events: List<DeviceCalendarEvent>
    ): CalendarMonthPage {
        val eventsByDay = events.groupBy { it.day }
        val weeks = cells(year, month)
            .map { cell ->
                CalendarDayCell(
                    key = cell.key,
                    inMonth = cell.inMonth,
                    events = eventsByDay[cell.key].orEmpty()
                )
            }
            .chunked(DAYS_IN_WEEK)
        return CalendarMonthPage(year = year, month = month, weeks = weeks)
    }

    fun range(year: Int, month: Int): CalendarGridRange {
        val visible = cells(year, month)
        val first = visible.first().key
        val last = visible.last().key
        val endExclusive = last.plusDays(1)
        return CalendarGridRange(
            startMillis = first.startMillis(),
            endExclusiveMillis = endExclusive.startMillis(),
            start = first,
            endExclusive = endExclusive
        )
    }

    /**
     * Months centered on the selection, with a year marker inserted before the first
     * month of each new year.
     */
    fun strip(selectedYear: Int, selectedMonth: Int, radius: Int = STRIP_RADIUS): List<CalendarStripEntry> {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(selectedYear, selectedMonth - 1, 1, 0, 0, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        calendar.add(Calendar.MONTH, -radius)
        var previousYear: Int? = null
        return buildList {
            repeat(radius * 2 + 1) {
                val year = calendar.get(Calendar.YEAR)
                val month = calendar.get(Calendar.MONTH) + 1
                if (previousYear != null && year != previousYear) {
                    add(CalendarStripEntry.Year(year))
                }
                add(CalendarStripEntry.Month(year, month))
                previousYear = year
                calendar.add(Calendar.MONTH, 1)
            }
        }
    }

    private fun cells(year: Int, month: Int): List<Cell> {
        val cacheKey = year * 12 + month
        synchronized(cellCache) {
            cellCache[cacheKey]?.let { return it }
        }
        val built = buildCells(year, month)
        synchronized(cellCache) {
            cellCache.put(cacheKey, built)?.let { return it }
            built
        }
        return built
    }

    private fun buildCells(year: Int, month: Int): List<Cell> {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(year, month - 1, 1, 0, 0, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val leading = calendar.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
        val totalCells = ((leading + daysInMonth + DAYS_IN_WEEK - 1) / DAYS_IN_WEEK) * DAYS_IN_WEEK
        calendar.add(Calendar.DAY_OF_MONTH, -leading)
        return List(totalCells) {
            val key = CalendarDayKey(
                year = calendar.get(Calendar.YEAR),
                month = calendar.get(Calendar.MONTH) + 1,
                day = calendar.get(Calendar.DAY_OF_MONTH)
            )
            calendar.add(Calendar.DAY_OF_MONTH, 1)
            Cell(key = key, inMonth = key.year == year && key.month == month)
        }
    }

    private data class Cell(val key: CalendarDayKey, val inMonth: Boolean)

    private companion object {
        const val DAYS_IN_WEEK = 7
        const val STRIP_RADIUS = 8
    }
}

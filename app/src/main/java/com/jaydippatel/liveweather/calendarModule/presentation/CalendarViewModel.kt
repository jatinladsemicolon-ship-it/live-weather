package com.jaydippatel.liveweather.calendarModule.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.calendarModule.domain.model.CalendarDayKey
import com.jaydippatel.liveweather.calendarModule.domain.model.CalendarStripEntry
import com.jaydippatel.liveweather.calendarModule.domain.model.DeviceCalendarEvent
import com.jaydippatel.liveweather.calendarModule.domain.repository.DeviceCalendarRepository
import com.jaydippatel.liveweather.calendarModule.domain.usecase.BuildCalendarMonthUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val repository: DeviceCalendarRepository,
    private val buildMonth: BuildCalendarMonthUseCase,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val todayOnOpen = CalendarDayKey.today()
    private val anchorYear: Int
    private val anchorMonth: Int
    private var year: Int
    private var month: Int
    private var stripRadius: Int = STRIP_RADIUS
    private var permissionGranted: Boolean = false
    private var promptDismissed: Boolean = false
    private val eventsByMonth = mutableMapOf<Int, List<DeviceCalendarEvent>>()
    private val loadingMonths = mutableSetOf<Int>()
    private val loadGeneration = mutableMapOf<Int, Int>()
    private val weekCache = HashMap<Int, CachedWeeks>()
    private val symbols: DateFormatSymbols = DateFormatSymbols.getInstance()
    private var opened = false
    private var cachedStripRadius: Int = -1
    private var cachedStripEntries: List<CalendarStripEntry> = emptyList()
    private var cachedStripItems: List<CalendarStripItem> = emptyList()
    private var contentReloadJob: Job? = null

    private val _uiState = MutableStateFlow(CalendarUiState())
    val uiState: StateFlow<CalendarUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<CalendarEffect>(extraBufferCapacity = 1)
    val effects: SharedFlow<CalendarEffect> = _effects.asSharedFlow()

    init {
        val initialYear = savedStateHandle.get<Int>(KEY_YEAR) ?: todayOnOpen.year
        val initialMonth = savedStateHandle.get<Int>(KEY_MONTH) ?: todayOnOpen.month
        anchorYear = initialYear
        anchorMonth = initialMonth
        year = initialYear
        month = initialMonth
        savedStateHandle[KEY_YEAR] = year
        savedStateHandle[KEY_MONTH] = month
        publish(includeNeighbors = false)
    }

    fun onPermissionRefresh(granted: Boolean) {
        val lostAccess = permissionGranted && !granted
        permissionGranted = granted
        if (lostAccess) {
            eventsByMonth.clear()
            weekCache.clear()
            publish()
            return
        }
        if (granted) {
            promptDismissed = false
            updatePermissionDialog()
            loadOpenMonth()
        } else {
            updatePermissionDialog()
        }
    }

    /** Reloads the visible month after the system calendar app is closed. */
    fun onScreenResumed(granted: Boolean) {
        val lostAccess = permissionGranted && !granted
        permissionGranted = granted
        if (!granted) {
            if (lostAccess) {
                eventsByMonth.clear()
                weekCache.clear()
                publish()
            } else {
                updatePermissionDialog()
            }
            return
        }
        promptDismissed = false
        updatePermissionDialog()
        if (!opened) {
            opened = true
            return
        }
        reloadVisibleMonths()
    }

    fun onCalendarContentChanged() {
        if (!permissionGranted) return
        contentReloadJob?.cancel()
        contentReloadJob = viewModelScope.launch {
            delay(CONTENT_CHANGE_DEBOUNCE_MS)
            reloadVisibleMonths()
        }
    }

    fun onPromptDismissed() {
        promptDismissed = true
        updatePermissionDialog()
    }

    fun onMonthSelected(selectedYear: Int, selectedMonth: Int) {
        if (selectedYear == year && selectedMonth == month) return
        year = selectedYear
        month = selectedMonth
        savedStateHandle[KEY_YEAR] = year
        savedStateHandle[KEY_MONTH] = month
        val distance = abs((selectedYear - anchorYear) * 12 + (selectedMonth - anchorMonth))
        val radiusGrew = distance > stripRadius
        if (radiusGrew) stripRadius = distance + STRIP_PADDING
        val monthEvents = eventsByMonth[monthKey(year, month)]
        val cachedWeeks = weekCache[monthKey(year, month)]
        val eventsMatch = monthEvents == null || cachedWeeks?.events === monthEvents
        val visibleReady = eventsMatch && _uiState.value.pages.any { page ->
            page.year == year && page.month == month && page.weeks.isNotEmpty()
        }
        // Month changes only retitle the screen. Rebuilding every grid here is what
        // hitches a fast swipe. Grids are filled once, then reused.
        if (radiusGrew || !visibleReady) {
            publish()
        } else {
            _uiState.update {
                it.copy(
                    title = "${shortMonth(symbols, month)} $year",
                    visibleYear = year,
                    visibleMonth = month
                )
            }
        }
        if (permissionGranted) loadOpenMonth()
    }

    fun onTodayClicked() {
        val today = CalendarDayKey.today()
        onMonthSelected(today.year, today.month)
    }

    fun onAddClicked() {
        val today = CalendarDayKey.today()
        val day = if (year == today.year && month == today.month) {
            today
        } else {
            CalendarDayKey(year, month, 1)
        }
        _effects.tryEmit(CalendarEffect.CreateEvent(day))
    }

    fun onEventClicked(eventId: Long) {
        _effects.tryEmit(CalendarEffect.ViewEvent(eventId))
    }

    private fun loadOpenMonth() {
        requestMonth(year, month, reportError = true, force = false, loadNeighbors = true)
    }

    private fun reloadVisibleMonths() {
        requestMonth(year, month, reportError = true, force = true, loadNeighbors = true)
    }

    private fun visibleMonthKeys(): List<CalendarDayKey> {
        val current = CalendarDayKey(year, month, 1)
        return listOf(current.plusMonths(-1), current, current.plusMonths(1))
    }

    private fun requestMonth(
        requestYear: Int,
        requestMonth: Int,
        reportError: Boolean,
        force: Boolean,
        loadNeighbors: Boolean
    ) {
        val key = monthKey(requestYear, requestMonth)
        if (!force && loadingMonths.contains(key)) return
        if (!force && eventsByMonth.containsKey(key)) {
            if (loadNeighbors) finishAround(requestYear, requestMonth, force)
            return
        }
        val generation = (loadGeneration[key] ?: 0) + 1
        loadGeneration[key] = generation
        loadingMonths.add(key)
        viewModelScope.launch {
            try {
                val range = buildMonth.range(requestYear, requestMonth)
                val result = repository.eventsBetween(range.startMillis, range.endExclusiveMillis)
                if (loadGeneration[key] != generation) return@launch
                val loaded = result.getOrElse { error ->
                    if (error is CancellationException) throw error
                    if (reportError) {
                        _effects.tryEmit(CalendarEffect.ShowMessage(R.string.calendar_load_error))
                    }
                    emptyList()
                }
                eventsByMonth[key] = if (loaded.isEmpty()) emptyList() else loaded
                weekCache.remove(key)
                if (isVisibleMonth(requestYear, requestMonth)) publish()
                if (loadNeighbors) finishAround(requestYear, requestMonth, force)
            } finally {
                if (loadGeneration[key] == generation) loadingMonths.remove(key)
            }
        }
    }

    private fun finishAround(pageYear: Int, pageMonth: Int, force: Boolean) {
        loadNeighborMonths(pageYear, pageMonth, force)
    }

    private fun loadNeighborMonths(pageYear: Int, pageMonth: Int, force: Boolean) {
        val current = CalendarDayKey(pageYear, pageMonth, 1)
        listOf(current.plusMonths(-1), current.plusMonths(1)).forEach { day ->
            requestMonth(
                requestYear = day.year,
                requestMonth = day.month,
                reportError = false,
                force = force,
                loadNeighbors = false
            )
        }
    }

    private fun isVisibleMonth(pageYear: Int, pageMonth: Int): Boolean {
        return visibleMonthKeys().any { day -> day.year == pageYear && day.month == pageMonth }
    }

    private fun updatePermissionDialog() {
        val show = !permissionGranted && !promptDismissed
        _uiState.update { state ->
            if (state.showPermissionDialog == show) state else state.copy(showPermissionDialog = show)
        }
    }

    private fun publish(includeNeighbors: Boolean = true) {
        val today = CalendarDayKey.today()
        if (cachedStripRadius != stripRadius) {
            cachedStripRadius = stripRadius
            cachedStripEntries = buildMonth.strip(anchorYear, anchorMonth, stripRadius)
            cachedStripItems = cachedStripEntries.map { entry ->
                when (entry) {
                    is CalendarStripEntry.Month -> CalendarStripItem.Month(
                        year = entry.year,
                        month = entry.month,
                        label = shortMonth(symbols, entry.month),
                        selected = false
                    )
                    is CalendarStripEntry.Year -> CalendarStripItem.Year(
                        year = entry.year,
                        label = entry.year.toString()
                    )
                }
            }
        }
        val maxDistance = if (includeNeighbors) 1 else 0
        _uiState.update {
            CalendarUiState(
                title = "${shortMonth(symbols, month)} $year",
                todayBadge = today.day.toString(),
                pages = cachedStripEntries.mapNotNull { entry ->
                    val monthEntry = entry as? CalendarStripEntry.Month ?: return@mapNotNull null
                    val key = monthKey(monthEntry.year, monthEntry.month)
                    val distance = abs((monthEntry.year - year) * 12 + (monthEntry.month - month))
                    val weeks = if (distance <= maxDistance || weekCache.containsKey(key)) {
                        weeksFor(monthEntry.year, monthEntry.month, today, symbols)
                    } else {
                        emptyList()
                    }
                    CalendarMonthPageUi(
                        year = monthEntry.year,
                        month = monthEntry.month,
                        weeks = weeks
                    )
                },
                strip = cachedStripItems,
                showPermissionDialog = !permissionGranted && !promptDismissed,
                visibleYear = year,
                visibleMonth = month
            )
        }
    }

    private fun weeksFor(
        pageYear: Int,
        pageMonth: Int,
        today: CalendarDayKey,
        symbols: DateFormatSymbols
    ): List<CalendarWeekUi> {
        val key = monthKey(pageYear, pageMonth)
        val events = eventsByMonth[key].orEmpty()
        val cached = weekCache[key]
        if (
            cached != null &&
            cached.events === events &&
            cached.todayYear == today.year &&
            cached.todayMonth == today.month &&
            cached.todayDay == today.day
        ) {
            return cached.weeks
        }
        val weeks = buildMonth.page(pageYear, pageMonth, events).weeks.map { week ->
            CalendarWeekUi(
                days = week.map { cell ->
                    CalendarDayUi(
                        key = cell.key,
                        inMonth = cell.inMonth,
                        isToday = cell.key == today,
                        events = cell.events
                            .sortedBy { event -> event.startMinuteOfDay ?: -1 }
                            .take(MAX_EVENTS_PER_DAY)
                            .map { event -> event.toUi(symbols) }
                    )
                }
            )
        }
        weekCache[key] = CachedWeeks(
            events = events,
            todayYear = today.year,
            todayMonth = today.month,
            todayDay = today.day,
            weeks = weeks
        )
        return weeks
    }

    private data class CachedWeeks(
        val events: List<DeviceCalendarEvent>,
        val todayYear: Int,
        val todayMonth: Int,
        val todayDay: Int,
        val weeks: List<CalendarWeekUi>
    )

    private fun monthKey(pageYear: Int, pageMonth: Int): Int = pageYear * 12 + pageMonth

    private fun DeviceCalendarEvent.toUi(symbols: DateFormatSymbols): CalendarEventUi {
        return CalendarEventUi(
            eventId = eventId,
            title = title,
            allDay = allDay,
            timeLabel = startMinuteOfDay?.let { formatMinuteOfDay(it, symbols) },
            color = color
        )
    }

    private fun shortMonth(symbols: DateFormatSymbols, month: Int): String {
        return symbols.shortMonths[month - 1]
            .trim()
            .trimEnd('.')
            .replaceFirstChar { char ->
                if (char.isLowerCase()) char.titlecase(Locale.getDefault()) else char.toString()
            }
    }

    private fun formatMinuteOfDay(minuteOfDay: Int, symbols: DateFormatSymbols): String {
        val hour24 = minuteOfDay / 60
        val minute = minuteOfDay % 60
        val amPm = symbols.amPmStrings
        val suffix = if (hour24 < 12) amPm[Calendar.AM] else amPm[Calendar.PM]
        val hour12 = when (val hour = hour24 % 12) {
            0 -> 12
            else -> hour
        }
        return "%d:%02d %s".format(Locale.getDefault(), hour12, minute, suffix.uppercase(Locale.getDefault()))
    }

    private companion object {
        const val KEY_YEAR = "calendar_year"
        const val KEY_MONTH = "calendar_month"
        const val MAX_EVENTS_PER_DAY = 2
        const val STRIP_RADIUS = 36
        const val STRIP_PADDING = 6
        const val CONTENT_CHANGE_DEBOUNCE_MS = 150L
    }
}

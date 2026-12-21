package com.jaydippatel.liveweather.calendarModule.data.repository

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.calendarModule.domain.model.CalendarDayKey
import com.jaydippatel.liveweather.calendarModule.domain.model.CalendarDaySpan
import com.jaydippatel.liveweather.calendarModule.domain.model.DeviceCalendarEvent
import com.jaydippatel.liveweather.calendarModule.domain.repository.DeviceCalendarRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Singleton
class DeviceCalendarRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : DeviceCalendarRepository {

    override fun hasReadPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    override suspend fun eventsBetween(
        startMillis: Long,
        endExclusiveMillis: Long
    ): Result<List<DeviceCalendarEvent>> = withContext(Dispatchers.IO) {
        if (!hasReadPermission()) return@withContext Result.success(emptyList())
        try {
            Result.success(queryEvents(startMillis, endExclusiveMillis))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    private var cachedCalendarIds: List<Long>? = null

    private fun queryEvents(startMillis: Long, endExclusiveMillis: Long): List<DeviceCalendarEvent> {
        val calendarIds = visibleCalendarIds()
        if (calendarIds.isEmpty()) return emptyList()
        val clock = Calendar.getInstance()

        val rangeStart = CalendarDayKey.fromMillis(startMillis)
        val rangeEnd = CalendarDayKey.fromMillis(endExclusiveMillis)
        val placeholders = calendarIds.joinToString(separator = ",") { "?" }
        val selection = "${CalendarContract.Instances.CALENDAR_ID} IN ($placeholders) AND " +
            "${CalendarContract.Instances.STATUS}!=? AND " +
            "${CalendarContract.Events.DELETED}=0"
        val selectionArgs = calendarIds.map { it.toString() }.toTypedArray() +
            CalendarContract.Instances.STATUS_CANCELED.toString()

        // Instances.query has no selectionArgs overload. Build the same range URI and query it.
        val rangeUri = CalendarContract.Instances.CONTENT_URI.buildUpon().apply {
            ContentUris.appendId(this, startMillis)
            ContentUris.appendId(this, endExclusiveMillis)
        }.build()
        val cursor = context.contentResolver.query(
            rangeUri,
            PROJECTION,
            selection,
            selectionArgs,
            "${CalendarContract.Instances.BEGIN} ASC"
        ) ?: return emptyList()

        return cursor.use { rows ->
            val eventIdIndex = rows.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
            val titleIndex = rows.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
            val beginIndex = rows.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
            val endIndex = rows.getColumnIndexOrThrow(CalendarContract.Instances.END)
            val allDayIndex = rows.getColumnIndexOrThrow(CalendarContract.Instances.ALL_DAY)

            val seen = HashSet<String>()
            val events = mutableListOf<DeviceCalendarEvent>()
            while (rows.moveToNext()) {
                val eventId = rows.getLong(eventIdIndex)
                val begin = rows.getLong(beginIndex)
                val end = rows.getLong(endIndex)
                val allDay = rows.getInt(allDayIndex) == 1
                val title = rows.getString(titleIndex).orEmpty()
                val color = eventColor(eventId)
                val startMinute = if (allDay) null else minuteOfDay(clock, begin)
                CalendarDaySpan.coveredDays(
                    beginMillis = begin,
                    endMillis = end,
                    allDay = allDay,
                    rangeStart = rangeStart,
                    rangeEndExclusive = rangeEnd
                ).forEach { day ->
                    val identity = "$eventId-${day.year}-${day.month}-${day.day}"
                    if (seen.add(identity)) {
                        events.add(
                            DeviceCalendarEvent(
                                eventId = eventId,
                                title = title,
                                day = day,
                                allDay = allDay,
                                startMinuteOfDay = startMinute,
                                color = color
                            )
                        )
                    }
                }
            }
            if (events.isEmpty()) return emptyList()
            events.sortedWith(compareBy<DeviceCalendarEvent> { it.day }.thenBy { it.startMinuteOfDay ?: -1 })
        }
    }

    private fun visibleCalendarIds(): List<Long> {
        cachedCalendarIds?.let { return it }
        val cursor = context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            arrayOf(CalendarContract.Calendars._ID),
            "${CalendarContract.Calendars.VISIBLE}=1",
            null,
            null
        ) ?: return emptyList()
        val ids = cursor.use { rows ->
            val idIndex = rows.getColumnIndexOrThrow(CalendarContract.Calendars._ID)
            buildList {
                while (rows.moveToNext()) add(rows.getLong(idIndex))
            }
        }
        cachedCalendarIds = ids
        return ids
    }

    private fun eventColor(eventId: Long): Int {
        val palette = eventPalette
        return palette[eventId.mod(palette.size)]
    }

    private fun minuteOfDay(clock: Calendar, millis: Long): Int {
        clock.timeInMillis = millis
        return clock.get(Calendar.HOUR_OF_DAY) * 60 + clock.get(Calendar.MINUTE)
    }

    private companion object {
        val PROJECTION = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.STATUS
        )
    }

    private val eventPalette: IntArray by lazy {
        intArrayOf(
            ContextCompat.getColor(context, R.color.calendar_event_1),
            ContextCompat.getColor(context, R.color.calendar_event_2),
            ContextCompat.getColor(context, R.color.calendar_event_3),
            ContextCompat.getColor(context, R.color.calendar_event_4),
            ContextCompat.getColor(context, R.color.calendar_event_5),
            ContextCompat.getColor(context, R.color.calendar_event_6)
        )
    }
}

package com.jaydippatel.liveweather.contactModule.presentation.dialer

import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.domain.model.CallLogEntry
import com.jaydippatel.liveweather.contactModule.domain.model.CallType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

object RecentCallMapper {

    private val avatarColors = intArrayOf(
        R.color.sms_avatar_purple,
        R.color.sms_avatar_pink,
        R.color.sms_avatar_blue,
        R.color.sms_avatar_orange,
        R.color.sms_avatar_red,
        R.color.sms_avatar_cyan
    )

    fun map(logs: List<CallLogEntry>, filter: DialerCallFilter): List<RecentListItem> {
        val filtered = logs.filter { entry ->
            when (filter) {
                DialerCallFilter.ALL -> true
                DialerCallFilter.MISSED -> entry.type == CallType.MISSED
                DialerCallFilter.INCOMING -> entry.type == CallType.INCOMING
                DialerCallFilter.OUTGOING -> entry.type == CallType.OUTGOING
            }
        }
        if (filtered.isEmpty()) return emptyList()

        val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
        val dayTimeFormat = SimpleDateFormat("EEE h:mm a", Locale.getDefault())
        val olderHeaderFormat = SimpleDateFormat("MMM d", Locale.getDefault())
        val items = mutableListOf<RecentListItem>()
        val grouped = filtered.groupBy { dayKey(it.timestampMillis) }

        grouped.forEach { (key, dayLogs) ->
            val first = dayLogs.first()
            val label = dayLabel(first.timestampMillis, olderHeaderFormat)
            items += RecentListItem.Header(key = key, label = label)
            dayLogs.forEachIndexed { index, entry ->
                val edge = when {
                    dayLogs.size == 1 -> RecentCardEdge.SINGLE
                    index == 0 -> RecentCardEdge.TOP
                    index == dayLogs.lastIndex -> RecentCardEdge.BOTTOM
                    else -> RecentCardEdge.MIDDLE
                }
                val isToday = label is DayLabel.Today
                val timeText = if (isToday) {
                    timeFormat.format(entry.timestampMillis)
                } else {
                    dayTimeFormat.format(entry.timestampMillis)
                }
                val title = entry.name?.takeIf { it.isNotBlank() } ?: entry.number
                val seed = title.ifBlank { entry.number }
                items += RecentListItem.Call(
                    id = entry.id,
                    title = title.ifBlank { entry.number },
                    number = entry.number,
                    timeText = timeText,
                    detailPrefixRes = detailPrefix(entry.type),
                    subtitleColorRes = subtitleColor(entry.type),
                    directionIconRes = directionIcon(entry.type),
                    photoUri = entry.photoUri,
                    avatarLetter = avatarLetter(seed),
                    avatarColorRes = avatarColors[abs(seed.hashCode()) % avatarColors.size],
                    isBlocked = entry.type == CallType.BLOCKED,
                    cardEdge = edge
                )
            }
        }
        return items
    }

    private fun detailPrefix(type: CallType): Int? = when (type) {
        CallType.MISSED -> R.string.contact_call_missed
        CallType.REJECTED -> R.string.contact_call_rejected
        CallType.BLOCKED -> R.string.contact_call_blocked
        CallType.INCOMING, CallType.OUTGOING -> null
    }

    private fun subtitleColor(type: CallType): Int = when (type) {
        CallType.MISSED, CallType.REJECTED -> R.color.sms_red
        CallType.BLOCKED -> R.color.contact_item_sub_text
        else -> R.color.sms_timestamp
    }

    private fun directionIcon(type: CallType): Int = when (type) {
        CallType.OUTGOING, CallType.BLOCKED -> R.drawable.ic_contact_outgoing
        CallType.MISSED, CallType.REJECTED -> R.drawable.ic_contact_missed
        CallType.INCOMING -> R.drawable.ic_contact_incoming
    }

    private fun dayKey(timestampMillis: Long): String {
        val calendar = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        return "${calendar.get(Calendar.YEAR)}-${calendar.get(Calendar.DAY_OF_YEAR)}"
    }

    private fun dayLabel(timestampMillis: Long, olderHeaderFormat: SimpleDateFormat): DayLabel {
        val today = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        if (isSameDay(today, target)) return DayLabel.Today
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        if (isSameDay(yesterday, target)) return DayLabel.Yesterday
        return DayLabel.Other(olderHeaderFormat.format(timestampMillis))
    }

    private fun isSameDay(first: Calendar, second: Calendar): Boolean =
        first.get(Calendar.YEAR) == second.get(Calendar.YEAR) &&
            first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR)

    private fun avatarLetter(seed: String): String {
        val letter = seed.firstOrNull { it.isLetter() }
        return letter?.uppercaseChar()?.toString() ?: "#"
    }
}

package com.jaydippatel.liveweather.contactModule.presentation.dialer

import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.domain.model.CallLogEntry
import com.jaydippatel.liveweather.contactModule.domain.model.CallType
import java.text.SimpleDateFormat
import java.util.Locale

object CallHistoryMapper {

    private val timeFormat = SimpleDateFormat("d MMM, EEE h:mm a", Locale.getDefault())

    fun map(logs: List<CallLogEntry>): List<CallHistoryRow> {
        return logs.mapIndexed { index, entry ->
            val edge = when {
                logs.size == 1 -> RecentCardEdge.SINGLE
                index == 0 -> RecentCardEdge.TOP
                index == logs.lastIndex -> RecentCardEdge.BOTTOM
                else -> RecentCardEdge.MIDDLE
            }
            CallHistoryRow(
                id = entry.id,
                titleRes = titleRes(entry.type),
                titleColorRes = titleColor(entry.type),
                iconRes = iconRes(entry.type),
                timeText = timeFormat.format(entry.timestampMillis),
                cardEdge = edge
            )
        }
    }

    private fun titleRes(type: CallType): Int = when (type) {
        CallType.INCOMING -> R.string.contact_history_incoming
        CallType.OUTGOING -> R.string.contact_history_outgoing
        CallType.MISSED -> R.string.contact_history_missed
        CallType.BLOCKED -> R.string.contact_history_blocked
        CallType.REJECTED -> R.string.contact_history_rejected
    }

    private fun titleColor(type: CallType): Int = when (type) {
        CallType.MISSED, CallType.REJECTED -> R.color.sms_red
        else -> R.color.contact_item_text
    }

    private fun iconRes(type: CallType): Int = when (type) {
        CallType.OUTGOING, CallType.BLOCKED -> R.drawable.ic_contact_outgoing
        CallType.MISSED, CallType.REJECTED -> R.drawable.ic_contact_missed
        CallType.INCOMING -> R.drawable.ic_contact_incoming
    }
}

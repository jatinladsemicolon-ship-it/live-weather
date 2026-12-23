package com.jaydippatel.liveweather.smsModule.presentation.chat

import com.jaydippatel.liveweather.smsModule.domain.model.Message
import com.jaydippatel.liveweather.smsModule.domain.model.MessageStatus
import com.jaydippatel.liveweather.smsModule.domain.model.ScheduledMessage
import com.jaydippatel.liveweather.smsModule.domain.validation.OtpExtractor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject

class SmsChatMapper @Inject constructor(
    private val otpExtractor: OtpExtractor
) {

    fun map(
        messages: List<Message>,
        scheduledMessages: List<ScheduledMessage> = emptyList()
    ): List<SmsChatItem> {
        if (messages.isEmpty() && scheduledMessages.isEmpty()) return emptyList()

        val sorted = messages.sortedBy { it.createdAtMillis }
        val result = ArrayList<SmsChatItem>(sorted.size + scheduledMessages.size + 4)

        val dateFormat = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault())
        val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
        val scheduleFormat = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
        val currentCal = Calendar.getInstance()
        val nextCal = Calendar.getInstance()

        var lastDayKey: String? = null

        sorted.forEachIndexed { index, message ->
            currentCal.timeInMillis = message.createdAtMillis
            val dayKey = "${currentCal.get(Calendar.YEAR)}-${currentCal.get(Calendar.DAY_OF_YEAR)}"

            if (dayKey != lastDayKey) {
                lastDayKey = dayKey
                result.add(
                    SmsChatItem.DateHeader(
                        id = "date_$dayKey",
                        dateLabel = dateFormat.format(Date(message.createdAtMillis))
                    )
                )
            }

            val next = sorted.getOrNull(index + 1)
            val isSameBurstAsNext = if (next != null) {
                nextCal.timeInMillis = next.createdAtMillis
                val sameDay = currentCal.get(Calendar.YEAR) == nextCal.get(Calendar.YEAR) &&
                    currentCal.get(Calendar.DAY_OF_YEAR) == nextCal.get(Calendar.DAY_OF_YEAR)
                val sameDirection = message.isIncoming == next.isIncoming
                val withinTwoMinutes = (next.createdAtMillis - message.createdAtMillis) <= 120_000L
                sameDay && sameDirection && withinTwoMinutes
            } else {
                false
            }

            result.add(
                SmsChatItem.MessageItem(
                    id = message.id,
                    body = message.body,
                    formattedTime = timeFormat.format(Date(message.createdAtMillis)),
                    showTimestamp = !isSameBurstAsNext,
                    isIncoming = message.isIncoming,
                    status = message.status,
                    isStarred = message.isStarred,
                    createdAtMillis = message.createdAtMillis,
                    otpCode = if (message.isIncoming) otpExtractor.extractOtp(message.body) else null
                )
            )
        }

        scheduledMessages
            .filter { !it.isDispatched }
            .sortedBy { it.scheduledAtMillis }
            .forEach { scheduled ->
                result.add(
                    SmsChatItem.MessageItem(
                        id = "sched_${scheduled.id}",
                        body = scheduled.body,
                        formattedTime = timeFormat.format(Date(scheduled.scheduledAtMillis)),
                        showTimestamp = false,
                        isIncoming = false,
                        status = MessageStatus.QUEUED,
                        isStarred = false,
                        isScheduled = true,
                        scheduledTimeLabel = scheduleFormat.format(Date(scheduled.scheduledAtMillis)),
                        createdAtMillis = scheduled.scheduledAtMillis
                    )
                )
            }

        return result
    }
}

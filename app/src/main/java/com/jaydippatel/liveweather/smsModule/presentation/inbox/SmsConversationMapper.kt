package com.jaydippatel.liveweather.smsModule.presentation.inbox

import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.smsModule.domain.model.Conversation
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs

class SmsConversationMapper @Inject constructor() {

    private val avatarColors = intArrayOf(
        R.color.sms_avatar_purple,
        R.color.sms_avatar_pink,
        R.color.sms_avatar_blue,
        R.color.sms_avatar_orange,
        R.color.sms_avatar_red,
        R.color.sms_avatar_cyan
    )

    fun map(conversation: Conversation, nowMillis: Long): SmsConversationUiModel {
        val primaryParticipant = conversation.participants.firstOrNull { !it.isSelf }
        val displayTitle = conversation.title.ifBlank {
            primaryParticipant?.displayName?.takeIf { it.isNotBlank() }
                ?: primaryParticipant?.address.orEmpty()
        }
        val avatarKey = conversation.id.ifBlank { displayTitle }
        val colorRes = avatarColors[abs(avatarKey.hashCode()) % avatarColors.size]
        val draft = conversation.draftText?.trim()?.takeIf { it.isNotEmpty() }
        val hasDraft = draft != null
        val lastMsgTime = conversation.lastMessage?.createdAtMillis ?: conversation.updatedAtMillis
        val timestampMillis = if (hasDraft) {
            maxOf(lastMsgTime, conversation.draftUpdatedAtMillis ?: 0L)
        } else {
            lastMsgTime
        }

        return SmsConversationUiModel(
            id = conversation.id,
            title = displayTitle,
            recipientAddress = primaryParticipant?.address.orEmpty().ifBlank { displayTitle },
            snippet = draft ?: conversation.lastMessage?.body.orEmpty(),
            formattedTime = formatTimestamp(timestampMillis, nowMillis),
            avatarUri = primaryParticipant?.avatarUri,
            avatarColorRes = colorRes,
            isUnread = conversation.unreadCount > 0,
            isPinned = conversation.isPinned,
            isMuted = conversation.isMuted,
            hasDraft = hasDraft
        )
    }

    private fun formatTimestamp(timestampMillis: Long, nowMillis: Long): String {
        if (timestampMillis <= 0L) return ""

        val targetCal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }

        val isSameDay = targetCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
            targetCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)

        if (isSameDay) {
            return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(timestampMillis))
        }

        val sevenDaysMillis = 7L * 24L * 60L * 60L * 1000L
        if (nowMillis - timestampMillis in 1 until sevenDaysMillis) {
            return SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(timestampMillis))
        }

        return SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(timestampMillis))
    }
}

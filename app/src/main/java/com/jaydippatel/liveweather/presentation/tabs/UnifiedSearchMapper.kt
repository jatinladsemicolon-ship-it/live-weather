package com.jaydippatel.liveweather.presentation.tabs

import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.searchModule.domain.model.SearchContact
import com.jaydippatel.liveweather.searchModule.domain.model.SearchConversation
import com.jaydippatel.liveweather.searchModule.domain.model.SearchMessage
import com.jaydippatel.liveweather.searchModule.domain.model.UnifiedSearchResult
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs

class UnifiedSearchMapper @Inject constructor() {

    private val avatarColors = intArrayOf(
        R.color.sms_avatar_purple,
        R.color.sms_avatar_pink,
        R.color.sms_avatar_blue,
        R.color.sms_avatar_orange,
        R.color.sms_avatar_red,
        R.color.sms_avatar_cyan
    )

    fun map(
        result: UnifiedSearchResult,
        includeContacts: Boolean,
        includeSms: Boolean,
        collapsedSections: Set<UnifiedSearchSection> = emptySet(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<UnifiedSearchSectionItem> {
        val items = mutableListOf<UnifiedSearchSectionItem>()
        if (includeContacts && result.contacts.isNotEmpty()) {
            items += UnifiedSearchSectionItem(
                section = UnifiedSearchSection.CONTACTS,
                count = result.contacts.size,
                showMore = result.contacts.size > MAX_PREVIEW_RESULTS,
                isExpanded = UnifiedSearchSection.CONTACTS !in collapsedSections,
                rows = result.contacts.take(MAX_PREVIEW_RESULTS).map(::mapContact)
            )
        }
        if (includeSms && result.conversations.isNotEmpty()) {
            items += UnifiedSearchSectionItem(
                section = UnifiedSearchSection.CONVERSATIONS,
                count = result.conversations.size,
                showMore = result.conversations.size > MAX_PREVIEW_RESULTS,
                isExpanded = UnifiedSearchSection.CONVERSATIONS !in collapsedSections,
                rows = result.conversations.take(MAX_PREVIEW_RESULTS).map { mapConversation(it, nowMillis) }
            )
        }
        if (includeSms && result.messages.isNotEmpty()) {
            items += UnifiedSearchSectionItem(
                section = UnifiedSearchSection.MESSAGES,
                count = result.messages.size,
                showMore = result.messages.size > MAX_PREVIEW_RESULTS,
                isExpanded = UnifiedSearchSection.MESSAGES !in collapsedSections,
                rows = result.messages.take(MAX_PREVIEW_RESULTS).map { mapMessage(it, nowMillis) }
            )
        }
        return items
    }

    private fun mapContact(contact: SearchContact): UnifiedSearchRow.Contact {
        val name = contact.name.ifBlank { contact.phoneNumber }
        return UnifiedSearchRow.Contact(
            id = contact.id,
            name = name,
            number = contact.phoneNumber,
            photoUri = contact.photoUri,
            avatarLetter = avatarLetter(name),
            avatarColorRes = avatarColor(contact.id.toString())
        )
    }

    private fun mapConversation(
        conversation: SearchConversation,
        nowMillis: Long
    ): UnifiedSearchRow.Conversation {
        val title = conversation.title.ifBlank { conversation.address }
        return UnifiedSearchRow.Conversation(
            id = conversation.id,
            title = title,
            address = conversation.address,
            snippet = conversation.snippet,
            timeText = formatTimestamp(conversation.updatedAtMillis, nowMillis),
            photoUri = conversation.photoUri,
            avatarLetter = avatarLetter(title),
            avatarColorRes = avatarColor(conversation.id.ifBlank { title })
        )
    }

    private fun mapMessage(
        message: SearchMessage,
        nowMillis: Long
    ): UnifiedSearchRow.Message {
        val title = message.address.ifBlank { message.body }
        return UnifiedSearchRow.Message(
            id = message.id,
            conversationId = message.conversationId,
            address = message.address,
            body = message.body,
            timeText = formatTimestamp(message.createdAtMillis, nowMillis),
            avatarLetter = avatarLetter(title),
            avatarColorRes = avatarColor(message.conversationId.ifBlank { title })
        )
    }

    companion object {
        const val MAX_PREVIEW_RESULTS = 3
    }

    private fun avatarLetter(value: String): String {
        return value.firstOrNull { it.isLetter() }?.uppercaseChar()?.toString() ?: "#"
    }

    private fun avatarColor(seed: String): Int {
        return avatarColors[abs(seed.hashCode()) % avatarColors.size]
    }

    private fun formatTimestamp(timestampMillis: Long, nowMillis: Long): String {
        if (timestampMillis <= 0L) return ""
        val targetCal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val isSameDay = targetCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
            targetCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)
        return if (isSameDay) {
            SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(timestampMillis))
        } else {
            SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(timestampMillis))
        }
    }
}

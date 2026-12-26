package com.jaydippatel.liveweather.contactModule.domain.model

data class Contact(
    val id: Long? = null,
    val name: String,
    val phoneNumber: String,
    val phoneNumber2: String? = null,
    val extraNumbers: List<String> = emptyList(),
    val email: String? = null,
    val extraEmails: List<String> = emptyList(),
    val photoUri: String? = null,
    val storageLocation: String = "Phone",
    val isFavorite: Boolean = false,
    val address: String? = null,
    val notes: String? = null,
    val website: String? = null,
    val birthday: String? = null,
    val relationship: String? = null,
    val company: String? = null,
    val jobTitle: String? = null
)

enum class CallType {
    INCOMING,
    OUTGOING,
    MISSED,
    REJECTED,
    BLOCKED
}

data class CallLogEntry(
    val id: Long,
    val contactId: Long? = null,
    val name: String? = null,
    val number: String,
    val type: CallType,
    val timestampMillis: Long,
    val durationSeconds: Long = 0L,
    val photoUri: String? = null,
    val simSlot: Int? = null
)

data class SpeedDialEntry(
    val key: Int,
    val name: String,
    val number: String,
    val photoUri: String? = null
)

data class RecycledContact(
    val id: String,
    val contact: Contact,
    val deletedAtMillis: Long
)

data class BlockedCallNumber(
    val normalizedNumber: String,
    val displayNumber: String,
    val contactName: String? = null,
    val blockedAtMillis: Long
)

data class QuickCallResponse(
    val id: String,
    val text: String,
    val isCustom: Boolean,
    val createdAtMillis: Long = 0L
) {
    val canDelete: Boolean get() = isCustom
}

data class ConferenceParticipant(
    val callId: String,
    val number: String
)

data class InCallSnapshot(
    val callId: String,
    val number: String,
    val state: String,
    val muted: Boolean,
    val audioRoute: String,
    val startedAtMillis: Long?,
    val isConference: Boolean = false,
    val participantCount: Int = 1,
    val canHold: Boolean = true,
    val canSwap: Boolean = false,
    val canMerge: Boolean = false,
    val isSwapping: Boolean = false,
    val isMerging: Boolean = false,
    val participants: List<ConferenceParticipant> = emptyList()
)

/** The call a post-call screen should show. Null from the use case means there is no recent call. */
data class AfterCallSummary(
    val number: String,
    val name: String?,
    val photoUri: String?,
    val type: CallType,
    val timestampMillis: Long,
    val durationSeconds: Long
)

data class DialerSettings(
    val afterCallEnabled: Boolean = true,
    val keypadSoundEnabled: Boolean = true,
    val keypadVibrationEnabled: Boolean = true,
    val blockUnknownNumbers: Boolean = false,
    val flashOnCallEnabled: Boolean = false,
    val defaultSimSubId: Int = -1,
    val autoDeleteRecycleBin: Boolean = false
)

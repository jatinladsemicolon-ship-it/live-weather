package com.jaydippatel.liveweather.smsModule.data.telephony

data class TelephonySmsRecord(
    val providerId: Long,
    val threadId: Long,
    val address: String,
    val body: String,
    val timestampMillis: Long,
    val isRead: Boolean,
    val smsType: Int
)

data class TelephonyMmsPart(
    val partId: Long,
    val contentType: String,
    val text: String?,
    val contentUri: String
)

data class TelephonyMmsRecord(
    val providerId: Long,
    val threadId: Long,
    val address: String,
    val timestampMillis: Long,
    val isRead: Boolean,
    val isIncoming: Boolean,
    val parts: List<TelephonyMmsPart>
)

interface SmsTelephonyDataSource {
    suspend fun fetchMessagesSince(sinceTimestampMillis: Long): List<TelephonySmsRecord>
    suspend fun fetchMmsSince(sinceTimestampMillis: Long): List<TelephonyMmsRecord>
    suspend fun fetchOlderMessages(
        threadId: Long,
        beforeTimestampMillis: Long,
        limit: Int
    ): List<TelephonySmsRecord>
    suspend fun sendSms(
        address: String,
        body: String,
        threadId: Long?,
        messageId: String? = null,
        attemptCount: Int = 1
    ): Long
    suspend fun markThreadRead(threadId: Long)
    suspend fun markThreadUnread(threadId: Long)
    suspend fun deleteThread(threadId: Long)
    suspend fun insertInboxSms(
        address: String,
        body: String,
        timestampMillis: Long,
        threadId: Long?
    ): Long
}

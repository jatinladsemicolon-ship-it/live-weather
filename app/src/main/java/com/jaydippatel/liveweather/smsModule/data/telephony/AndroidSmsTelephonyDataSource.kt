package com.jaydippatel.liveweather.smsModule.data.telephony

import android.Manifest
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Telephony
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.receiver.SmsSentResultReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidSmsTelephonyDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider
) : SmsTelephonyDataSource {

    override suspend fun fetchMessagesSince(sinceTimestampMillis: Long): List<TelephonySmsRecord> =
        withContext(dispatchers.io) {
            ensureReadPermission()
            val selection = if (sinceTimestampMillis > 0L) {
                "${Telephony.Sms.DATE} > ?"
            } else {
                null
            }
            val selectionArgs = if (sinceTimestampMillis > 0L) {
                arrayOf(sinceTimestampMillis.toString())
            } else {
                null
            }
            querySms(
                selection = selection,
                selectionArgs = selectionArgs,
                sortOrder = "${Telephony.Sms.DATE} ASC"
            )
        }

    override suspend fun fetchMmsSince(sinceTimestampMillis: Long): List<TelephonyMmsRecord> =
        withContext(dispatchers.io) {
            ensureReadPermission()
            // Telephony.Mms.DATE is stored in seconds since epoch
            val sinceSeconds = sinceTimestampMillis / 1000L
            val selection = if (sinceSeconds > 0L) "${Telephony.Mms.DATE} > ?" else null
            val selectionArgs = if (sinceSeconds > 0L) arrayOf(sinceSeconds.toString()) else null
            val projection = arrayOf(
                Telephony.Mms._ID,
                Telephony.Mms.THREAD_ID,
                Telephony.Mms.DATE,
                Telephony.Mms.READ,
                Telephony.Mms.MESSAGE_BOX
            )
            val records = mutableListOf<TelephonyMmsRecord>()
            context.contentResolver.query(
                Telephony.Mms.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${Telephony.Mms.DATE} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(Telephony.Mms._ID)
                val threadIdx = cursor.getColumnIndexOrThrow(Telephony.Mms.THREAD_ID)
                val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Mms.DATE)
                val readIdx = cursor.getColumnIndexOrThrow(Telephony.Mms.READ)
                val boxIdx = cursor.getColumnIndexOrThrow(Telephony.Mms.MESSAGE_BOX)

                while (cursor.moveToNext()) {
                    val mmsId = cursor.getLong(idIdx)
                    val threadId = cursor.getLong(threadIdx)
                    val timestampMillis = cursor.getLong(dateIdx) * 1000L
                    val isRead = cursor.getInt(readIdx) == 1
                    val isIncoming = cursor.getInt(boxIdx) == Telephony.Mms.MESSAGE_BOX_INBOX
                    val address = queryMmsAddress(mmsId)
                    val parts = queryMmsParts(mmsId)
                    records.add(
                        TelephonyMmsRecord(
                            providerId = mmsId,
                            threadId = threadId,
                            address = address,
                            timestampMillis = timestampMillis,
                            isRead = isRead,
                            isIncoming = isIncoming,
                            parts = parts
                        )
                    )
                }
            }
            records
        }

    private fun queryMmsAddress(mmsId: Long): String {
        val uri = Uri.parse("content://mms/$mmsId/addr")
        return runCatching {
            context.contentResolver.query(uri, arrayOf("address", "type"), null, null, null)?.use { c ->
                val addrIdx = c.getColumnIndex("address")
                while (c.moveToNext()) {
                    val addr = if (addrIdx >= 0) c.getString(addrIdx).orEmpty() else ""
                    if (addr.isNotBlank() && addr != "insert-address-token") {
                        return@runCatching addr
                    }
                }
                ""
            }.orEmpty()
        }.getOrDefault("")
    }

    private fun queryMmsParts(mmsId: Long): List<TelephonyMmsPart> {
        val uri = Uri.parse("content://mms/part")
        val parts = mutableListOf<TelephonyMmsPart>()
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf("_id", "ct", "text"),
                "mid = ?",
                arrayOf(mmsId.toString()),
                null
            )?.use { c ->
                val idIdx = c.getColumnIndex("_id")
                val ctIdx = c.getColumnIndex("ct")
                val textIdx = c.getColumnIndex("text")
                while (c.moveToNext()) {
                    val partId = if (idIdx >= 0) c.getLong(idIdx) else continue
                    val ct = if (ctIdx >= 0) c.getString(ctIdx).orEmpty() else ""
                    val text = if (textIdx >= 0) c.getString(textIdx) else null
                    if (ct == "application/smil") continue
                    parts.add(
                        TelephonyMmsPart(
                            partId = partId,
                            contentType = ct,
                            text = text,
                            contentUri = "content://mms/part/$partId"
                        )
                    )
                }
            }
        }
        return parts
    }

    override suspend fun fetchOlderMessages(
        threadId: Long,
        beforeTimestampMillis: Long,
        limit: Int
    ): List<TelephonySmsRecord> = withContext(dispatchers.io) {
        ensureReadPermission()
        querySms(
            selection = "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.DATE} < ?",
            selectionArgs = arrayOf(threadId.toString(), beforeTimestampMillis.toString()),
            sortOrder = "${Telephony.Sms.DATE} DESC LIMIT $limit"
        )
    }

    override suspend fun sendSms(
        address: String,
        body: String,
        threadId: Long?,
        messageId: String?,
        attemptCount: Int
    ): Long =
        withContext(dispatchers.io) {
            ensureSendPermission()
            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            } ?: throw IllegalStateException("SmsManager unavailable")

            val sentIntent = messageId?.takeIf { it.isNotBlank() }?.let { id ->
                SmsSentResultReceiver.createPendingIntent(context, id, attemptCount)
            }
            val deliveredIntent = messageId?.takeIf { it.isNotBlank() }?.let { id ->
                SmsSentResultReceiver.createDeliveredPendingIntent(context, id, attemptCount)
            }

            val parts = smsManager.divideMessage(body)
            if (parts.size > 1) {
                smsManager.sendMultipartTextMessage(
                    address,
                    null,
                    parts,
                    sentIntent.toIntentList(parts.size),
                    deliveredIntent.toIntentList(parts.size)
                )
            } else {
                smsManager.sendTextMessage(address, null, body, sentIntent, deliveredIntent)
            }

            val resolvedThreadId = threadId?.takeIf { it > 0L }
                ?: runCatching { Telephony.Threads.getOrCreateThreadId(context, address) }
                    .getOrDefault(0L)

            if (isDefaultSmsApp()) {
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, address)
                    put(Telephony.Sms.BODY, body)
                    put(Telephony.Sms.DATE, System.currentTimeMillis())
                    put(Telephony.Sms.READ, 1)
                    put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                    if (resolvedThreadId > 0L) {
                        put(Telephony.Sms.THREAD_ID, resolvedThreadId)
                    }
                }
                val uri = context.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
                uri?.lastPathSegment?.toLongOrNull() ?: resolvedThreadId
            } else {
                resolvedThreadId
            }
        }

    override suspend fun markThreadRead(threadId: Long) {
        withContext(dispatchers.io) {
            if (!isDefaultSmsApp()) return@withContext
            val values = ContentValues().apply { put(Telephony.Sms.READ, 1) }
            context.contentResolver.update(
                Telephony.Sms.Inbox.CONTENT_URI,
                values,
                "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
                arrayOf(threadId.toString())
            )
        }
    }

    override suspend fun markThreadUnread(threadId: Long) {
        withContext(dispatchers.io) {
            if (!isDefaultSmsApp()) return@withContext
            val latestId = context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                arrayOf(Telephony.Sms._ID),
                "${Telephony.Sms.THREAD_ID} = ?",
                arrayOf(threadId.toString()),
                "${Telephony.Sms.DATE} DESC LIMIT 1"
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else null
            } ?: return@withContext

            val values = ContentValues().apply { put(Telephony.Sms.READ, 0) }
            context.contentResolver.update(
                Telephony.Sms.Inbox.CONTENT_URI,
                values,
                "${Telephony.Sms._ID} = ?",
                arrayOf(latestId.toString())
            )
        }
    }

    override suspend fun deleteThread(threadId: Long) {
        withContext(dispatchers.io) {
            if (!isDefaultSmsApp()) return@withContext
            context.contentResolver.delete(
                Telephony.Sms.CONTENT_URI,
                "${Telephony.Sms.THREAD_ID} = ?",
                arrayOf(threadId.toString())
            )
        }
    }

    override suspend fun insertInboxSms(
        address: String,
        body: String,
        timestampMillis: Long,
        threadId: Long?
    ): Long = withContext(dispatchers.io) {
        if (!isDefaultSmsApp()) return@withContext 0L
        val values = ContentValues().apply {
            put(Telephony.Sms.ADDRESS, address)
            put(Telephony.Sms.BODY, body)
            put(Telephony.Sms.DATE, timestampMillis)
            put(Telephony.Sms.READ, 0)
            put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
            if (threadId != null && threadId > 0L) {
                put(Telephony.Sms.THREAD_ID, threadId)
            }
        }
        val uri = context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
        uri?.lastPathSegment?.toLongOrNull() ?: 0L
    }

    private fun querySms(
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?
    ): List<TelephonySmsRecord> {
        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.THREAD_ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.READ,
            Telephony.Sms.TYPE
        )
        val records = mutableListOf<TelephonySmsRecord>()
        context.contentResolver.query(
            Telephony.Sms.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
            val threadIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.THREAD_ID)
            val addressIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
            val readIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.READ)
            val typeIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.TYPE)

            while (cursor.moveToNext()) {
                records.add(
                    TelephonySmsRecord(
                        providerId = cursor.getLong(idIdx),
                        threadId = cursor.getLong(threadIdx),
                        address = cursor.getString(addressIdx).orEmpty(),
                        body = cursor.getString(bodyIdx).orEmpty(),
                        timestampMillis = cursor.getLong(dateIdx),
                        isRead = cursor.getInt(readIdx) == 1,
                        smsType = cursor.getInt(typeIdx)
                    )
                )
            }
        }
        return records
    }

    private fun ensureReadPermission() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) throw SecurityException("READ_SMS permission not granted")
    }

    private fun ensureSendPermission() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) throw SecurityException("SEND_SMS permission not granted")
    }

    private fun isDefaultSmsApp(): Boolean =
        Telephony.Sms.getDefaultSmsPackage(context) == context.packageName

    private fun PendingIntent?.toIntentList(size: Int): ArrayList<PendingIntent>? {
        val intent = this ?: return null
        return ArrayList<PendingIntent>(size).apply {
            repeat(size) { add(intent) }
        }
    }
}

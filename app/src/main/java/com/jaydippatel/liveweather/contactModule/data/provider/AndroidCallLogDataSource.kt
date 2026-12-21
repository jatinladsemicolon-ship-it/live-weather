package com.jaydippatel.liveweather.contactModule.data.provider

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.contactModule.core.ContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.core.PhoneNumberNormalizer
import com.jaydippatel.liveweather.contactModule.domain.model.CallLogEntry
import com.jaydippatel.liveweather.contactModule.domain.model.CallType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

interface CallLogProviderDataSource {
    suspend fun fetchCallLogs(limit: Int): List<CallLogEntry>
    suspend fun fetchCallLogsForNumber(number: String, limit: Int): List<CallLogEntry>
    suspend fun deleteCallLog(callLogId: Long)
    suspend fun clearAllCallLogs()
    suspend fun markMissedCallsRead(number: String?)
}

@Singleton
class AndroidCallLogDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: ContactDispatcherProvider
) : CallLogProviderDataSource {

    override suspend fun fetchCallLogs(limit: Int): List<CallLogEntry> = withContext(dispatchers.io) {
        ensureReadCallLogPermission()
        queryCallLogs(selection = null, selectionArgs = null, limit = limit)
    }

    override suspend fun fetchCallLogsForNumber(number: String, limit: Int): List<CallLogEntry> =
        withContext(dispatchers.io) {
            ensureReadCallLogPermission()
            val all = queryCallLogs(selection = null, selectionArgs = null, limit = limit * 3)
            all.filter { PhoneNumberNormalizer.areEqual(it.number, number) }.take(limit)
        }

    override suspend fun deleteCallLog(callLogId: Long) {
        withContext(dispatchers.io) {
            ensureWriteCallLogPermission()
            context.contentResolver.delete(
                CallLog.Calls.CONTENT_URI,
                "${CallLog.Calls._ID} = ?",
                arrayOf(callLogId.toString())
            )
        }
    }

    override suspend fun clearAllCallLogs() {
        withContext(dispatchers.io) {
            ensureWriteCallLogPermission()
            context.contentResolver.delete(CallLog.Calls.CONTENT_URI, null, null)
        }
    }

    override suspend fun markMissedCallsRead(number: String?) {
        withContext(dispatchers.io) {
            if (!hasPermission(Manifest.permission.WRITE_CALL_LOG)) return@withContext
            val values = ContentValues().apply {
                put(CallLog.Calls.IS_READ, 1)
                put(CallLog.Calls.NEW, 0)
            }
            val selection = if (number.isNullOrBlank()) {
                "${CallLog.Calls.TYPE} = ? AND ${CallLog.Calls.IS_READ} = 0"
            } else {
                "${CallLog.Calls.TYPE} = ? AND ${CallLog.Calls.NUMBER} = ?"
            }
            val args = if (number.isNullOrBlank()) {
                arrayOf(CallLog.Calls.MISSED_TYPE.toString())
            } else {
                arrayOf(CallLog.Calls.MISSED_TYPE.toString(), number)
            }
            context.contentResolver.update(CallLog.Calls.CONTENT_URI, values, selection, args)
        }
    }

    private fun queryCallLogs(
        selection: String?,
        selectionArgs: Array<String>?,
        limit: Int
    ): List<CallLogEntry> {
        val projection = arrayOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.CACHED_NAME,
            CallLog.Calls.CACHED_PHOTO_URI,
            CallLog.Calls.TYPE,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION
        )
        val entries = mutableListOf<CallLogEntry>()
        context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            projection,
            selection,
            selectionArgs,
            "${CallLog.Calls.DATE} DESC"
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndex(CallLog.Calls._ID)
            val numIdx = cursor.getColumnIndex(CallLog.Calls.NUMBER)
            val nameIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_NAME)
            val photoIdx = cursor.getColumnIndex(CallLog.Calls.CACHED_PHOTO_URI)
            val typeIdx = cursor.getColumnIndex(CallLog.Calls.TYPE)
            val dateIdx = cursor.getColumnIndex(CallLog.Calls.DATE)
            val durIdx = cursor.getColumnIndex(CallLog.Calls.DURATION)
            if (idIdx < 0 || numIdx < 0 || typeIdx < 0 || dateIdx < 0) return@use

            while (cursor.moveToNext() && entries.size < limit) {
                val rawType = cursor.getInt(typeIdx)
                val mappedType = when (rawType) {
                    CallLog.Calls.INCOMING_TYPE -> CallType.INCOMING
                    CallLog.Calls.OUTGOING_TYPE -> CallType.OUTGOING
                    CallLog.Calls.MISSED_TYPE -> CallType.MISSED
                    CallLog.Calls.REJECTED_TYPE -> CallType.REJECTED
                    CallLog.Calls.BLOCKED_TYPE -> CallType.BLOCKED
                    else -> CallType.INCOMING
                }
                entries.add(
                    CallLogEntry(
                        id = cursor.getLong(idIdx),
                        name = if (nameIdx >= 0) cursor.getString(nameIdx) else null,
                        number = cursor.getString(numIdx).orEmpty(),
                        type = mappedType,
                        timestampMillis = cursor.getLong(dateIdx),
                        durationSeconds = if (durIdx >= 0) cursor.getLong(durIdx) else 0L,
                        photoUri = if (photoIdx >= 0) cursor.getString(photoIdx) else null
                    )
                )
            }
        }
        return entries
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun ensureReadCallLogPermission() {
        if (!hasPermission(Manifest.permission.READ_CALL_LOG)) {
            throw SecurityException("READ_CALL_LOG permission not granted")
        }
    }

    private fun ensureWriteCallLogPermission() {
        if (!hasPermission(Manifest.permission.WRITE_CALL_LOG)) {
            throw SecurityException("WRITE_CALL_LOG permission not granted")
        }
    }
}

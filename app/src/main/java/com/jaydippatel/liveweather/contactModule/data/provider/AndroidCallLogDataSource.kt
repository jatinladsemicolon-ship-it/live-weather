package com.jaydippatel.liveweather.contactModule.data.provider

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.contactModule.core.ContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.core.PhoneNumberNormalizer
import com.jaydippatel.liveweather.contactModule.data.datasource.ContactLocalDataSource
import com.jaydippatel.liveweather.contactModule.domain.model.CallLogEntry
import com.jaydippatel.liveweather.contactModule.domain.model.CallType
import com.jaydippatel.liveweather.contactModule.domain.validation.CallLogMatcher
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
    suspend fun insertCallLog(
        number: String,
        type: CallType,
        timestampMillis: Long,
        durationSeconds: Long
    ): Long
    suspend fun findMatchingCallLogs(
        number: String,
        timestampMillis: Long,
        durationSeconds: Long
    ): List<CallLogEntry>
}

@Singleton
class AndroidCallLogDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val contactLocalDataSource: ContactLocalDataSource,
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

    override suspend fun insertCallLog(
        number: String,
        type: CallType,
        timestampMillis: Long,
        durationSeconds: Long
    ): Long {
        return withContext(dispatchers.io) {
            ensureWriteCallLogPermission()
            val values = ContentValues().apply {
                put(CallLog.Calls.NUMBER, number)
                put(CallLog.Calls.TYPE, type.toProviderType())
                put(CallLog.Calls.DATE, timestampMillis)
                put(CallLog.Calls.DURATION, durationSeconds)
                put(CallLog.Calls.NEW, if (type == CallType.MISSED) 1 else 0)
                put(CallLog.Calls.IS_READ, if (type == CallType.MISSED) 0 else 1)
            }
            val uri = context.contentResolver.insert(CallLog.Calls.CONTENT_URI, values)
                ?: throw IllegalStateException("Call log insert returned null")
            ContentUris.parseId(uri)
        }
    }

    override suspend fun findMatchingCallLogs(
        number: String,
        timestampMillis: Long,
        durationSeconds: Long
    ): List<CallLogEntry> = withContext(dispatchers.io) {
        if (!hasPermission(Manifest.permission.READ_CALL_LOG)) return@withContext emptyList()
        queryCallLogs(selection = null, selectionArgs = null, limit = 40).filter { entry ->
            CallLogMatcher.matches(entry, number, timestampMillis, durationSeconds)
        }
    }

    private suspend fun queryCallLogs(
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
        val canLookupContacts = hasPermission(Manifest.permission.READ_CONTACTS)
        val lookupCache = HashMap<String, Pair<String?, String?>>()
        val cachedFromRows = HashMap<String, Pair<String?, String?>>()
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
                val number = cursor.getString(numIdx).orEmpty()
                val cachedName = (if (nameIdx >= 0) cursor.getString(nameIdx) else null)
                    ?.takeIf { it.isNotBlank() }
                val cachedPhoto = (if (photoIdx >= 0) cursor.getString(photoIdx) else null)
                    ?.takeIf { it.isNotBlank() }
                val cacheKey = PhoneNumberNormalizer.normalize(number).ifBlank { number.trim() }
                if (cacheKey.isNotEmpty() && (cachedName != null || cachedPhoto != null)) {
                    val prev = cachedFromRows[cacheKey]
                    cachedFromRows[cacheKey] = (cachedName ?: prev?.first) to (cachedPhoto ?: prev?.second)
                }
                val needsLookup = canLookupContacts &&
                    number.isNotBlank() &&
                    (cachedName == null || cachedPhoto == null)
                val resolved = if (needsLookup) {
                    lookupCache.getOrPut(cacheKey) { lookupContact(number) }
                } else {
                    null
                }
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
                        name = cachedName ?: resolved?.first,
                        number = number,
                        type = mappedType,
                        timestampMillis = cursor.getLong(dateIdx),
                        durationSeconds = if (durIdx >= 0) cursor.getLong(durIdx) else 0L,
                        photoUri = cachedPhoto ?: resolved?.second
                    )
                )
            }
        }

        // Backfill fresh call log entries whose system CACHED_NAME hasn't been populated yet
        // using sibling rows and our cached Room contacts so saved names appear immediately.
        val missingAny = entries.any { it.number.isNotBlank() && (it.name.isNullOrBlank() || it.photoUri.isNullOrBlank()) }
        if (!missingAny) return entries

        val needLocalFallback = entries.any { entry ->
            if (entry.number.isBlank()) return@any false
            val key = PhoneNumberNormalizer.normalize(entry.number).ifBlank { entry.number.trim() }
            val sibling = cachedFromRows[key]
            (entry.name.isNullOrBlank() && sibling?.first.isNullOrBlank()) ||
                (entry.photoUri.isNullOrBlank() && sibling?.second.isNullOrBlank())
        }
        val roomContactsByKey: Map<String, Pair<String?, String?>> = if (needLocalFallback) {
            buildLocalContactsIndex()
        } else {
            emptyMap()
        }

        return entries.map { entry ->
            if (entry.number.isBlank() || (!entry.name.isNullOrBlank() && !entry.photoUri.isNullOrBlank())) {
                return@map entry
            }
            val key = PhoneNumberNormalizer.normalize(entry.number).ifBlank { entry.number.trim() }
            val sibling = cachedFromRows[key]
            val local = roomContactsByKey[key]
            val resolvedName = entry.name?.takeIf { it.isNotBlank() }
                ?: sibling?.first?.takeIf { it.isNotBlank() }
                ?: local?.first?.takeIf { it.isNotBlank() }
            val resolvedPhoto = entry.photoUri?.takeIf { it.isNotBlank() }
                ?: sibling?.second?.takeIf { it.isNotBlank() }
                ?: local?.second?.takeIf { it.isNotBlank() }
            if (resolvedName == entry.name && resolvedPhoto == entry.photoUri) {
                entry
            } else {
                entry.copy(name = resolvedName, photoUri = resolvedPhoto)
            }
        }
    }

    private suspend fun buildLocalContactsIndex(): Map<String, Pair<String?, String?>> {
        val map = HashMap<String, Pair<String?, String?>>()
        val contacts = runCatching { contactLocalDataSource.getAllContacts() }.getOrDefault(emptyList())
        for (contact in contacts) {
            val name = contact.name.takeIf { it.isNotBlank() }
            val photo = contact.photoUri?.takeIf { it.isNotBlank() }
            if (name == null && photo == null) continue
            val k1 = PhoneNumberNormalizer.normalize(contact.phoneNumber)
            if (k1.isNotEmpty()) map.putIfAbsent(k1, name to photo)
            val secondary = contact.phoneNumber2
            if (!secondary.isNullOrBlank()) {
                val k2 = PhoneNumberNormalizer.normalize(secondary)
                if (k2.isNotEmpty()) map.putIfAbsent(k2, name to photo)
            }
        }
        return map
    }

    private fun lookupContact(number: String): Pair<String?, String?> {
        val trimmed = number.trim()
        val direct = queryPhoneLookup(trimmed)
        if (!direct.first.isNullOrBlank() && !direct.second.isNullOrBlank()) return direct
        val normalized = PhoneNumberNormalizer.normalize(trimmed)
        if (normalized.length >= 7 && normalized != trimmed) {
            val fallback = queryPhoneLookup(normalized)
            return (direct.first ?: fallback.first) to (direct.second ?: fallback.second)
        }
        return direct
    }

    private fun queryPhoneLookup(value: String): Pair<String?, String?> {
        val lookupUri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(value)
        )
        val projection = arrayOf(
            ContactsContract.PhoneLookup.DISPLAY_NAME,
            ContactsContract.PhoneLookup.PHOTO_URI,
            ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI
        )
        return runCatching {
            context.contentResolver.query(lookupUri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null to null
                val nameIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
                val photoIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.PHOTO_URI)
                val thumbIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI)
                val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } else null
                val photo = (if (photoIdx >= 0) cursor.getString(photoIdx) else null)
                    ?: (if (thumbIdx >= 0) cursor.getString(thumbIdx) else null)
                name to photo
            } ?: (null to null)
        }.getOrDefault(null to null)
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

    private fun CallType.toProviderType(): Int = when (this) {
        CallType.INCOMING -> CallLog.Calls.INCOMING_TYPE
        CallType.OUTGOING -> CallLog.Calls.OUTGOING_TYPE
        CallType.MISSED -> CallLog.Calls.MISSED_TYPE
        CallType.REJECTED -> CallLog.Calls.REJECTED_TYPE
        CallType.BLOCKED -> CallLog.Calls.BLOCKED_TYPE
    }
}

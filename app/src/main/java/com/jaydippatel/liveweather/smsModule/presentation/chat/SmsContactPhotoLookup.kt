package com.jaydippatel.liveweather.smsModule.presentation.chat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

object SmsContactPhotoLookup {

    private val cache = mutableMapOf<String, String?>()

    fun photoUri(context: Context, number: String): String? {
        val key = number.filter { it.isDigit() || it == '+' }.ifBlank { number.trim() }
        if (key.isBlank()) return null
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return null
        cache[key]?.let { return it }
        if (cache.containsKey(key)) return null
        val resolved = queryPhotoUri(context, number)
        cache[key] = resolved
        return resolved
    }

    private fun queryPhotoUri(context: Context, number: String): String? {
        return runCatching {
            val lookupUri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(number.trim())
            )
            context.contentResolver.query(
                lookupUri,
                arrayOf(
                    ContactsContract.PhoneLookup.PHOTO_URI,
                    ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val photoIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.PHOTO_URI)
                val thumbIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI)
                val photo = if (photoIdx >= 0) cursor.getString(photoIdx) else null
                val thumb = if (thumbIdx >= 0) cursor.getString(thumbIdx) else null
                photo?.takeIf { it.isNotBlank() } ?: thumb?.takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }
}

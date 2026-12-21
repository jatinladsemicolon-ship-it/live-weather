package com.jaydippatel.liveweather.smsModule.data.repository

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.domain.model.Participant
import com.jaydippatel.liveweather.smsModule.domain.repository.ContactLookupRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContactLookupRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: DispatcherProvider
) : ContactLookupRepository {

    private val cache = ConcurrentHashMap<String, Participant>()

    override suspend fun resolveParticipant(address: String): Participant = withContext(dispatchers.io) {
        if (address.isBlank()) {
            return@withContext Participant(id = address, address = address)
        }
        val cached = cache[address]
        if (cached != null && (cached.displayName != null || cached.avatarUri != null)) {
            return@withContext cached
        }

        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) {
            return@withContext cached ?: Participant(id = address, address = address)
        }

        val cleanAddress = address.trim()
        val resolved = runCatching {
            val lookupUri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(cleanAddress)
            )
            val projection = arrayOf(
                ContactsContract.PhoneLookup.DISPLAY_NAME,
                ContactsContract.PhoneLookup.PHOTO_URI,
                ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI
            )
            context.contentResolver.query(lookupUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
                    val photoIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.PHOTO_URI)
                    val thumbIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI)
                    val photoUri = if (photoIdx >= 0) cursor.getString(photoIdx) else null
                    val thumbUri = if (thumbIdx >= 0) cursor.getString(thumbIdx) else null
                    Participant(
                        id = address,
                        address = address,
                        displayName = if (nameIdx >= 0) cursor.getString(nameIdx) else null,
                        avatarUri = photoUri ?: thumbUri
                    )
                } else {
                    null
                }
            }
        }.getOrNull() ?: Participant(id = address, address = address)

        cache[address] = resolved
        resolved
    }

    override suspend fun resolveParticipants(addresses: List<String>): Map<String, Participant> {
        val result = LinkedHashMap<String, Participant>(addresses.size)
        for (address in addresses.distinct()) {
            result[address] = resolveParticipant(address)
        }
        return result
    }
}

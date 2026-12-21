package com.jaydippatel.liveweather.contactModule.data.provider

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.contactModule.core.ContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.core.PhoneNumberNormalizer
import com.jaydippatel.liveweather.contactModule.domain.model.Contact
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

interface ContactsProviderDataSource {
    suspend fun fetchAllContacts(): List<Contact>
    suspend fun isNumberSaved(number: String): Boolean
    suspend fun insertContact(contact: Contact): Contact
    suspend fun updateContact(contact: Contact): Contact
    suspend fun deleteContact(contactId: Long)
    suspend fun setFavorite(contactId: Long, isFavorite: Boolean)
}

@Singleton
class AndroidContactsProviderDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatchers: ContactDispatcherProvider
) : ContactsProviderDataSource {

    override suspend fun fetchAllContacts(): List<Contact> = withContext(dispatchers.io) {
        ensureReadPermission()
        val resolver = context.contentResolver

        val phoneMap = mutableMapOf<Long, MutableList<String>>()
        val emailMap = mutableMapOf<Long, MutableList<String>>()
        val companyMap = mutableMapOf<Long, String>()
        val titleMap = mutableMapOf<Long, String>()
        val notesMap = mutableMapOf<Long, String>()
        val addressMap = mutableMapOf<Long, String>()
        val websiteMap = mutableMapOf<Long, String>()
        val birthdayMap = mutableMapOf<Long, String>()

        resolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(
                ContactsContract.Data.CONTACT_ID,
                ContactsContract.Data.MIMETYPE,
                ContactsContract.Data.DATA1,
                ContactsContract.Data.DATA2,
                ContactsContract.Data.DATA4
            ),
            null,
            null,
            null
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndex(ContactsContract.Data.CONTACT_ID)
            val mimeIdx = cursor.getColumnIndex(ContactsContract.Data.MIMETYPE)
            val d1Idx = cursor.getColumnIndex(ContactsContract.Data.DATA1)
            val d2Idx = cursor.getColumnIndex(ContactsContract.Data.DATA2)
            val d4Idx = cursor.getColumnIndex(ContactsContract.Data.DATA4)
            if (idIdx < 0 || mimeIdx < 0 || d1Idx < 0) return@use

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIdx)
                val mime = cursor.getString(mimeIdx) ?: continue
                val d1 = cursor.getString(d1Idx).orEmpty()
                when (mime) {
                    ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> {
                        if (d1.isNotBlank()) {
                            val list = phoneMap.getOrPut(id) { mutableListOf() }
                            if (list.none { PhoneNumberNormalizer.areEqual(it, d1) }) {
                                list.add(d1)
                            }
                        }
                    }
                    ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> {
                        if (d1.isNotBlank()) emailMap.getOrPut(id) { mutableListOf() }.add(d1)
                    }
                    ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE -> {
                        if (d1.isNotBlank()) companyMap.putIfAbsent(id, d1)
                        val title = if (d4Idx >= 0) cursor.getString(d4Idx).orEmpty() else ""
                        if (title.isNotBlank()) titleMap.putIfAbsent(id, title)
                    }
                    ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE -> {
                        if (d1.isNotBlank()) notesMap.putIfAbsent(id, d1)
                    }
                    ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE -> {
                        if (d1.isNotBlank()) addressMap.putIfAbsent(id, d1)
                    }
                    ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE -> {
                        if (d1.isNotBlank()) websiteMap.putIfAbsent(id, d1)
                    }
                    ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE -> {
                        val eventType = if (d2Idx >= 0) cursor.getInt(d2Idx) else -1
                        if (eventType == ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY && d1.isNotBlank()) {
                            birthdayMap.putIfAbsent(id, d1)
                        }
                    }
                }
            }
        }

        val contacts = mutableListOf<Contact>()
        resolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            arrayOf(
                ContactsContract.Contacts._ID,
                ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                ContactsContract.Contacts.PHOTO_URI,
                ContactsContract.Contacts.STARRED
            ),
            "${ContactsContract.Contacts.HAS_PHONE_NUMBER} > 0",
            null,
            "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC"
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndex(ContactsContract.Contacts._ID)
            val nameIdx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
            val photoIdx = cursor.getColumnIndex(ContactsContract.Contacts.PHOTO_URI)
            val starIdx = cursor.getColumnIndex(ContactsContract.Contacts.STARRED)
            if (idIdx < 0) return@use

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIdx)
                val phones = phoneMap[id].orEmpty()
                if (phones.isEmpty()) continue
                val emails = emailMap[id].orEmpty()
                val name = (if (nameIdx >= 0) cursor.getString(nameIdx) else null).orEmpty()
                contacts.add(
                    Contact(
                        id = id,
                        name = name.ifBlank { phones.first() },
                        phoneNumber = phones.first(),
                        phoneNumber2 = phones.getOrNull(1),
                        extraNumbers = if (phones.size > 2) phones.drop(2) else emptyList(),
                        email = emails.firstOrNull(),
                        extraEmails = if (emails.size > 1) emails.drop(1) else emptyList(),
                        photoUri = if (photoIdx >= 0) cursor.getString(photoIdx) else null,
                        isFavorite = starIdx >= 0 && cursor.getInt(starIdx) == 1,
                        address = addressMap[id],
                        notes = notesMap[id],
                        website = websiteMap[id],
                        birthday = birthdayMap[id],
                        company = companyMap[id],
                        jobTitle = titleMap[id]
                    )
                )
            }
        }
        contacts
    }

    override suspend fun isNumberSaved(number: String): Boolean = withContext(dispatchers.io) {
        if (number.isBlank()) return@withContext false
        if (!hasPermission(Manifest.permission.READ_CONTACTS)) return@withContext false
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(number)
        )
        runCatching {
            context.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)
                ?.use { it.moveToFirst() } == true
        }.getOrDefault(false)
    }

    override suspend fun insertContact(contact: Contact): Contact = withContext(dispatchers.io) {
        ensureWritePermission()
        val ops = ArrayList<ContentProviderOperation>()
        ops.add(
            ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                .build()
        )
        ops.add(
            ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                .withValue(
                    ContactsContract.Data.MIMETYPE,
                    ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                )
                .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, contact.name)
                .build()
        )
        ops.add(
            ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                .withValue(
                    ContactsContract.Data.MIMETYPE,
                    ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                )
                .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, contact.phoneNumber)
                .withValue(
                    ContactsContract.CommonDataKinds.Phone.TYPE,
                    ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                )
                .build()
        )
        if (!contact.email.isNullOrBlank()) {
            ops.add(
                ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValue(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE
                    )
                    .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, contact.email)
                    .build()
            )
        }
        val results = context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
        val rawUri = results.firstOrNull()?.uri
        val rawId = rawUri?.let { ContentUris.parseId(it) }
        val contactId = rawId?.let { lookupContactIdFromRaw(it) }
        contact.copy(id = contactId)
    }

    override suspend fun updateContact(contact: Contact): Contact = withContext(dispatchers.io) {
        ensureWritePermission()
        val contactId = contact.id ?: throw IllegalStateException("Contact ID required for update")
        val ops = ArrayList<ContentProviderOperation>()
        ops.add(
            ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                .withSelection(
                    "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                    arrayOf(
                        contactId.toString(),
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                    )
                )
                .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, contact.name)
                .build()
        )
        ops.add(
            ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                .withSelection(
                    "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ?",
                    arrayOf(
                        contactId.toString(),
                        ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                    )
                )
                .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, contact.phoneNumber)
                .build()
        )
        context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
        contact
    }

    override suspend fun deleteContact(contactId: Long) {
        withContext(dispatchers.io) {
            ensureWritePermission()
            val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
            context.contentResolver.delete(uri, null, null)
        }
    }

    override suspend fun setFavorite(contactId: Long, isFavorite: Boolean) {
        withContext(dispatchers.io) {
            ensureWritePermission()
            val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
            val values = ContentValues().apply {
                put(ContactsContract.Contacts.STARRED, if (isFavorite) 1 else 0)
            }
            context.contentResolver.update(uri, values, null, null)
        }
    }

    private fun lookupContactIdFromRaw(rawId: Long): Long? {
        return context.contentResolver.query(
            ContactsContract.RawContacts.CONTENT_URI,
            arrayOf(ContactsContract.RawContacts.CONTACT_ID),
            "${ContactsContract.RawContacts._ID} = ?",
            arrayOf(rawId.toString()),
            null
        )?.use { c ->
            if (c.moveToFirst()) c.getLong(0) else null
        }
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun ensureReadPermission() {
        if (!hasPermission(Manifest.permission.READ_CONTACTS)) {
            throw SecurityException("READ_CONTACTS permission not granted")
        }
    }

    private fun ensureWritePermission() {
        if (!hasPermission(Manifest.permission.WRITE_CONTACTS)) {
            throw SecurityException("WRITE_CONTACTS permission not granted")
        }
    }
}

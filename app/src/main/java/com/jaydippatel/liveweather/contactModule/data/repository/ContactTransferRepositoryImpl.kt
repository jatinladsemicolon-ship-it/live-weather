package com.jaydippatel.liveweather.contactModule.data.repository

import android.Manifest
import android.content.ContentProviderOperation
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.contactModule.core.ContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.core.ContactError
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.data.mapper.ContactErrorMapper
import com.jaydippatel.liveweather.contactModule.data.provider.ContactsProviderDataSource
import com.jaydippatel.liveweather.contactModule.data.vcard.VCardCodec
import com.jaydippatel.liveweather.contactModule.data.vcard.VCardContact
import com.jaydippatel.liveweather.contactModule.data.vcard.VCardPhone
import com.jaydippatel.liveweather.contactModule.domain.repository.ContactTransferRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContactTransferRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val providerDataSource: ContactsProviderDataSource,
    private val errorMapper: ContactErrorMapper,
    private val dispatchers: ContactDispatcherProvider
) : ContactTransferRepository {

    override suspend fun exportAllToVcf(): ContactResult<String> = withContext(dispatchers.io) {
        runCatching {
            val contacts = providerDataSource.fetchAllContacts()
            ContactResult.Success(VCardCodec.format(contacts))
        }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
    }

    override suspend fun importFromVcf(vcfText: String): ContactResult<Int> = withContext(dispatchers.io) {
        if (!hasPermission(Manifest.permission.WRITE_CONTACTS)) {
            return@withContext ContactResult.Error(ContactError.PermissionDenied)
        }
        runCatching {
            var inserted = 0
            VCardCodec.parse(vcfText).forEach { card ->
                if (!card.hasContent()) return@forEach
                val wrote = try {
                    insertCard(card)
                } catch (security: SecurityException) {
                    throw security
                } catch (_: Exception) {
                    false
                }
                if (wrote) inserted++
            }
            ContactResult.Success(inserted)
        }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
    }

    private fun insertCard(card: VCardContact): Boolean {
        val displayName = card.displayName().ifBlank {
            card.phones.firstOrNull()?.number
                ?: card.emails.firstOrNull()
                ?: card.organization
        }.trim()
        if (displayName.isEmpty() && card.note.isBlank() && card.address.isBlank()) return false

        val ops = ArrayList<ContentProviderOperation>()
        ops.add(
            ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                .build()
        )
        val nameInsert = ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
            .withValue(
                ContactsContract.Data.MIMETYPE,
                ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
            )
            .withValue(
                ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME,
                displayName.ifBlank { card.note.ifBlank { card.address } }
            )
        if (card.givenName.isNotBlank()) {
            nameInsert.withValue(ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME, card.givenName)
        }
        if (card.familyName.isNotBlank()) {
            nameInsert.withValue(ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME, card.familyName)
        }
        if (card.namePrefix.isNotBlank()) {
            nameInsert.withValue(ContactsContract.CommonDataKinds.StructuredName.PREFIX, card.namePrefix)
        }
        if (card.nameSuffix.isNotBlank()) {
            nameInsert.withValue(ContactsContract.CommonDataKinds.StructuredName.SUFFIX, card.nameSuffix)
        }
        ops.add(nameInsert.build())
        card.phones.forEach { phone -> ops.add(phoneInsert(phone)) }
        card.emails.forEach { email -> ops.add(emailInsert(email)) }
        if (card.organization.isNotBlank() || card.title.isNotBlank()) {
            ops.add(organizationInsert(card))
        }
        if (card.note.isNotBlank()) ops.add(noteInsert(card.note))
        if (card.address.isNotBlank()) ops.add(addressInsert(card.address))
        context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
        return true
    }

    private fun phoneInsert(phone: VCardPhone): ContentProviderOperation =
        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
            .withValue(
                ContactsContract.Data.MIMETYPE,
                ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
            )
            .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phone.number)
            .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, phoneType(phone.typeToken))
            .build()

    private fun emailInsert(email: String): ContentProviderOperation =
        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
            .withValue(
                ContactsContract.Data.MIMETYPE,
                ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE
            )
            .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, email)
            .withValue(
                ContactsContract.CommonDataKinds.Email.TYPE,
                ContactsContract.CommonDataKinds.Email.TYPE_HOME
            )
            .build()

    private fun organizationInsert(card: VCardContact): ContentProviderOperation {
        val insert = ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
            .withValue(
                ContactsContract.Data.MIMETYPE,
                ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE
            )
        if (card.organization.isNotBlank()) {
            insert.withValue(ContactsContract.CommonDataKinds.Organization.COMPANY, card.organization)
        }
        if (card.title.isNotBlank()) {
            insert.withValue(ContactsContract.CommonDataKinds.Organization.TITLE, card.title)
        }
        return insert.build()
    }

    private fun noteInsert(note: String): ContentProviderOperation =
        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
            .withValue(
                ContactsContract.Data.MIMETYPE,
                ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE
            )
            .withValue(ContactsContract.CommonDataKinds.Note.NOTE, note)
            .build()

    private fun addressInsert(address: String): ContentProviderOperation =
        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
            .withValue(
                ContactsContract.Data.MIMETYPE,
                ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE
            )
            .withValue(ContactsContract.CommonDataKinds.StructuredPostal.FORMATTED_ADDRESS, address)
            .withValue(
                ContactsContract.CommonDataKinds.StructuredPostal.TYPE,
                ContactsContract.CommonDataKinds.StructuredPostal.TYPE_HOME
            )
            .build()

    private fun phoneType(token: String): Int = when (token.uppercase()) {
        "HOME" -> ContactsContract.CommonDataKinds.Phone.TYPE_HOME
        "WORK" -> ContactsContract.CommonDataKinds.Phone.TYPE_WORK
        "FAX", "FAXWORK" -> ContactsContract.CommonDataKinds.Phone.TYPE_FAX_WORK
        else -> ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}

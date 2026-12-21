package com.jaydippatel.liveweather.contactModule.data.mapper

import android.database.sqlite.SQLiteException
import com.jaydippatel.liveweather.contactModule.core.ContactError
import com.jaydippatel.liveweather.contactModule.data.local.entity.BlockedCallNumberEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.CachedContactEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.RecycledContactEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.SpeedDialEntity
import com.jaydippatel.liveweather.contactModule.domain.model.BlockedCallNumber
import com.jaydippatel.liveweather.contactModule.domain.model.Contact
import com.jaydippatel.liveweather.contactModule.domain.model.RecycledContact
import com.jaydippatel.liveweather.contactModule.domain.model.SpeedDialEntry
import javax.inject.Inject
import javax.inject.Singleton

object ContactMappers {

    fun CachedContactEntity.toDomain(): Contact = Contact(
        id = id,
        name = name,
        phoneNumber = phoneNumber,
        phoneNumber2 = phoneNumber2,
        email = email,
        photoUri = photoUri,
        storageLocation = storageLocation,
        isFavorite = isFavorite,
        address = address,
        notes = notes,
        website = website,
        birthday = birthday,
        relationship = relationship,
        company = company,
        jobTitle = jobTitle
    )

    fun Contact.toEntity(): CachedContactEntity? {
        val contactId = id ?: return null
        return CachedContactEntity(
            id = contactId,
            name = name,
            phoneNumber = phoneNumber,
            phoneNumber2 = phoneNumber2,
            email = email,
            photoUri = photoUri,
            storageLocation = storageLocation,
            isFavorite = isFavorite,
            address = address,
            notes = notes,
            website = website,
            birthday = birthday,
            relationship = relationship,
            company = company,
            jobTitle = jobTitle
        )
    }

    fun SpeedDialEntity.toDomain(): SpeedDialEntry = SpeedDialEntry(
        key = key,
        name = name,
        number = number,
        photoUri = photoUri
    )

    fun SpeedDialEntry.toEntity(): SpeedDialEntity = SpeedDialEntity(
        key = key,
        name = name,
        number = number,
        photoUri = photoUri
    )

    fun RecycledContactEntity.toDomain(): RecycledContact = RecycledContact(
        id = id,
        contact = Contact(
            id = originalContactId,
            name = name,
            phoneNumber = phoneNumber,
            phoneNumber2 = phoneNumber2,
            email = email,
            photoUri = photoUri,
            storageLocation = storageLocation,
            isFavorite = isFavorite,
            company = company,
            jobTitle = jobTitle,
            notes = notes
        ),
        deletedAtMillis = deletedAtMillis
    )

    fun BlockedCallNumberEntity.toDomain(): BlockedCallNumber = BlockedCallNumber(
        normalizedNumber = normalizedNumber,
        displayNumber = displayNumber,
        contactName = contactName,
        blockedAtMillis = blockedAtMillis
    )
}

@Singleton
class ContactErrorMapper @Inject constructor() {
    fun map(throwable: Throwable): ContactError = when (throwable) {
        is SecurityException -> ContactError.PermissionDenied
        is SQLiteException -> ContactError.DatabaseError(throwable.message)
        is IllegalStateException -> ContactError.ProviderError(throwable.message)
        else -> ContactError.Unknown(throwable.message)
    }
}

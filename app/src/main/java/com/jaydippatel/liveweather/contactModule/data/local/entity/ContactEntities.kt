package com.jaydippatel.liveweather.contactModule.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "contact_cached_contacts",
    indices = [
        Index(value = ["name"]),
        Index(value = ["phoneNumber"])
    ]
)
data class CachedContactEntity(
    @PrimaryKey val id: Long,
    val name: String,
    val phoneNumber: String,
    val phoneNumber2: String? = null,
    val email: String? = null,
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

@Entity(tableName = "contact_speed_dials")
data class SpeedDialEntity(
    @PrimaryKey val key: Int,
    val name: String,
    val number: String,
    val photoUri: String? = null
)

@Entity(
    tableName = "contact_recycle_bin",
    indices = [Index(value = ["deletedAtMillis"])]
)
data class RecycledContactEntity(
    @PrimaryKey val id: String,
    val originalContactId: Long?,
    val name: String,
    val phoneNumber: String,
    val phoneNumber2: String? = null,
    val email: String? = null,
    val photoUri: String? = null,
    val storageLocation: String = "Phone",
    val isFavorite: Boolean = false,
    val company: String? = null,
    val jobTitle: String? = null,
    val notes: String? = null,
    val deletedAtMillis: Long
)

@Entity(tableName = "contact_blocked_numbers")
data class BlockedCallNumberEntity(
    @PrimaryKey val normalizedNumber: String,
    val displayNumber: String,
    val contactName: String? = null,
    val blockedAtMillis: Long
)

@Entity(
    tableName = "contact_quick_responses",
    indices = [Index(value = ["normalizedText"], unique = true)]
)
data class QuickCallResponseEntity(
    @PrimaryKey val id: String,
    val text: String,
    val normalizedText: String,
    val createdAtMillis: Long
)

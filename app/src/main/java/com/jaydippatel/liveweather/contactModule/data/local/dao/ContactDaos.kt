package com.jaydippatel.liveweather.contactModule.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.jaydippatel.liveweather.contactModule.data.local.entity.BlockedCallNumberEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.CachedContactEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.QuickCallResponseEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.RecycledContactEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.SpeedDialEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {
    @Query("SELECT * FROM contact_cached_contacts ORDER BY name COLLATE NOCASE ASC")
    fun observeContacts(): Flow<List<CachedContactEntity>>

    @Query("SELECT * FROM contact_cached_contacts WHERE isFavorite = 1 ORDER BY name COLLATE NOCASE ASC")
    fun observeFavoriteContacts(): Flow<List<CachedContactEntity>>

    @Query("SELECT * FROM contact_cached_contacts ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllContacts(): List<CachedContactEntity>

    @Query("SELECT * FROM contact_cached_contacts WHERE id = :contactId LIMIT 1")
    suspend fun getContactById(contactId: Long): CachedContactEntity?

    @Query(
        """
        SELECT * FROM contact_cached_contacts
        WHERE name LIKE '%' || :query || '%'
           OR phoneNumber LIKE '%' || :query || '%'
           OR phoneNumber2 LIKE '%' || :query || '%'
        ORDER BY name COLLATE NOCASE ASC
        """
    )
    suspend fun searchContacts(query: String): List<CachedContactEntity>

    @Query(
        """
        SELECT * FROM contact_cached_contacts
        WHERE name LIKE '%' || :escapedQuery || '%' ESCAPE '\'
           OR phoneNumber LIKE '%' || :escapedQuery || '%' ESCAPE '\'
           OR IFNULL(phoneNumber2, '') LIKE '%' || :escapedQuery || '%' ESCAPE '\'
           OR (
                :digits != '' AND (
                    REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(phoneNumber, ' ', ''), '-', ''), '(', ''), ')', ''), '+', ''), '.', ''), '/', '')
                        LIKE '%' || :digits || '%'
                    OR REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(IFNULL(phoneNumber2, ''), ' ', ''), '-', ''), '(', ''), ')', ''), '+', ''), '.', ''), '/', '')
                        LIKE '%' || :digits || '%'
                )
           )
        ORDER BY name COLLATE NOCASE ASC
        LIMIT :candidateLimit
        """
    )
    suspend fun searchContactsForUnified(
        escapedQuery: String,
        digits: String,
        candidateLimit: Int
    ): List<CachedContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContacts(contacts: List<CachedContactEntity>)

    @Query("DELETE FROM contact_cached_contacts")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(contacts: List<CachedContactEntity>) {
        clearAll()
        if (contacts.isNotEmpty()) upsertContacts(contacts)
    }

    @Query("UPDATE contact_cached_contacts SET isFavorite = :isFavorite WHERE id = :contactId")
    suspend fun setFavorite(contactId: Long, isFavorite: Boolean)

    @Query("DELETE FROM contact_cached_contacts WHERE id = :contactId")
    suspend fun deleteById(contactId: Long)
}

@Dao
interface SpeedDialDao {
    @Query("SELECT * FROM contact_speed_dials ORDER BY `key` ASC")
    fun observeSpeedDials(): Flow<List<SpeedDialEntity>>

    @Query("SELECT * FROM contact_speed_dials WHERE `key` = :key LIMIT 1")
    suspend fun getSpeedDial(key: Int): SpeedDialEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: SpeedDialEntity)

    @Query("DELETE FROM contact_speed_dials WHERE `key` = :key")
    suspend fun delete(key: Int)
}

@Dao
interface RecycleBinDao {
    @Query("SELECT * FROM contact_recycle_bin ORDER BY deletedAtMillis DESC")
    fun observeRecycledContacts(): Flow<List<RecycledContactEntity>>

    @Query("SELECT * FROM contact_recycle_bin WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RecycledContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecycledContactEntity)

    @Query("DELETE FROM contact_recycle_bin WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM contact_recycle_bin")
    suspend fun clearAll()

    @Query("DELETE FROM contact_recycle_bin WHERE deletedAtMillis < :cutoffMillis")
    suspend fun purgeOlderThan(cutoffMillis: Long): Int
}

@Dao
interface BlockedCallNumberDao {
    @Query("SELECT * FROM contact_blocked_numbers ORDER BY blockedAtMillis DESC")
    fun observeBlockedNumbers(): Flow<List<BlockedCallNumberEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM contact_blocked_numbers WHERE normalizedNumber = :normalizedNumber)")
    suspend fun isBlocked(normalizedNumber: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BlockedCallNumberEntity)

    @Query("DELETE FROM contact_blocked_numbers WHERE normalizedNumber = :normalizedNumber")
    suspend fun delete(normalizedNumber: String)
}

@Dao
interface QuickCallResponseDao {
    @Query("SELECT * FROM contact_quick_responses ORDER BY text ASC")
    fun observeCustomQuickResponses(): Flow<List<QuickCallResponseEntity>>

    @Query("SELECT * FROM contact_quick_responses WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): QuickCallResponseEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM contact_quick_responses WHERE normalizedText = :normalizedText)")
    suspend fun existsByNormalizedText(normalizedText: String): Boolean

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: QuickCallResponseEntity)

    @Query("DELETE FROM contact_quick_responses WHERE id = :id")
    suspend fun deleteById(id: String)
}

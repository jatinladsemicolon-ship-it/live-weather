package com.jaydippatel.liveweather.contactModule.presentation.recyclebin

import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.core.ContactConstants
import com.jaydippatel.liveweather.contactModule.domain.model.RecycledContact
import kotlin.math.abs

object RecycleBinMapper {

    private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L

    private val avatarColors = intArrayOf(
        R.color.sms_avatar_purple,
        R.color.sms_avatar_pink,
        R.color.sms_avatar_blue,
        R.color.sms_avatar_orange,
        R.color.sms_avatar_red,
        R.color.sms_avatar_cyan
    )

    fun map(contacts: List<RecycledContact>, autoDeleteEnabled: Boolean, nowMillis: Long): List<RecycleBinRow> {
        return contacts.map { recycled ->
            val name = recycled.contact.name.ifBlank { recycled.contact.phoneNumber }
            RecycleBinRow(
                id = recycled.id,
                name = name.ifBlank { recycled.contact.phoneNumber },
                photoUri = recycled.contact.photoUri,
                avatarLetter = avatarLetter(name),
                avatarColorRes = avatarColors[abs(name.hashCode()) % avatarColors.size],
                daysLeft = if (autoDeleteEnabled) daysLeft(recycled.deletedAtMillis, nowMillis) else null
            )
        }
    }

    fun expiredCutoff(nowMillis: Long): Long =
        nowMillis - ContactConstants.RECYCLE_BIN_RETENTION_DAYS * MILLIS_PER_DAY

    private fun daysLeft(deletedAtMillis: Long, nowMillis: Long): Int {
        val daysPassed = ((nowMillis - deletedAtMillis) / MILLIS_PER_DAY).toInt()
        return (ContactConstants.RECYCLE_BIN_RETENTION_DAYS.toInt() - daysPassed).coerceAtLeast(0)
    }

    private fun avatarLetter(seed: String): String {
        val letter = seed.firstOrNull { it.isLetter() }
        return letter?.uppercaseChar()?.toString() ?: "#"
    }
}

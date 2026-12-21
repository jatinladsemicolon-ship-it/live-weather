package com.jaydippatel.liveweather.smsModule.presentation.selectcontact

import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.domain.model.Contact
import kotlin.math.abs

object SelectContactMapper {

    private val avatarColors = intArrayOf(
        R.color.sms_avatar_purple,
        R.color.sms_avatar_pink,
        R.color.sms_avatar_blue,
        R.color.sms_avatar_orange,
        R.color.sms_avatar_red,
        R.color.sms_avatar_cyan
    )

    fun toPerson(contact: Contact): SelectContactPerson? {
        val id = contact.id ?: return null
        val number = contact.phoneNumber.trim()
        if (number.isEmpty()) return null
        val name = contact.name.trim().ifBlank { number }
        return SelectContactPerson(
            id = id,
            name = name,
            number = number,
            photoUri = contact.photoUri?.takeIf { it.isNotBlank() },
            isFavorite = contact.isFavorite
        )
    }

    fun numberKey(number: String): String {
        val digits = number.filter { it.isDigit() }
        return if (digits.length >= 10) digits.takeLast(10) else digits.ifBlank { number.trim() }
    }

    fun sectionLetter(name: String): String {
        val first = name.trim().firstOrNull()?.uppercaseChar() ?: return "#"
        return if (first in 'A'..'Z') first.toString() else "#"
    }

    fun initial(name: String): String {
        val letter = name.trim().firstOrNull { it.isLetter() } ?: return "#"
        return letter.uppercaseChar().toString()
    }

    fun avatarColor(key: String, colored: Boolean): Int {
        if (!colored) return R.color.sms_primary
        return avatarColors[abs(key.hashCode()) % avatarColors.size]
    }

    fun buildItems(
        contacts: List<SelectContactPerson>,
        query: String,
        selectedKeys: Set<String>,
        selectionVisible: Boolean,
        coloredAvatars: Boolean
    ): List<SelectContactListItem> {
        val trimmed = query.trim()
        val compact = trimmed.replace("-", "")
        val filtered = if (trimmed.isEmpty()) {
            contacts
        } else {
            contacts.filter { person ->
                person.name.contains(trimmed, ignoreCase = true) ||
                    person.name.replace("-", "").contains(compact, ignoreCase = true) ||
                    person.number.contains(trimmed, ignoreCase = true) ||
                    person.number.replace("-", "").contains(compact, ignoreCase = true)
            }
        }
        val items = mutableListOf<SelectContactListItem>()
        if (trimmed.isNotEmpty()) {
            items += SelectContactListItem.SendTo(compact.ifBlank { trimmed })
        }
        val favorites = filtered.filter { it.isFavorite }.sortedBy { it.name.lowercase() }
        if (favorites.isNotEmpty()) {
            items += SelectContactListItem.Header(SelectContactSection.Favorite)
            favorites.forEach { person ->
                items += personItem(person, selectedKeys, selectionVisible, coloredAvatars)
            }
        }
        val others = filtered.filterNot { it.isFavorite }
        val grouped = others.groupBy { sectionLetter(it.name) }
        val letters = grouped.keys.sortedWith(compareBy { if (it == "#") "{" else it })
        letters.forEach { letter ->
            val people = grouped.getValue(letter).sortedBy { it.name.lowercase() }
            items += SelectContactListItem.Header(SelectContactSection.Letter(letter))
            people.forEach { person ->
                items += personItem(person, selectedKeys, selectionVisible, coloredAvatars)
            }
        }
        return items
    }

    fun indexLetters(items: List<SelectContactListItem>): List<String> {
        return items.mapNotNull { item ->
            val header = item as? SelectContactListItem.Header ?: return@mapNotNull null
            (header.section as? SelectContactSection.Letter)?.value
        }.distinct()
    }

    private fun personItem(
        person: SelectContactPerson,
        selectedKeys: Set<String>,
        selectionVisible: Boolean,
        coloredAvatars: Boolean
    ): SelectContactListItem.Person {
        val key = numberKey(person.number)
        return SelectContactListItem.Person(
            contact = person,
            avatarColorRes = avatarColor(person.name.ifBlank { person.number }, coloredAvatars),
            initial = initial(person.name),
            selectionVisible = selectionVisible,
            selected = selectedKeys.contains(key)
        )
    }
}

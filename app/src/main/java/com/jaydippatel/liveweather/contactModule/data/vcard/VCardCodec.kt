package com.jaydippatel.liveweather.contactModule.data.vcard

import com.jaydippatel.liveweather.contactModule.domain.model.Contact

internal data class VCardPhone(
    val number: String,
    val typeToken: String
)

internal data class VCardContact(
    val formattedName: String = "",
    val familyName: String = "",
    val givenName: String = "",
    val additionalName: String = "",
    val namePrefix: String = "",
    val nameSuffix: String = "",
    val phones: List<VCardPhone> = emptyList(),
    val emails: List<String> = emptyList(),
    val organization: String = "",
    val title: String = "",
    val note: String = "",
    val address: String = ""
) {
    fun displayName(): String {
        val formatted = formattedName.trim()
        if (formatted.isNotEmpty()) return formatted
        return listOf(namePrefix, givenName, additionalName, familyName, nameSuffix)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
    }

    fun hasContent(): Boolean {
        return displayName().isNotEmpty() ||
            phones.isNotEmpty() ||
            emails.isNotEmpty() ||
            organization.isNotBlank() ||
            title.isNotBlank() ||
            note.isNotBlank() ||
            address.isNotBlank()
    }
}

internal object VCardCodec {

    fun format(contacts: List<Contact>): String {
        if (contacts.isEmpty()) return ""
        return buildString {
            contacts.forEach { contact ->
                appendCard(contact)
            }
        }
    }

    fun parse(vcfText: String): List<VCardContact> {
        if (vcfText.isBlank()) return emptyList()
        val unfolded = unfold(vcfText.removePrefix("\uFEFF"))
        val cards = mutableListOf<VCardContact>()
        var builder: Builder? = null
        unfolded.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            when {
                line.equals("BEGIN:VCARD", ignoreCase = true) -> builder = Builder()
                line.equals("END:VCARD", ignoreCase = true) -> {
                    builder?.build()?.let { cards.add(it) }
                    builder = null
                }
                builder != null -> applyProperty(builder!!, line)
            }
        }
        builder?.build()?.let { cards.add(it) }
        return cards
    }

    private fun StringBuilder.appendCard(contact: Contact) {
        val phones = contact.phones()
        val emails = contact.emails()
        val displayName = contact.name.trim().ifBlank { phones.firstOrNull().orEmpty() }
        val (family, given) = splitName(displayName)
        append("BEGIN:VCARD\r\n")
        append("VERSION:3.0\r\n")
        if (displayName.isNotEmpty()) {
            append("FN:").append(escape(displayName)).append("\r\n")
            append("N:")
                .append(escape(family))
                .append(';')
                .append(escape(given))
                .append(";;;\r\n")
        }
        phones.forEach { number ->
            append("TEL;TYPE=CELL:").append(escape(number)).append("\r\n")
        }
        emails.forEach { email ->
            append("EMAIL;TYPE=INTERNET:").append(escape(email)).append("\r\n")
        }
        contact.company?.trim()?.takeIf { it.isNotEmpty() }?.let { company ->
            append("ORG:").append(escape(company)).append("\r\n")
        }
        contact.jobTitle?.trim()?.takeIf { it.isNotEmpty() }?.let { title ->
            append("TITLE:").append(escape(title)).append("\r\n")
        }
        contact.notes?.trim()?.takeIf { it.isNotEmpty() }?.let { note ->
            append("NOTE:").append(escape(note)).append("\r\n")
        }
        contact.address?.trim()?.takeIf { it.isNotEmpty() }?.let { address ->
            append("ADR;TYPE=HOME:;;").append(escape(address)).append(";;;;\r\n")
        }
        append("END:VCARD\r\n")
    }

    private fun Contact.phones(): List<String> {
        val values = mutableListOf<String>()
        fun add(number: String?) {
            val trimmed = number?.trim().orEmpty()
            if (trimmed.isNotEmpty() && values.none { it == trimmed }) values.add(trimmed)
        }
        add(phoneNumber)
        add(phoneNumber2)
        extraNumbers.forEach { add(it) }
        return values
    }

    private fun Contact.emails(): List<String> {
        val values = mutableListOf<String>()
        fun add(email: String?) {
            val trimmed = email?.trim().orEmpty()
            if (trimmed.isNotEmpty() && values.none { it.equals(trimmed, ignoreCase = true) }) {
                values.add(trimmed)
            }
        }
        add(email)
        extraEmails.forEach { add(it) }
        return values
    }

    private fun splitName(name: String): Pair<String, String> {
        val trimmed = name.trim()
        val space = trimmed.lastIndexOf(' ')
        if (space <= 0) return "" to trimmed
        return trimmed.substring(space + 1).trim() to trimmed.substring(0, space).trim()
    }

    private fun applyProperty(builder: Builder, line: String) {
        val property = parseProperty(line) ?: return
        val value = property.value.trim()
        if (value.isEmpty() && property.name != "N" && property.name != "ADR") return
        when (property.name) {
            "FN" -> if (builder.formattedName.isBlank()) builder.formattedName = unescape(value)
            "N" -> applyName(builder, value)
            "TEL" -> {
                val number = normalizePhone(unescape(value))
                if (number.isNotEmpty() && builder.phones.none { it.number == number }) {
                    builder.phones.add(VCardPhone(number, preferredPhoneType(property.types)))
                }
            }
            "EMAIL" -> {
                val email = unescape(value).trim()
                if (email.isNotEmpty() && builder.emails.none { it.equals(email, ignoreCase = true) }) {
                    builder.emails.add(email)
                }
            }
            "ORG" -> if (builder.organization.isBlank()) {
                builder.organization = splitStructured(value)
                    .filter { it.isNotBlank() }
                    .joinToString(", ")
            }
            "TITLE" -> if (builder.title.isBlank()) builder.title = unescape(value).trim()
            "NOTE" -> {
                val note = unescape(value).trim()
                if (note.isNotEmpty()) builder.notes.add(note)
            }
            "ADR" -> {
                val address = splitStructured(value)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .joinToString(", ")
                if (address.isNotEmpty()) builder.addresses.add(address)
            }
        }
    }

    private fun applyName(builder: Builder, value: String) {
        val parts = splitStructured(value)
        fun part(index: Int): String = parts.getOrNull(index)?.trim().orEmpty()
        if (builder.familyName.isBlank()) builder.familyName = part(0)
        if (builder.givenName.isBlank()) builder.givenName = part(1)
        if (builder.additionalName.isBlank()) builder.additionalName = part(2)
        if (builder.namePrefix.isBlank()) builder.namePrefix = part(3)
        if (builder.nameSuffix.isBlank()) builder.nameSuffix = part(4)
    }

    private fun parseProperty(line: String): Property? {
        val colon = indexOfUnescaped(line, ':')
        if (colon <= 0) return null
        val left = line.substring(0, colon)
        val value = line.substring(colon + 1)
        val segments = splitUnescaped(left, ';')
        if (segments.isEmpty()) return null
        val name = segments.first().substringAfter('.').trim().uppercase()
        if (name.isEmpty() || name == "PHOTO" || name == "LOGO") return null
        val types = mutableSetOf<String>()
        segments.drop(1).forEach { rawParam ->
            val param = rawParam.trim()
            if (param.isEmpty()) return@forEach
            val upper = param.uppercase()
            if (upper.startsWith("TYPE=")) {
                upper.removePrefix("TYPE=").split(',').forEach { token ->
                    val cleaned = token.trim().trim('"')
                    if (cleaned.isNotEmpty()) types.add(cleaned)
                }
            } else if (!upper.contains('=')) {
                val cleaned = upper.trim('"')
                if (cleaned.isNotEmpty()) types.add(cleaned)
            }
        }
        return Property(name, types, value)
    }

    private fun preferredPhoneType(types: Set<String>): String {
        val order = listOf("CELL", "MOBILE", "IPHONE", "HOME", "WORK", "FAX", "FAXWORK")
        return order.firstOrNull { token -> types.any { it.equals(token, ignoreCase = true) } } ?: "CELL"
    }

    private fun normalizePhone(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("tel:", ignoreCase = true)) trimmed.substring(4).trim() else trimmed
    }

    private fun unfold(text: String): String {
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
        val builder = StringBuilder()
        normalized.split('\n').forEach { line ->
            if (line.startsWith(" ") || line.startsWith("\t")) {
                if (builder.isNotEmpty() && builder.last() == '\n') {
                    builder.setLength(builder.length - 1)
                }
                builder.append(line.substring(1))
            } else {
                if (builder.isNotEmpty()) builder.append('\n')
                builder.append(line)
            }
        }
        return builder.toString()
    }

    private fun splitStructured(value: String): List<String> =
        splitUnescaped(value, ';').map { unescape(it) }

    private fun splitUnescaped(value: String, delimiter: Char): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var index = 0
        while (index < value.length) {
            val char = value[index]
            if (char == '\\' && index + 1 < value.length) {
                current.append(char).append(value[index + 1])
                index += 2
            } else if (char == delimiter) {
                parts.add(current.toString())
                current.setLength(0)
                index++
            } else {
                current.append(char)
                index++
            }
        }
        parts.add(current.toString())
        return parts
    }

    private fun indexOfUnescaped(value: String, target: Char): Int {
        var index = 0
        while (index < value.length) {
            if (value[index] == '\\' && index + 1 < value.length) {
                index += 2
                continue
            }
            if (value[index] == target) return index
            index++
        }
        return -1
    }

    private fun escape(value: String): String = buildString {
        value.forEach { char ->
            when (char) {
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> Unit
                ',' -> append("\\,")
                ';' -> append("\\;")
                else -> append(char)
            }
        }
    }

    private fun unescape(value: String): String = buildString {
        var index = 0
        while (index < value.length) {
            val char = value[index]
            if (char == '\\' && index + 1 < value.length) {
                when (value[index + 1]) {
                    'n', 'N' -> append('\n')
                    '\\' -> append('\\')
                    ',' -> append(',')
                    ';' -> append(';')
                    else -> append(value[index + 1])
                }
                index += 2
            } else {
                append(char)
                index++
            }
        }
    }

    private class Builder {
        var formattedName: String = ""
        var familyName: String = ""
        var givenName: String = ""
        var additionalName: String = ""
        var namePrefix: String = ""
        var nameSuffix: String = ""
        val phones = mutableListOf<VCardPhone>()
        val emails = mutableListOf<String>()
        var organization: String = ""
        var title: String = ""
        val notes = mutableListOf<String>()
        val addresses = mutableListOf<String>()

        fun build(): VCardContact = VCardContact(
            formattedName = formattedName.trim(),
            familyName = familyName.trim(),
            givenName = givenName.trim(),
            additionalName = additionalName.trim(),
            namePrefix = namePrefix.trim(),
            nameSuffix = nameSuffix.trim(),
            phones = phones.toList(),
            emails = emails.toList(),
            organization = organization.trim(),
            title = title.trim(),
            note = notes.joinToString("\n").trim(),
            address = addresses.joinToString("\n").trim()
        )
    }

    private data class Property(
        val name: String,
        val types: Set<String>,
        val value: String
    )
}

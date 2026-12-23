package com.jaydippatel.liveweather.smsModule.presentation.chat

data class SmsSharedContact(
    val name: String,
    val number: String
)

data class SmsContactCardMessage(
    val contacts: List<SmsSharedContact>,
    val leftoverText: String
) {
    val hasContacts: Boolean get() = contacts.isNotEmpty()
}

object SmsContactCardParser {

    fun parse(body: String): SmsContactCardMessage {
        val trimmed = body.trim()
        if (trimmed.contains("BEGIN:VCARD", ignoreCase = true)) {
            val name = trimmed.lineSequence()
                .firstOrNull { it.startsWith("FN:", ignoreCase = true) }
                ?.substringAfter(":")
                ?.trim()
                .orEmpty()
                .ifBlank { "Contact" }
            val number = trimmed.lineSequence()
                .firstOrNull { line ->
                    line.startsWith("TEL:", ignoreCase = true) ||
                        line.startsWith("TEL;", ignoreCase = true)
                }
                ?.substringAfter(":")
                ?.trim()
                .orEmpty()
            return SmsContactCardMessage(
                contacts = listOf(SmsSharedContact(name, number)),
                leftoverText = ""
            )
        }

        val matches = CONTACT_CARD_PATTERN.findAll(body).toList()
        if (matches.isEmpty()) {
            return SmsContactCardMessage(emptyList(), body)
        }
        val contacts = matches.map { match ->
            val name = match.groupValues[1].trim().ifBlank { "Contact" }
            val number = match.groupValues.getOrNull(2).orEmpty().trim()
            SmsSharedContact(name, number)
        }
        val leftover = CONTACT_CARD_PATTERN.replace(body, "").trim()
        return SmsContactCardMessage(contacts, leftover)
    }

    private val CONTACT_CARD_PATTERN =
        Regex("\\[Contact Card:\\s*([^(\\]]+?)(?:\\s*\\(([^)]*)\\))?\\]")
}

package com.jaydippatel.liveweather.smsModule.core

object SmsConstants {
    const val DEFAULT_PAGE_SIZE = 30
    const val MAX_MESSAGE_BODY_LENGTH = 5_000
    const val MAX_ATTACHMENTS_PER_MESSAGE = 10
    const val MAX_ATTACHMENT_SIZE_BYTES = 25L * 1024L * 1024L // 25 MB
    const val MAX_RETRY_ATTEMPTS = 3
    const val RETRY_BASE_BACKOFF_MILLIS = 5_000L
    const val DUPLICATE_WINDOW_MILLIS = 3_000L
    const val SYNC_CURSOR_KEY = "telephony_sms_last_sync"

    val DEFAULT_QUICK_MESSAGES = listOf(
        "I'll call you later.",
        "On the way.",
        "Busy right now.",
        "Can't talk right now.",
        "Talk to you later."
    )
}

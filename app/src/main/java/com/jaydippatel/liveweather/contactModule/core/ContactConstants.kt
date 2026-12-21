package com.jaydippatel.liveweather.contactModule.core

object ContactConstants {
    const val SPEED_DIAL_MIN_KEY = 1
    const val SPEED_DIAL_MAX_KEY = 9
    const val DEFAULT_CALL_LOG_LIMIT = 200
    const val RECYCLE_BIN_RETENTION_DAYS = 30L

    val DEFAULT_QUICK_RESPONSES = listOf(
        "Sorry, I can't talk right now.",
        "I'm on my way.",
        "Can I call you later?",
        "Can't talk right now, please text me."
    )
}

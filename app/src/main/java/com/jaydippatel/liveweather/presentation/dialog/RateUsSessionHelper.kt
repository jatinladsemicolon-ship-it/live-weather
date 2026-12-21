package com.jaydippatel.liveweather.presentation.dialog

object RateUsSessionHelper {

    /**
     * Parses a session configuration string like `"[1,2,3]"` or `"1, 2, 3"`
     * and returns a set of target session integers.
     */
    fun parseSessionConfig(configString: String): Set<Int> {
        if (configString.isBlank()) return emptySet()
        val cleaned = configString
            .replace("[", "")
            .replace("]", "")
            .replace("\"", "")
            .trim()

        if (cleaned.isEmpty()) return emptySet()

        return cleaned.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
    }

    /**
     * Returns true if [currentSession] matches any session in [configString].
     */
    fun isSessionMatched(currentSession: Int, configString: String): Boolean {
        if (currentSession <= 0) return false
        val targetSessions = parseSessionConfig(configString)
        return targetSessions.contains(currentSession)
    }
}

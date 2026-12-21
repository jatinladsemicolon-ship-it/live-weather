package com.jaydippatel.liveweather.domain.model

data class LocationSearchItem(
    val name: String,
    val region: String,
    val country: String,
    val lat: Double,
    val lon: Double,
    val tzId: String = "",
    val localtimeEpoch: Long = 0L,
    val localtime: String = "",
    val searchedAt: Long = 0L
) {
    val formattedSubtitle: String
        get() = listOf(region, country)
            .filter { it.isNotBlank() }
            .joinToString(", ")
}


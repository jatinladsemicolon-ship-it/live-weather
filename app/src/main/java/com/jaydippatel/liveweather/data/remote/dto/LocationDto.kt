package com.jaydippatel.liveweather.data.remote.dto

import com.google.gson.annotations.SerializedName
import com.jaydippatel.liveweather.domain.model.LocationSearchItem

data class LocationDto(
    @SerializedName("id")
    val id: Long = 0L,
    @SerializedName("name")
    val name: String = "",
    @SerializedName("region")
    val region: String = "",
    @SerializedName("country")
    val country: String = "",
    @SerializedName("lat")
    val lat: Double = 0.0,
    @SerializedName("lon")
    val lon: Double = 0.0,
    @SerializedName("url")
    val url: String = "",
    @SerializedName("tz_id")
    val tzId: String = "",
    @SerializedName("localtime_epoch")
    val localtimeEpoch: Long = 0L,
    @SerializedName("localtime")
    val localtime: String = ""
) {
    fun toDomain(): LocationSearchItem = LocationSearchItem(
        name = name,
        region = region,
        country = country,
        lat = lat,
        lon = lon,
        tzId = tzId,
        localtimeEpoch = localtimeEpoch,
        localtime = localtime
    )
}


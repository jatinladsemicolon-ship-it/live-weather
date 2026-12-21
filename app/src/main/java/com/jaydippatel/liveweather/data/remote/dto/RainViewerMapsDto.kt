package com.jaydippatel.liveweather.data.remote.dto

import com.google.gson.annotations.SerializedName

data class RainViewerMapsDto(
    @SerializedName("host")
    val host: String = "",
    @SerializedName("radar")
    val radar: RainViewerRadarDto? = null
)

data class RainViewerRadarDto(
    @SerializedName("past")
    val past: List<RainViewerFrameDto> = emptyList()
)

data class RainViewerFrameDto(
    @SerializedName("time")
    val time: Long = 0L,
    @SerializedName("path")
    val path: String = ""
)


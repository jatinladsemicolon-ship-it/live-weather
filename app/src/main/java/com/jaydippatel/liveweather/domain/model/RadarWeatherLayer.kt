package com.jaydippatel.liveweather.domain.model

internal enum class RadarWeatherLayer(val title: String) {
    PRECIPITATION("Precipitation forecast"),
    TEMPERATURE("Temperature"),
    WIND("Wind"),
    PRESSURE("Pressure");

    companion object {
        fun fromName(name: String?): RadarWeatherLayer =
            entries.firstOrNull { it.name == name } ?: PRECIPITATION
    }
}

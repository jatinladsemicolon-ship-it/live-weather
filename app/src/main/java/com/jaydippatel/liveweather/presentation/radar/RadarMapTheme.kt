package com.jaydippatel.liveweather.presentation.radar

internal enum class RadarMapTheme(
    val title: String,
    val styleUrl: String
) {
    LIGHT("Light", "https://tiles.openfreemap.org/styles/liberty"),
    DARK("Dark", "https://tiles.openfreemap.org/styles/dark"),
    GRAYSCALE("Grayscale", "https://tiles.openfreemap.org/styles/positron");

    companion object {
        fun fromName(name: String?): RadarMapTheme =
            entries.firstOrNull { it.name == name } ?: LIGHT
    }
}

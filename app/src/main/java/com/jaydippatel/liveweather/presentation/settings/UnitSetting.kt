package com.jaydippatel.liveweather.presentation.settings

import com.jaydippatel.liveweather.R

internal enum class UnitSetting(
    val titleRes: Int,
    val dialogTitleRes: Int,
    val iconRes: Int,
    val value: (WeatherDisplaySettings) -> String,
    val options: List<UnitOption>
) {
    TEMPERATURE(
        R.string.temperature_unit,
        R.string.temperature_unit_dialog,
        R.drawable.ic_detail_dew_point,
        { if (it.temperature == TemperatureUnit.CELSIUS) "°C" else "°F" },
        listOf(
            UnitOption(R.string.unit_celsius, R.string.unit_celsius_description, { it.temperature == TemperatureUnit.CELSIUS }) {
                it.setTemperatureUnit(TemperatureUnit.CELSIUS)
            },
            UnitOption(R.string.unit_fahrenheit, R.string.unit_fahrenheit_description, { it.temperature == TemperatureUnit.FAHRENHEIT }) {
                it.setTemperatureUnit(TemperatureUnit.FAHRENHEIT)
            }
        )
    ),
    WIND(
        R.string.wind_speed_unit,
        R.string.wind_speed_unit_dialog,
        R.drawable.ic_st_wind,
        {
            when (it.windSpeed) {
                WindSpeedUnit.KILOMETERS_PER_HOUR -> "km/h"
                WindSpeedUnit.MILES_PER_HOUR -> "mph"
                WindSpeedUnit.METERS_PER_SECOND -> "m/s"
            }
        },
        listOf(
            UnitOption(R.string.unit_kmh, R.string.unit_kmh_description, { it.windSpeed == WindSpeedUnit.KILOMETERS_PER_HOUR }) {
                it.setWindSpeedUnit(WindSpeedUnit.KILOMETERS_PER_HOUR)
            },
            UnitOption(R.string.unit_mph, R.string.unit_mph_description, { it.windSpeed == WindSpeedUnit.MILES_PER_HOUR }) {
                it.setWindSpeedUnit(WindSpeedUnit.MILES_PER_HOUR)
            },
            UnitOption(R.string.unit_mps, R.string.unit_mps_description, { it.windSpeed == WindSpeedUnit.METERS_PER_SECOND }) {
                it.setWindSpeedUnit(WindSpeedUnit.METERS_PER_SECOND)
            }
        )
    ),
    RAINFALL(
        R.string.rainfall_unit,
        R.string.rainfall_unit_dialog,
        R.drawable.ic_detail_precipitation,
        { if (it.rainfall == RainfallUnit.MILLIMETERS) "mm" else "in" },
        listOf(
            UnitOption(R.string.unit_mm, R.string.unit_mm_description, { it.rainfall == RainfallUnit.MILLIMETERS }) {
                it.setRainfallUnit(RainfallUnit.MILLIMETERS)
            },
            UnitOption(R.string.unit_inches, R.string.unit_inches_description, { it.rainfall == RainfallUnit.INCHES }) {
                it.setRainfallUnit(RainfallUnit.INCHES)
            }
        )
    ),
    PRESSURE(
        R.string.pressure_unit,
        R.string.pressure_unit_dialog,
        R.drawable.ic_detail_visibility,
        {
            when (it.pressure) {
                PressureUnit.HECTOPASCAL -> "hPa"
                PressureUnit.MILLIBAR -> "mbar"
                PressureUnit.POUNDS_PER_SQUARE_INCH -> "psi"
                PressureUnit.INCHES_OF_MERCURY -> "inHg"
                PressureUnit.MILLIMETERS_OF_MERCURY -> "mmHg"
            }
        },
        listOf(
            UnitOption(R.string.unit_hpa, R.string.unit_hpa_description, { it.pressure == PressureUnit.HECTOPASCAL }) {
                it.setPressureUnit(PressureUnit.HECTOPASCAL)
            },
            UnitOption(R.string.unit_mbar, R.string.unit_mbar_description, { it.pressure == PressureUnit.MILLIBAR }) {
                it.setPressureUnit(PressureUnit.MILLIBAR)
            },
            UnitOption(R.string.unit_psi, R.string.unit_psi_description, { it.pressure == PressureUnit.POUNDS_PER_SQUARE_INCH }) {
                it.setPressureUnit(PressureUnit.POUNDS_PER_SQUARE_INCH)
            },
            UnitOption(R.string.unit_inhg, R.string.unit_inhg_description, { it.pressure == PressureUnit.INCHES_OF_MERCURY }) {
                it.setPressureUnit(PressureUnit.INCHES_OF_MERCURY)
            },
            UnitOption(R.string.unit_mmhg, R.string.unit_mmhg_description, { it.pressure == PressureUnit.MILLIMETERS_OF_MERCURY }) {
                it.setPressureUnit(PressureUnit.MILLIMETERS_OF_MERCURY)
            }
        )
    ),
    VISIBILITY(
        R.string.visibility_unit,
        R.string.visibility_unit_dialog,
        R.drawable.ic_st_visibility,
        { if (it.visibility == VisibilityUnit.KILOMETERS) "km" else "mi" },
        listOf(
            UnitOption(R.string.unit_km, R.string.unit_km_description, { it.visibility == VisibilityUnit.KILOMETERS }) {
                it.setVisibilityUnit(VisibilityUnit.KILOMETERS)
            },
            UnitOption(R.string.unit_miles, R.string.unit_miles_description, { it.visibility == VisibilityUnit.MILES }) {
                it.setVisibilityUnit(VisibilityUnit.MILES)
            }
        )
    ),
    TIME(
        R.string.time_format,
        R.string.time_format_dialog,
        R.drawable.ic_history,
        { if (it.time == TimeFormat.HOUR_24) "24-hour" else "12-hour" },
        listOf(
            UnitOption(R.string.format_24_hour, R.string.format_24_hour_example, { it.time == TimeFormat.HOUR_24 }) {
                it.setTimeFormat(TimeFormat.HOUR_24)
            },
            UnitOption(R.string.format_12_hour, R.string.format_12_hour_example, { it.time == TimeFormat.HOUR_12 }) {
                it.setTimeFormat(TimeFormat.HOUR_12)
            }
        )
    ),
    DATE(
        R.string.date_format,
        R.string.date_format_dialog,
        R.drawable.ic_nav_daily,
        {
            when (it.date) {
                DateFormat.DAY_MONTH_YEAR -> "dd/MM/yyyy"
                DateFormat.MONTH_DAY_YEAR -> "MM/dd/yyyy"
                DateFormat.YEAR_MONTH_DAY -> "yyyy/MM/dd"
            }
        },
        listOf(
            UnitOption(R.string.format_date_dmy, R.string.format_date_dmy_example, { it.date == DateFormat.DAY_MONTH_YEAR }) {
                it.setDateFormat(DateFormat.DAY_MONTH_YEAR)
            },
            UnitOption(R.string.format_date_mdy, R.string.format_date_mdy_example, { it.date == DateFormat.MONTH_DAY_YEAR }) {
                it.setDateFormat(DateFormat.MONTH_DAY_YEAR)
            },
            UnitOption(R.string.format_date_ymd, R.string.format_date_ymd_example, { it.date == DateFormat.YEAR_MONTH_DAY }) {
                it.setDateFormat(DateFormat.YEAR_MONTH_DAY)
            }
        )
    )
}

internal data class UnitOption(
    val titleRes: Int,
    val descriptionRes: Int,
    val isSelected: (WeatherDisplaySettings) -> Boolean,
    val save: suspend (WeatherSettingsPreferences) -> Unit
)

package com.jaydippatel.liveweather.presentation.settings

import com.jaydippatel.common.data.preference.AppPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

internal enum class TemperatureUnit(val value: String) {
    CELSIUS("celsius"),
    FAHRENHEIT("fahrenheit")
}

internal enum class WindSpeedUnit(val value: String) {
    KILOMETERS_PER_HOUR("kmh"),
    MILES_PER_HOUR("mph"),
    METERS_PER_SECOND("mps")
}

internal enum class RainfallUnit(val value: String) {
    MILLIMETERS("mm"),
    INCHES("in")
}

internal enum class PressureUnit(val value: String) {
    HECTOPASCAL("hpa"),
    MILLIBAR("mbar"),
    POUNDS_PER_SQUARE_INCH("psi"),
    INCHES_OF_MERCURY("inhg"),
    MILLIMETERS_OF_MERCURY("mmhg")
}

internal enum class VisibilityUnit(val value: String) {
    KILOMETERS("km"),
    MILES("mi")
}

internal enum class TimeFormat(val value: String) {
    HOUR_24("24"),
    HOUR_12("12")
}

internal enum class DateFormat(val value: String, val pattern: String) {
    DAY_MONTH_YEAR("dmy", "dd/MM/yyyy"),
    MONTH_DAY_YEAR("mdy", "MM/dd/yyyy"),
    YEAR_MONTH_DAY("ymd", "yyyy/MM/dd")
}

internal data class WeatherDisplaySettings(
    val temperature: TemperatureUnit = TemperatureUnit.CELSIUS,
    val windSpeed: WindSpeedUnit = WindSpeedUnit.KILOMETERS_PER_HOUR,
    val rainfall: RainfallUnit = RainfallUnit.MILLIMETERS,
    val pressure: PressureUnit = PressureUnit.HECTOPASCAL,
    val visibility: VisibilityUnit = VisibilityUnit.KILOMETERS,
    val time: TimeFormat = TimeFormat.HOUR_24,
    val date: DateFormat = DateFormat.DAY_MONTH_YEAR
)

data class WeatherNotificationSettings(
    val weatherAlerts: Boolean = true,
    val severeWeatherAlerts: Boolean = true,
    val dailyForecast: Boolean = true
)

internal class WeatherSettingsPreferences(
    private val preferences: AppPreferences
) {
    fun observeDisplaySettings(): Flow<WeatherDisplaySettings> {
        val units = combine(
            preferences.getString(KEY_TEMPERATURE, TemperatureUnit.CELSIUS.value),
            preferences.getString(KEY_WIND_SPEED, WindSpeedUnit.KILOMETERS_PER_HOUR.value),
            preferences.getString(KEY_RAINFALL, RainfallUnit.MILLIMETERS.value),
            preferences.getString(KEY_PRESSURE, PressureUnit.HECTOPASCAL.value),
            preferences.getString(KEY_VISIBILITY, VisibilityUnit.KILOMETERS.value)
        ) { values ->
            WeatherDisplaySettings(
                temperature = enumFromValue(values[0], TemperatureUnit.CELSIUS) { it.value },
                windSpeed = enumFromValue(values[1], WindSpeedUnit.KILOMETERS_PER_HOUR) { it.value },
                rainfall = enumFromValue(values[2], RainfallUnit.MILLIMETERS) { it.value },
                pressure = enumFromValue(values[3], PressureUnit.HECTOPASCAL) { it.value },
                visibility = enumFromValue(values[4], VisibilityUnit.KILOMETERS) { it.value }
            )
        }
        val formats = combine(
            preferences.getString(KEY_TIME_FORMAT, TimeFormat.HOUR_24.value),
            preferences.getString(KEY_DATE_FORMAT, DateFormat.DAY_MONTH_YEAR.value)
        ) { time, date ->
            enumFromValue(time, TimeFormat.HOUR_24) { it.value } to
                enumFromValue(date, DateFormat.DAY_MONTH_YEAR) { it.value }
        }
        return combine(units, formats) { unitSettings, formatSettings ->
            unitSettings.copy(time = formatSettings.first, date = formatSettings.second)
        }
    }

    fun observeNotificationSettings(): Flow<WeatherNotificationSettings> =
        combine(
            preferences.getBoolean(KEY_WEATHER_ALERTS, true),
            preferences.getBoolean(KEY_SEVERE_ALERTS, true),
            preferences.getBoolean(KEY_DAILY_FORECAST, true)
        ) { weatherAlerts, severeAlerts, dailyForecast ->
            WeatherNotificationSettings(weatherAlerts, severeAlerts, dailyForecast)
        }

    suspend fun setTemperatureUnit(unit: TemperatureUnit) =
        preferences.putString(KEY_TEMPERATURE, unit.value)

    suspend fun setWindSpeedUnit(unit: WindSpeedUnit) =
        preferences.putString(KEY_WIND_SPEED, unit.value)

    suspend fun setRainfallUnit(unit: RainfallUnit) =
        preferences.putString(KEY_RAINFALL, unit.value)

    suspend fun setPressureUnit(unit: PressureUnit) =
        preferences.putString(KEY_PRESSURE, unit.value)

    suspend fun setVisibilityUnit(unit: VisibilityUnit) =
        preferences.putString(KEY_VISIBILITY, unit.value)

    suspend fun setTimeFormat(format: TimeFormat) =
        preferences.putString(KEY_TIME_FORMAT, format.value)

    suspend fun setDateFormat(format: DateFormat) =
        preferences.putString(KEY_DATE_FORMAT, format.value)

    suspend fun setWeatherAlerts(enabled: Boolean) =
        preferences.putBoolean(KEY_WEATHER_ALERTS, enabled)

    suspend fun setSevereWeatherAlerts(enabled: Boolean) =
        preferences.putBoolean(KEY_SEVERE_ALERTS, enabled)

    suspend fun setDailyForecast(enabled: Boolean) =
        preferences.putBoolean(KEY_DAILY_FORECAST, enabled)

    private companion object {
        const val KEY_TEMPERATURE = "settings_temperature_unit"
        const val KEY_WIND_SPEED = "settings_wind_speed_unit"
        const val KEY_RAINFALL = "settings_rainfall_unit"
        const val KEY_PRESSURE = "settings_pressure_unit"
        const val KEY_VISIBILITY = "settings_visibility_unit"
        const val KEY_TIME_FORMAT = "settings_time_format"
        const val KEY_DATE_FORMAT = "settings_date_format"
        const val KEY_WEATHER_ALERTS = "settings_weather_alerts"
        const val KEY_SEVERE_ALERTS = "settings_severe_weather_alerts"
        const val KEY_DAILY_FORECAST = "settings_daily_forecast"
    }
}

private inline fun <reified T : Enum<T>> enumFromValue(
    value: String,
    default: T,
    storedValue: (T) -> String
): T = enumValues<T>().firstOrNull { storedValue(it) == value } ?: default

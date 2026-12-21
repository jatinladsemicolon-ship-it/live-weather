package com.jaydippatel.liveweather.alarmclockModule.data.datasource

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.liveweather.alarmclockModule.domain.model.WorldClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorldClockLocalDataSource @Inject constructor(
    private val appPreferences: AppPreferences,
    private val gson: Gson
) {
    private val listType = object : TypeToken<List<WorldClock>>() {}.type

    @Volatile
    private var cachedCities: List<WorldClock>? = null

    fun observeSavedClocks(): Flow<List<WorldClock>> {
        return appPreferences.getString(KEY_WORLD_CLOCKS, "").map(::parseClocks)
    }

    suspend fun saveClocks(clocks: List<WorldClock>) {
        appPreferences.putString(KEY_WORLD_CLOCKS, gson.toJson(clocks))
    }

    fun getAvailableCities(): List<WorldClock> {
        cachedCities?.let { return it }
        val cities = buildAvailableCities()
        cachedCities = cities
        return cities
    }

    private fun parseClocks(json: String): List<WorldClock> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            gson.fromJson<List<WorldClock>>(json, listType).orEmpty()
        }.getOrElse { emptyList() }
    }

    private fun buildAvailableCities(): List<WorldClock> {
        val standardRegions = setOf(
            "Africa", "America", "Antarctica", "Arctic", "Asia",
            "Atlantic", "Australia", "Europe", "Indian", "Pacific"
        )
        return TimeZone.getAvailableIDs()
            .mapNotNull { timezoneId ->
                val parts = timezoneId.split("/")
                if (parts.size < 2 || parts[0] !in standardRegions) return@mapNotNull null
                val cityName = parts.last().replace("_", " ")
                WorldClock(
                    id = timezoneId,
                    cityName = cityName,
                    country = countryForTimezone(timezoneId),
                    timezoneId = timezoneId
                )
            }
            .sortedBy { it.cityName.lowercase(Locale.getDefault()) }
    }

    private fun countryForTimezone(timezoneId: String): String {
        TIMEZONE_TO_COUNTRY[timezoneId]?.let { return it }
        when {
            timezoneId.startsWith("America/Argentina/") -> return "Argentina"
            timezoneId.startsWith("America/Indiana/") -> return "US"
            timezoneId.startsWith("America/Kentucky/") -> return "US"
            timezoneId.startsWith("America/North_Dakota/") -> return "US"
            timezoneId.startsWith("Canada/") -> return "Canada"
            timezoneId.startsWith("US/") -> return "US"
        }
        val region = timezoneId.substringBefore("/")
        return region.replace("_", " ").replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
        }
    }

    private companion object {
        const val KEY_WORLD_CLOCKS = "world_clocks_list"

        val TIMEZONE_TO_COUNTRY = mapOf(
            "Asia/Almaty" to "Kazakhstan",
            "Europe/Athens" to "Greece",
            "Asia/Dubai" to "United Arab Emirates",
            "Europe/Istanbul" to "Turkey",
            "Africa/Cairo" to "Egypt",
            "Africa/Algiers" to "Algeria",
            "Pacific/Apia" to "Samoa",
            "Africa/Asmara" to "Eritrea",
            "Europe/London" to "United Kingdom",
            "Europe/Paris" to "France",
            "Europe/Berlin" to "Germany",
            "Europe/Rome" to "Italy",
            "Europe/Madrid" to "Spain",
            "Europe/Amsterdam" to "Netherlands",
            "Europe/Brussels" to "Belgium",
            "Europe/Vienna" to "Austria",
            "Europe/Zurich" to "Switzerland",
            "Europe/Stockholm" to "Sweden",
            "Europe/Oslo" to "Norway",
            "Europe/Copenhagen" to "Denmark",
            "Europe/Helsinki" to "Finland",
            "Europe/Warsaw" to "Poland",
            "Europe/Prague" to "Czech Republic",
            "Europe/Budapest" to "Hungary",
            "Europe/Bucharest" to "Romania",
            "Europe/Kiev" to "Ukraine",
            "Europe/Kyiv" to "Ukraine",
            "Europe/Dublin" to "Ireland",
            "Europe/Lisbon" to "Portugal",
            "Europe/Moscow" to "Russia",
            "America/New_York" to "United States",
            "America/Los_Angeles" to "United States",
            "America/Chicago" to "United States",
            "America/Denver" to "United States",
            "America/Phoenix" to "United States",
            "America/Anchorage" to "United States",
            "America/Honolulu" to "United States",
            "America/Toronto" to "Canada",
            "America/Vancouver" to "Canada",
            "America/Montreal" to "Canada",
            "America/Mexico_City" to "Mexico",
            "America/Bogota" to "Colombia",
            "America/Lima" to "Peru",
            "America/Santiago" to "Chile",
            "America/Sao_Paulo" to "Brazil",
            "America/Caracas" to "Venezuela",
            "America/Havana" to "Cuba",
            "Asia/Tokyo" to "Japan",
            "Asia/Seoul" to "South Korea",
            "Asia/Shanghai" to "China",
            "Asia/Hong_Kong" to "Hong Kong",
            "Asia/Taipei" to "Taiwan",
            "Asia/Singapore" to "Singapore",
            "Asia/Kolkata" to "India",
            "Asia/Mumbai" to "India",
            "Asia/Delhi" to "India",
            "Asia/Bangkok" to "Thailand",
            "Asia/Jakarta" to "Indonesia",
            "Asia/Manila" to "Philippines",
            "Asia/Kuala_Lumpur" to "Malaysia",
            "Asia/Ho_Chi_Minh" to "Vietnam",
            "Asia/Dhaka" to "Bangladesh",
            "Asia/Karachi" to "Pakistan",
            "Asia/Kabul" to "Afghanistan",
            "Asia/Tehran" to "Iran",
            "Asia/Baghdad" to "Iraq",
            "Asia/Riyadh" to "Saudi Arabia",
            "Asia/Jerusalem" to "Israel",
            "Asia/Beirut" to "Lebanon",
            "Asia/Damascus" to "Syria",
            "Asia/Kathmandu" to "Nepal",
            "Asia/Colombo" to "Sri Lanka",
            "Africa/Johannesburg" to "South Africa",
            "Africa/Nairobi" to "Kenya",
            "Africa/Lagos" to "Nigeria",
            "Africa/Casablanca" to "Morocco",
            "Africa/Tunis" to "Tunisia",
            "Africa/Addis_Ababa" to "Ethiopia",
            "Australia/Sydney" to "Australia",
            "Australia/Melbourne" to "Australia",
            "Australia/Brisbane" to "Australia",
            "Australia/Adelaide" to "Australia",
            "Australia/Perth" to "Australia",
            "Pacific/Auckland" to "New Zealand",
            "Pacific/Fiji" to "Fiji"
        )
    }
}

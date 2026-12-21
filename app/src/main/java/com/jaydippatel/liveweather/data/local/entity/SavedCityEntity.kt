package com.jaydippatel.liveweather.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.jaydippatel.liveweather.domain.model.LocationSearchItem
import com.jaydippatel.liveweather.domain.model.SavedCity
import java.util.Locale

@Entity(tableName = "saved_cities")
data class SavedCityEntity(
    @PrimaryKey val id: String,
    val name: String,
    val region: String,
    val country: String,
    val lat: Double,
    val lon: Double,
    val tzId: String,
    val orderIndex: Int,
    val isDefault: Boolean,
    val temperatureC: Int?,
    val conditionText: String?,
    val conditionIconUrl: String?,
    val weatherFetchedAt: Long?
) {
    fun toDomain() = SavedCity(
        id = id,
        name = name,
        region = region,
        country = country,
        lat = lat,
        lon = lon,
        tzId = tzId,
        orderIndex = orderIndex,
        isDefault = isDefault,
        temperatureC = temperatureC,
        conditionText = conditionText,
        conditionIconUrl = conditionIconUrl,
        weatherFetchedAt = weatherFetchedAt
    )

    companion object {
        fun fromLocation(location: LocationSearchItem, orderIndex: Int, isDefault: Boolean) =
            SavedCityEntity(
                id = cityId(location.lat, location.lon),
                name = location.name,
                region = location.region,
                country = location.country,
                lat = location.lat,
                lon = location.lon,
                tzId = location.tzId,
                orderIndex = orderIndex,
                isDefault = isDefault,
                temperatureC = null,
                conditionText = null,
                conditionIconUrl = null,
                weatherFetchedAt = null
            )

        fun cityId(lat: Double, lon: Double): String =
            String.format(Locale.US, "%.5f_%.5f", lat, lon)
    }
}

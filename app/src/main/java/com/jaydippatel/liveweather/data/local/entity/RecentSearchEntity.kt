package com.jaydippatel.liveweather.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.jaydippatel.liveweather.domain.model.LocationSearchItem

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey val id: String,
    val name: String,
    val region: String,
    val country: String,
    val lat: Double,
    val lon: Double,
    val tzId: String,
    val localtimeEpoch: Long,
    val localtime: String,
    val searchedAt: Long
) {
    fun toDomain(): LocationSearchItem = LocationSearchItem(
        name = name,
        region = region,
        country = country,
        lat = lat,
        lon = lon,
        tzId = tzId,
        localtimeEpoch = localtimeEpoch,
        localtime = localtime,
        searchedAt = searchedAt
    )

    companion object {
        fun fromDomain(item: LocationSearchItem): RecentSearchEntity = RecentSearchEntity(
            id = "${item.name.lowercase()}_${item.lat}_${item.lon}",
            name = item.name,
            region = item.region,
            country = item.country,
            lat = item.lat,
            lon = item.lon,
            tzId = item.tzId,
            localtimeEpoch = item.localtimeEpoch,
            localtime = item.localtime,
            searchedAt = item.searchedAt
        )
    }
}


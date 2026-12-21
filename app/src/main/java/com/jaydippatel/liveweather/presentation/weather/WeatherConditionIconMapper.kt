package com.jaydippatel.liveweather.presentation.weather

import androidx.annotation.DrawableRes
import com.jaydippatel.liveweather.R

internal object WeatherConditionIconMapper {

    @DrawableRes
    fun map(conditionCode: Int, isDay: Boolean): Int = when (conditionCode) {
        1000 -> if (isDay) R.drawable.ic_hero_sunny else R.drawable.ic_hero_clear_night
        1003 -> if (isDay) R.drawable.ic_hero_partly_cloudy else R.drawable.ic_hero_cloudy_night
        1006, 1009 -> if (isDay) R.drawable.ic_hero_cloudy else R.drawable.ic_hero_cloudy_night
        1030, 1135, 1147 -> R.drawable.ic_hero_fog
        1063, 1150, 1153, 1180, 1183, 1240 ->
            if (isDay) R.drawable.ic_hero_light_rain else R.drawable.ic_hero_rain_night
        1087, in 1186..1201, 1243, 1246, in 1273..1276 ->
            if (isDay) R.drawable.ic_hero_rain else R.drawable.ic_hero_thunderstorm_night
        1066, 1114, 1117, in 1210..1225, 1255, 1258, 1279, 1282 ->
            R.drawable.ic_hero_snow_night
        else -> if (isDay) R.drawable.ic_hero_partly_cloudy else R.drawable.ic_hero_cloudy_night
    }
}

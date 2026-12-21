package com.jaydippatel.liveweather.presentation.weather

import com.jaydippatel.liveweather.R
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherConditionIconMapperTest {

    @Test
    fun mapsSunnyConditionToDayOrNightArtwork() {
        assertEquals(
            R.drawable.ic_hero_sunny,
            WeatherConditionIconMapper.map(conditionCode = 1000, isDay = true)
        )
        assertEquals(
            R.drawable.ic_hero_clear_night,
            WeatherConditionIconMapper.map(conditionCode = 1000, isDay = false)
        )
    }
}

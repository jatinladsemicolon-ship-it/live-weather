package com.jaydippatel.liveweather.data.radar

import com.jaydippatel.liveweather.domain.model.RadarWeatherLayer
import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class WeatherMapTileUrlBuilderTest {

    @Test
    fun buildsDocumentedTilePathsForAllSupportedLayers() {
        val frameTime = utcHour("2026120110")
        val expectedPaths = mapOf(
            RadarWeatherLayer.PRECIPITATION to "precip",
            RadarWeatherLayer.TEMPERATURE to "tmp2m",
            RadarWeatherLayer.WIND to "wind",
            RadarWeatherLayer.PRESSURE to "pressure"
        )

        expectedPaths.forEach { (layer, path) ->
            assertEquals(
                "https://weathermaps.weatherapi.com/$path/tiles/2026120110/{z}/{x}/{y}.png",
                WeatherMapTileUrlBuilder.build(layer, frameTime)
            )
        }
    }

    @Test
    fun alignsFrameToUtcHourBeforeApplyingHourlyOffset() {
        val now = utcHour("2026120110") + 42 * 60 * 1000L

        assertEquals(
            utcHour("2026120113"),
            WeatherMapTileUrlBuilder.frameTimeMillis(hourOffset = 3, nowMillis = now)
        )
    }

    @Test
    fun clampsOffsetsToDocumentedThreeDayForecastRange() {
        val now = utcHour("2026120110")

        assertEquals(
            utcHour("2026120410"),
            WeatherMapTileUrlBuilder.frameTimeMillis(hourOffset = 100, nowMillis = now)
        )
    }

    private fun utcHour(value: String): Long =
        SimpleDateFormat("yyyyMMddHH", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .parse(value)!!
            .time
}

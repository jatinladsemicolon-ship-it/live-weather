package com.jaydippatel.liveweather.presentation.airquality

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.domain.model.AirQualityLevel

internal data class AirQualityCategory(
    val level: AirQualityLevel,
    @StringRes val titleRes: Int,
    @StringRes val rangeRes: Int,
    @StringRes val descriptionRes: Int,
    @StringRes val summaryRes: Int,
    @ColorRes val colorRes: Int,
    @ColorRes val trackColorRes: Int,
    @DrawableRes val iconRes: Int
)

internal object AirQualityCategories {
    val all = listOf(
        AirQualityCategory(
            AirQualityLevel.GOOD,
            R.string.aqi_good,
            R.string.aqi_range_good,
            R.string.aqi_scale_good_desc,
            R.string.aqi_summary_good,
            R.color.aqi_good_status,
            R.color.aqi_good_track_status,
            R.drawable.ic_aqi_good
        ),
        AirQualityCategory(
            AirQualityLevel.MODERATE,
            R.string.aqi_moderate,
            R.string.aqi_range_moderate,
            R.string.aqi_scale_moderate_desc,
            R.string.aqi_summary_moderate,
            R.color.aqi_moderate_status,
            R.color.aqi_moderate_track_status,
            R.drawable.ic_aqi_moderate
        ),
        AirQualityCategory(
            AirQualityLevel.SENSITIVE,
            R.string.aqi_sensitive_groups,
            R.string.aqi_range_sensitive,
            R.string.aqi_scale_sensitive_desc,
            R.string.aqi_summary_sensitive,
            R.color.aqi_sensitive_status,
            R.color.aqi_sensitive_track_status,
            R.drawable.ic_aqi_sensitive
        ),
        AirQualityCategory(
            AirQualityLevel.UNHEALTHY,
            R.string.aqi_unhealthy,
            R.string.aqi_range_unhealthy,
            R.string.aqi_scale_unhealthy_desc,
            R.string.aqi_summary_unhealthy,
            R.color.aqi_unhealthy_status,
            R.color.aqi_unhealthy_track_status,
            R.drawable.ic_aqi_unhealthy
        ),
        AirQualityCategory(
            AirQualityLevel.VERY_UNHEALTHY,
            R.string.aqi_very_unhealthy,
            R.string.aqi_range_very_unhealthy,
            R.string.aqi_scale_very_unhealthy_desc,
            R.string.aqi_summary_very_unhealthy,
            R.color.aqi_very_unhealthy_status,
            R.color.aqi_very_unhealthy_track_status,
            R.drawable.ic_aqi_very_unhealthy
        ),
        AirQualityCategory(
            AirQualityLevel.HAZARDOUS,
            R.string.aqi_hazardous,
            R.string.aqi_range_hazardous,
            R.string.aqi_scale_hazardous_desc,
            R.string.aqi_summary_hazardous,
            R.color.aqi_hazardous_status,
            R.color.aqi_hazardous_track_status,
            R.drawable.ic_aqi_hazardous
        )
    )

    fun forLevel(level: AirQualityLevel): AirQualityCategory =
        all.first { it.level == level }
}

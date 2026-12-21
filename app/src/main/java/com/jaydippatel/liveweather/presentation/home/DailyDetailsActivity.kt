package com.jaydippatel.liveweather.presentation.home

import android.os.Bundle
import android.view.LayoutInflater
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import coil.load
import com.google.gson.Gson
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityDailyDetailsBinding
import com.jaydippatel.liveweather.databinding.ItemDailyAstroValueBinding
import com.jaydippatel.liveweather.databinding.ItemDailyPeriodDetailBinding
import com.jaydippatel.liveweather.databinding.ItemHourlyDetailBinding
import com.jaydippatel.liveweather.domain.model.DailyAstronomy
import com.jaydippatel.liveweather.domain.model.DailyForecastItem
import com.jaydippatel.liveweather.domain.model.HourlyForecastItem
import com.jaydippatel.liveweather.domain.model.WeatherOverview
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplayFormatter
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplaySettings
import com.jaydippatel.liveweather.presentation.settings.WeatherSettingsPreferences
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class DailyDetailsActivity : BaseActivity<ActivityDailyDetailsBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityDailyDetailsBinding
        get() = ActivityDailyDetailsBinding::inflate

    private val gson by lazy(LazyThreadSafetyMode.NONE) { Gson() }
    private val weatherSettings by lazy { WeatherSettingsPreferences(appPreferences) }
    private var displaySettings = WeatherDisplaySettings()
    private var weather: WeatherOverview? = null
    private var selectedDate: String? = null
    private val dateAdapter = DailyDateSelectorAdapter(::selectDate)

    override fun onCreated(savedInstanceState: Bundle?) {
        selectedDate = savedInstanceState?.getString(STATE_SELECTED_DATE)
            ?: intent.getStringExtra(EXTRA_SELECTED_DATE)
        weather = intent.getStringExtra(EXTRA_WEATHER_JSON)?.let {
            gson.fromJson(it, WeatherOverview::class.java)
        }

        binding.btnDailyDetailsBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
        binding.rvDailyDateSelector.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.rvDailyDateSelector.adapter = dateAdapter
        binding.rvDailyDateSelector.itemAnimator = null

        observeDisplaySettings()
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        selectedDate?.let { outState.putString(STATE_SELECTED_DATE, it) }
        super.onSaveInstanceState(outState)
    }

    private fun observeDisplaySettings() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                weatherSettings.observeDisplaySettings().collect { settings ->
                    displaySettings = settings
                    render()
                }
            }
        }
    }

    private fun selectDate(date: String) {
        if (selectedDate == date) return
        selectedDate = date
        render()
    }

    private fun render() {
        val forecasts = weather?.dailyForecast.orEmpty()
        val hasForecast = forecasts.isNotEmpty()
        binding.scrollDailyDetails.isVisible = hasForecast
        binding.rvDailyDateSelector.isVisible = hasForecast
        binding.tvDailyDetailsEmpty.isVisible = !hasForecast
        if (!hasForecast) {
            binding.layoutDailyPeriodCards.removeAllViews()
            return
        }

        if (forecasts.none { it.date == selectedDate }) {
            selectedDate = intent.getStringExtra(EXTRA_SELECTED_DATE)
                ?.takeIf { target -> forecasts.any { it.date == target } }
                ?: forecasts.first().date
        }
        dateAdapter.submitDates(forecasts, selectedDate)
        val selected = forecasts.firstOrNull { it.date == selectedDate } ?: return
        binding.layoutDailyPeriodCards.removeAllViews()
        selected.dayForecast?.let { period ->
            addPeriodCard(selected, period, isDay = true)
        }
        selected.nightForecast?.let { period ->
            addPeriodCard(selected, period, isDay = false)
        }
    }

    private fun addPeriodCard(
        day: DailyForecastItem,
        period: HourlyForecastItem,
        isDay: Boolean
    ) {
        val card = ItemDailyPeriodDetailBinding.inflate(
            layoutInflater,
            binding.layoutDailyPeriodCards,
            false
        )
        val periodName = getString(if (isDay) R.string.day_period else R.string.night_period)
        card.tvDailyPeriodHeading.text = getString(
            R.string.daily_period_heading,
            WeatherDisplayFormatter.formatMonthDay(day.date),
            periodName
        )
        card.viewDailyPeriodDot.setBackgroundResource(
            if (isDay) R.drawable.bg_daily_day_dot else R.drawable.bg_daily_night_dot
        )
        card.tvDailyPeriodTemperature.text =
            WeatherDisplayFormatter.formatTemperature(this, period.tempC, displaySettings)
        card.tvDailyPeriodCondition.text = period.conditionText
        card.tvDailyPeriodRainChance.text =
            getString(R.string.percent_format, period.chanceOfRain)
        card.ivDailyPeriodIcon.load(period.iconUrl) {
            crossfade(true)
            placeholder(R.drawable.ic_hero_partly_cloudy)
        }

        bindDetail(
            card.detailFeelsLike,
            R.drawable.ic_detail_dew_point,
            getString(R.string.feels_like),
            WeatherDisplayFormatter.formatTemperature(this, period.feelsLikeC, displaySettings)
        )
        bindDetail(
            card.detailWind,
            R.drawable.ic_st_wind,
            getString(R.string.wind),
            WeatherDisplayFormatter.formatWindSpeed(
                this,
                period.windKph,
                period.windDirection,
                displaySettings
            )
        )
        bindDetail(
            card.detailHumidity,
            R.drawable.ic_detail_humidity,
            getString(R.string.humidity),
            getString(R.string.percent_format, period.humidityPct)
        )
        bindDetail(
            card.detailUv,
            R.drawable.ic_detail_uv,
            getString(R.string.uv_index),
            WeatherDisplayFormatter.formatUvLevel(this, period.uvIndex)
        )
        bindDetail(
            card.detailCloud,
            R.drawable.ic_detail_cloud,
            getString(R.string.cloud_cover),
            getString(R.string.percent_format, period.cloudCoverPct)
        )
        bindDetail(
            card.detailRain,
            R.drawable.ic_detail_precipitation,
            getString(R.string.rain_amount),
            WeatherDisplayFormatter.formatRainAmount(this, period.rainAmountMm, displaySettings)
        )

        bindAstronomy(card, day.astronomy, isDay)
        binding.layoutDailyPeriodCards.addView(card.root)
    }

    private fun bindAstronomy(
        card: ItemDailyPeriodDetailBinding,
        astronomy: DailyAstronomy?,
        isDay: Boolean
    ) {
        if (astronomy == null) {
            card.viewAstronomyDivider.isVisible = false
            card.tvAstronomyTitle.isVisible = false
            card.layoutAstroValues.isVisible = false
            card.tvAstronomyExtra.isVisible = false
            return
        }

        val firstLabel = getString(R.string.rise)
        val secondLabel = getString(R.string.set)
        card.tvAstronomyTitle.setText(
            if (isDay) R.string.sunrise_sunset else R.string.moonrise_moonset
        )
        val firstValue = if (isDay) astronomy.sunrise else astronomy.moonrise
        val secondValue = if (isDay) astronomy.sunset else astronomy.moonset
        bindAstronomyValue(
            card.astroRise,
            firstLabel,
            firstValue,
            if (isDay) R.drawable.ic_sunrise else R.drawable.ic_moonrise
        )
        bindAstronomyValue(
            card.astroSet,
            secondLabel,
            secondValue,
            if (isDay) R.drawable.ic_sunset else R.drawable.ic_moonset
        )
        card.layoutAstroValues.isVisible = firstValue.isNotBlank() || secondValue.isNotBlank()

        if (isDay && astronomy.dayLength.isNotBlank() && astronomy.dayLength != "--") {
            card.tvAstronomyExtra.text =
                getString(R.string.length_of_day, astronomy.dayLength)
            card.tvAstronomyExtra.isVisible = true
        } else if (!isDay && astronomy.moonPhase.isNotBlank()) {
            card.tvAstronomyExtra.text =
                getString(R.string.moon_phase_format, astronomy.moonPhase)
            card.tvAstronomyExtra.isVisible = true
        } else {
            card.tvAstronomyExtra.isVisible = false
        }
        val hasAstroData = card.layoutAstroValues.isVisible || card.tvAstronomyExtra.isVisible
        card.viewAstronomyDivider.isVisible = hasAstroData
        card.tvAstronomyTitle.isVisible = hasAstroData
    }

    private fun bindAstronomyValue(
        binding: ItemDailyAstroValueBinding,
        label: String,
        value: String,
        iconRes: Int
    ) {
        binding.root.isVisible = value.isNotBlank()
        binding.tvAstroLabel.text = label
        binding.tvAstroValue.text = WeatherDisplayFormatter.formatClock(value, displaySettings)
        binding.ivAstroIcon.setImageResource(iconRes)
    }

    private fun bindDetail(
        binding: ItemHourlyDetailBinding,
        iconRes: Int,
        title: String,
        value: String
    ) {
        binding.ivDetailIcon.setImageResource(iconRes)
        binding.tvDetailTitle.text = title
        binding.tvDetailValue.text = value
    }

    companion object {
        const val EXTRA_SELECTED_DATE = "extra_selected_daily_date"
        const val EXTRA_WEATHER_JSON = "extra_daily_weather_json"
        private const val STATE_SELECTED_DATE = "state_selected_date"
    }
}

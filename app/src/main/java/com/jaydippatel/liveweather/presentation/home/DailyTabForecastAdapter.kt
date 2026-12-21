package com.jaydippatel.liveweather.presentation.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemDailyForecastCardBinding
import com.jaydippatel.liveweather.databinding.ItemDailyPeriodSummaryBinding
import com.jaydippatel.liveweather.databinding.ItemForecastScreenHeaderBinding
import com.jaydippatel.liveweather.domain.model.DailyForecastItem
import com.jaydippatel.liveweather.domain.model.HourlyForecastItem
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplayFormatter
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplaySettings

internal class DailyTabForecastAdapter(
    private val onDetailsClick: (String) -> Unit
) : ListAdapter<DailyForecastRow, RecyclerView.ViewHolder>(DiffCallback) {

    private var displaySettings = WeatherDisplaySettings()
    private var forecastItems: List<DailyForecastItem> = emptyList()
    private var screenHeader: DailyForecastRow.ScreenHeader? = null
    private var onLocationClick: (() -> Unit)? = null
    private var onSearchClick: (() -> Unit)? = null
    private var onSettingsClick: (() -> Unit)? = null

    fun setToolbarActions(
        onLocationClick: () -> Unit,
        onSearchClick: () -> Unit,
        onSettingsClick: () -> Unit
    ) {
        this.onLocationClick = onLocationClick
        this.onSearchClick = onSearchClick
        this.onSettingsClick = onSettingsClick
    }

    fun submitForecast(
        items: List<DailyForecastItem>,
        cityRegion: String,
        country: String,
        updatedLabel: String?,
        settings: WeatherDisplaySettings
    ) {
        forecastItems = items
        displaySettings = settings
        screenHeader = DailyForecastRow.ScreenHeader(cityRegion, country, updatedLabel)
        submitList(buildRows())
    }

    override fun getItemViewType(position: Int): Int =
        when (getItem(position)) {
            is DailyForecastRow.ScreenHeader -> VIEW_TYPE_HEADER
            is DailyForecastRow.Forecast -> VIEW_TYPE_DAILY
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_TYPE_HEADER -> HeaderViewHolder(
                ItemForecastScreenHeaderBinding.inflate(inflater, parent, false),
                { onLocationClick?.invoke() },
                { onSearchClick?.invoke() },
                { onSettingsClick?.invoke() }
            )
            else -> ForecastViewHolder(
                ItemDailyForecastCardBinding.inflate(inflater, parent, false),
                onDetailsClick
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is DailyForecastRow.ScreenHeader -> (holder as HeaderViewHolder).bind(row)
            is DailyForecastRow.Forecast ->
                (holder as ForecastViewHolder).bind(row.item, displaySettings)
        }
    }

    private fun buildRows(): List<DailyForecastRow> = buildList(forecastItems.size + 1) {
        screenHeader?.let(::add)
        forecastItems.forEach { add(DailyForecastRow.Forecast(it)) }
    }

    private class HeaderViewHolder(
        private val binding: ItemForecastScreenHeaderBinding,
        onLocationClick: () -> Unit,
        onSearchClick: () -> Unit,
        onSettingsClick: () -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {
        init {
            binding.locationToolbar.setOnLocationClickListener { onLocationClick() }
            binding.locationToolbar.setOnSearchClickListener { onSearchClick() }
            binding.locationToolbar.setOnSettingsClickListener { onSettingsClick() }
        }

        fun bind(row: DailyForecastRow.ScreenHeader) {
            binding.locationToolbar.bindLocation(row.cityRegion, row.country)
            binding.tvForecastTitle.setText(R.string.nav_daily)
            binding.layoutForecastUpdated.isVisible = row.updatedLabel != null
            binding.tvForecastUpdated.text = row.updatedLabel.orEmpty()
        }
    }

    private class ForecastViewHolder(
        private val binding: ItemDailyForecastCardBinding,
        private val onDetailsClick: (String) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var currentDate: String? = null

        init {
            binding.tvDailyDetails.setOnClickListener {
                currentDate?.let(onDetailsClick)
            }
            binding.layoutDailyCard.setOnClickListener {
                currentDate?.let(onDetailsClick)
            }
        }

        fun bind(item: DailyForecastItem, settings: WeatherDisplaySettings) {
            val context = binding.root.context
            currentDate = item.date
            binding.tvDailyCardDate.text =
                WeatherDisplayFormatter.formatWeekdayDate(item.date)
            bindPeriod(
                binding.dailyDaySummary,
                item.dayForecast,
                context.getString(R.string.day_period),
                settings
            )
            bindPeriod(
                binding.dailyNightSummary,
                item.nightForecast,
                context.getString(R.string.night_period),
                settings
            )
        }

        private fun bindPeriod(
            binding: ItemDailyPeriodSummaryBinding,
            period: HourlyForecastItem?,
            label: String,
            settings: WeatherDisplaySettings
        ) {
            binding.tvPeriodName.text = label
            binding.root.isVisible = period != null
            if (period == null) return

            val context = binding.root.context
            binding.ivPeriodIcon.load(period.iconUrl) {
                crossfade(true)
                placeholder(R.drawable.ic_hero_partly_cloudy)
            }
            binding.tvPeriodCondition.text = period.conditionText
            binding.tvPeriodTemperature.text = WeatherDisplayFormatter.formatTemperature(
                context,
                period.tempC,
                settings
            )
            binding.tvPeriodRainChance.text = context.getString(
                R.string.percent_format,
                period.chanceOfRain
            )
        }
    }

    private companion object {
        const val VIEW_TYPE_HEADER = 0
        const val VIEW_TYPE_DAILY = 1

        val DiffCallback = object : DiffUtil.ItemCallback<DailyForecastRow>() {
            override fun areItemsTheSame(
                oldItem: DailyForecastRow,
                newItem: DailyForecastRow
            ): Boolean = when {
                oldItem is DailyForecastRow.ScreenHeader && newItem is DailyForecastRow.ScreenHeader ->
                    true
                oldItem is DailyForecastRow.Forecast && newItem is DailyForecastRow.Forecast ->
                    oldItem.item.date == newItem.item.date
                else -> false
            }

            override fun areContentsTheSame(
                oldItem: DailyForecastRow,
                newItem: DailyForecastRow
            ): Boolean = oldItem == newItem
        }
    }
}

internal sealed interface DailyForecastRow {
    data class ScreenHeader(
        val cityRegion: String,
        val country: String,
        val updatedLabel: String?
    ) : DailyForecastRow

    data class Forecast(val item: DailyForecastItem) : DailyForecastRow
}

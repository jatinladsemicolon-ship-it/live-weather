package com.jaydippatel.liveweather.presentation.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.jaydippatel.common.extension.setVisibleAnimated
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemHourlyDateHeaderBinding
import com.jaydippatel.liveweather.databinding.ItemHourlyForecastFullBinding
import com.jaydippatel.liveweather.databinding.ItemHourlyDetailBinding
import com.jaydippatel.liveweather.databinding.ItemForecastScreenHeaderBinding
import com.jaydippatel.liveweather.domain.model.HourlyForecastItem
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplayFormatter
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplaySettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal class FullHourlyForecastAdapter :
    ListAdapter<HourlyForecastRow, RecyclerView.ViewHolder>(DiffCallback) {

    private var displaySettings = WeatherDisplaySettings()
    private var timeZoneId = TimeZone.getDefault().id
    private var expandedHourEpoch: Long? = null
    private var forecastItems: List<HourlyForecastItem> = emptyList()
    private var screenHeader: HourlyForecastRow.ScreenHeader? = null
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
        items: List<HourlyForecastItem>,
        timeZoneId: String,
        settings: WeatherDisplaySettings,
        cityRegion: String,
        country: String,
        updatedLabel: String?
    ) {
        if (expandedHourEpoch != null && items.none { it.timeEpoch == expandedHourEpoch }) {
            expandedHourEpoch = null
        }
        forecastItems = items
        this.timeZoneId = timeZoneId
        displaySettings = settings
        screenHeader = HourlyForecastRow.ScreenHeader(
            cityRegion = cityRegion,
            country = country,
            updatedLabel = updatedLabel
        )
        submitList(buildRows())
    }

    override fun getItemViewType(position: Int): Int =
        when (getItem(position)) {
            is HourlyForecastRow.ScreenHeader -> VIEW_TYPE_SCREEN_HEADER
            is HourlyForecastRow.DateHeader -> VIEW_TYPE_DATE
            is HourlyForecastRow.Forecast -> VIEW_TYPE_FORECAST
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_TYPE_SCREEN_HEADER -> ScreenHeaderViewHolder(
                ItemForecastScreenHeaderBinding.inflate(inflater, parent, false),
                { onLocationClick?.invoke() },
                { onSearchClick?.invoke() },
                { onSettingsClick?.invoke() }
            )
            VIEW_TYPE_DATE -> DateViewHolder(
                ItemHourlyDateHeaderBinding.inflate(inflater, parent, false)
            )
            else -> ForecastViewHolder(
                ItemHourlyForecastFullBinding.inflate(inflater, parent, false),
                ::toggleExpanded
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is HourlyForecastRow.ScreenHeader -> (holder as ScreenHeaderViewHolder).bind(row)
            is HourlyForecastRow.DateHeader -> (holder as DateViewHolder).bind(row)
            is HourlyForecastRow.Forecast -> (holder as ForecastViewHolder).bind(
                row,
                displaySettings,
                timeZoneId
            )
        }
    }

    private fun toggleExpanded(epoch: Long) {
        expandedHourEpoch = if (expandedHourEpoch == epoch) null else epoch
        submitList(buildRows())
    }

//    private fun buildRows(): List<HourlyForecastRow> {
//        val rows = ArrayList<HourlyForecastRow>(forecastItems.size + 7)
//        screenHeader?.let(rows::add)
//        var previousDateKey: String? = null
//        val dateKeyFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
//            timeZone = TimeZone.getTimeZone(timeZoneId)
//        }
//        forecastItems.forEach { item ->
//            val dateKey = dateKeyFormatter.format(Date(item.timeEpoch * MILLIS_PER_SECOND))
//            if (dateKey != previousDateKey) {
//                rows += HourlyForecastRow.DateHeader(
//                    key = dateKey,
//                    title = WeatherDisplayFormatter.formatHourlyDate(
//                        item.timeEpoch,
//                        timeZoneId,
//                        displaySettings
//                    )
//                )
//                previousDateKey = dateKey
//            }
//            rows += HourlyForecastRow.Forecast(
//                item = item,
//                isExpanded = expandedHourEpoch == item.timeEpoch
//            )
//        }
//        return rows
//    }

    private fun buildRows(): List<HourlyForecastRow> {
        val formatKey = "$timeZoneId|${displaySettings.hashCode()}"
        val rows = ArrayList<HourlyForecastRow>(forecastItems.size + 7)
        screenHeader?.let(rows::add)
        var previousDateKey: String? = null
        val dateKeyFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone(timeZoneId)
        }
        forecastItems.forEach { item ->
            val dateKey = dateKeyFormatter.format(Date(item.timeEpoch * MILLIS_PER_SECOND))
            if (dateKey != previousDateKey) {
                rows += HourlyForecastRow.DateHeader(
                    key = dateKey,
                    title = WeatherDisplayFormatter.formatHourlyDate(
                        item.timeEpoch,
                        timeZoneId,
                        displaySettings
                    )
                )
                previousDateKey = dateKey
            }
            rows += HourlyForecastRow.Forecast(
                item = item,
                isExpanded = expandedHourEpoch == item.timeEpoch,
                formatKey = formatKey
            )
        }
        return rows
    }
    private class ScreenHeaderViewHolder(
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

        fun bind(row: HourlyForecastRow.ScreenHeader) {
            binding.locationToolbar.bindLocation(row.cityRegion, row.country)
            binding.layoutForecastUpdated.isVisible = row.updatedLabel != null
            binding.tvForecastUpdated.text = row.updatedLabel.orEmpty()
            binding.tvForecastTitle.setText(R.string.nav_hourly)
        }
    }

    private class DateViewHolder(
        private val binding: ItemHourlyDateHeaderBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(row: HourlyForecastRow.DateHeader) {
            binding.root.text = row.title
        }
    }

    private class ForecastViewHolder(
        private val binding: ItemHourlyForecastFullBinding,
        private val onExpandClick: (Long) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var boundEpoch: Long? = null

        init {
            binding.layoutHourlySummary.setOnClickListener {
                boundEpoch?.let(onExpandClick)
            }
        }

        fun bind(
            row: HourlyForecastRow.Forecast,
            settings: WeatherDisplaySettings,
            timeZoneId: String
        ) {
            val item = row.item
            val context = binding.root.context
            boundEpoch = item.timeEpoch

            binding.tvFullHourTime.text =
                WeatherDisplayFormatter.formatHourlyTime(item.timeEpoch, timeZoneId, settings)
            binding.ivFullHourIcon.load(item.iconUrl) {
                crossfade(true)
                placeholder(R.drawable.ic_hero_partly_cloudy)
            }
            binding.tvFullHourTemp.text =
                WeatherDisplayFormatter.formatTemperature(context, item.tempC, settings)
            binding.tvFullHourRainChance.text =
                context.getString(R.string.percent_format, item.chanceOfRain)

            binding.layoutHourlyDetails.setVisibleAnimated(row.isExpanded)
            binding.ivFullHourExpand.rotation = if (row.isExpanded) 180f else 0f
            binding.tvFullHourCondition.text = item.conditionText

            bindDetail(
                binding.detailFeelsLike,
                R.drawable.ic_detail_dew_point,
                context.getString(R.string.feels_like),
                WeatherDisplayFormatter.formatTemperature(context, item.feelsLikeC, settings)
            )
            bindDetail(
                binding.detailWind,
                R.drawable.ic_st_wind,
                context.getString(R.string.wind),
                WeatherDisplayFormatter.formatWindSpeed(
                    context,
                    item.windKph,
                    item.windDirection,
                    settings
                )
            )
            bindDetail(
                binding.detailHumidity,
                R.drawable.ic_detail_humidity,
                context.getString(R.string.humidity),
                context.getString(R.string.percent_format, item.humidityPct)
            )
            bindDetail(
                binding.detailUv,
                R.drawable.ic_detail_uv,
                context.getString(R.string.uv_index),
                WeatherDisplayFormatter.formatUvLevel(context, item.uvIndex)
            )
            bindDetail(
                binding.detailCloud,
                R.drawable.ic_detail_cloud,
                context.getString(R.string.cloud_cover),
                context.getString(R.string.percent_format, item.cloudCoverPct)
            )
            bindDetail(
                binding.detailRain,
                R.drawable.ic_detail_precipitation,
                context.getString(R.string.rain_amount),
                WeatherDisplayFormatter.formatRainAmount(context, item.rainAmountMm, settings)
            )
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
    }

    private companion object {
        const val VIEW_TYPE_DATE = 0
        const val VIEW_TYPE_FORECAST = 1
        const val VIEW_TYPE_SCREEN_HEADER = 2
        const val MILLIS_PER_SECOND = 1000L

        val DiffCallback = object : DiffUtil.ItemCallback<HourlyForecastRow>() {
            override fun areItemsTheSame(
                oldItem: HourlyForecastRow,
                newItem: HourlyForecastRow
            ): Boolean = when {
                oldItem is HourlyForecastRow.ScreenHeader && newItem is HourlyForecastRow.ScreenHeader ->
                    true
                oldItem is HourlyForecastRow.DateHeader && newItem is HourlyForecastRow.DateHeader ->
                    oldItem.key == newItem.key
                oldItem is HourlyForecastRow.Forecast && newItem is HourlyForecastRow.Forecast ->
                    oldItem.item.timeEpoch == newItem.item.timeEpoch
                else -> false
            }

            override fun areContentsTheSame(
                oldItem: HourlyForecastRow,
                newItem: HourlyForecastRow
            ): Boolean = oldItem == newItem
        }
    }
}

internal sealed interface HourlyForecastRow {
    data class ScreenHeader(
        val cityRegion: String,
        val country: String,
        val updatedLabel: String?
    ) : HourlyForecastRow
    data class DateHeader(val key: String, val title: String) : HourlyForecastRow
    data class Forecast(val item: HourlyForecastItem, val isExpanded: Boolean, val formatKey: String) : HourlyForecastRow
}

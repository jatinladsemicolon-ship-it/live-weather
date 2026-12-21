package com.jaydippatel.liveweather.presentation.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemHourlyForecastBinding
import com.jaydippatel.liveweather.domain.model.HourlyForecastItem
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplayFormatter
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplaySettings

internal class HourlyForecastAdapter :
    ListAdapter<HourlyForecastItem, HourlyForecastAdapter.HourlyViewHolder>(DiffCallback) {

    private var displaySettings = WeatherDisplaySettings()
    private var timeZoneId = ""

    fun updateDisplaySettings(settings: WeatherDisplaySettings, timeZoneId: String) {
        if (displaySettings == settings && this.timeZoneId == timeZoneId) return
        displaySettings = settings
        this.timeZoneId = timeZoneId
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HourlyViewHolder {
        val binding = ItemHourlyForecastBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return HourlyViewHolder(binding) {
            this@HourlyForecastAdapter.displaySettings to this@HourlyForecastAdapter.timeZoneId
        }
    }

    override fun onBindViewHolder(holder: HourlyViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class HourlyViewHolder(
        private val binding: ItemHourlyForecastBinding,
        private val getDisplaySettings: () -> Pair<WeatherDisplaySettings, String>
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: HourlyForecastItem) {
            val context = binding.root.context
            val (displaySettings, timeZoneId) = getDisplaySettings()
            binding.tvHourLabel.text = WeatherDisplayFormatter.formatHour(
                item.timeEpoch,
                item.isNow,
                timeZoneId,
                displaySettings
            )
            binding.tvHourLabel.setTextColor(
                ContextCompat.getColor(
                    context,
                    if (item.isNow) R.color.primary else R.color.gray_1
                )
            )
            binding.ivHourIcon.load(item.iconUrl) {
                crossfade(true)
            }
            binding.tvHourTemp.text =
                WeatherDisplayFormatter.formatTemperature(context, item.tempC, displaySettings)

            val showRain = item.chanceOfRain > 0
            binding.layoutRainChance.isVisible = showRain
            if (showRain) {
                binding.tvRainChance.text = context.getString(
                    R.string.percent_format,
                    item.chanceOfRain
                )
            }
        }
    }

    private companion object {
        val DiffCallback = object : DiffUtil.ItemCallback<HourlyForecastItem>() {
            override fun areItemsTheSame(
                oldItem: HourlyForecastItem,
                newItem: HourlyForecastItem
            ): Boolean = oldItem.timeEpoch == newItem.timeEpoch

            override fun areContentsTheSame(
                oldItem: HourlyForecastItem,
                newItem: HourlyForecastItem
            ): Boolean = oldItem == newItem
        }
    }
}

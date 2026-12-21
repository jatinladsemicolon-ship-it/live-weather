package com.jaydippatel.liveweather.presentation.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemDailyForecastBinding
import com.jaydippatel.liveweather.domain.model.DailyForecastItem
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplayFormatter
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplaySettings

internal class DailyForecastAdapter(
    private val onDayClick: (DailyForecastItem) -> Unit
) : ListAdapter<DailyForecastItem, DailyForecastAdapter.DailyViewHolder>(DiffCallback) {

    private var displaySettings = WeatherDisplaySettings()

    fun updateDisplaySettings(settings: WeatherDisplaySettings) {
        if (displaySettings == settings) return
        displaySettings = settings
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DailyViewHolder {
        val binding = ItemDailyForecastBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return DailyViewHolder(binding, onDayClick) { this@DailyForecastAdapter.displaySettings }
    }

    override fun onBindViewHolder(holder: DailyViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class DailyViewHolder(
        private val binding: ItemDailyForecastBinding,
        private val onDayClick: (DailyForecastItem) -> Unit,
        private val getDisplaySettings: () -> WeatherDisplaySettings
    ) : RecyclerView.ViewHolder(binding.root) {

        private var currentItem: DailyForecastItem? = null

        init {
            binding.root.setOnClickListener {
                currentItem?.let(onDayClick)
            }
        }

        fun bind(item: DailyForecastItem) {
            currentItem = item
            val context = binding.root.context

            binding.tvDayLabel.text = item.dayLabel
            binding.tvDayLabel.setTextColor(
                ContextCompat.getColor(
                    context,
                    if (item.isToday) R.color.primary else R.color.dark
                )
            )
            val displaySettings = getDisplaySettings()
            binding.tvDateLabel.text = WeatherDisplayFormatter.formatDate(item.date)
            binding.ivDayIcon.load(item.iconUrl) {
                crossfade(true)
            }
            binding.tvDayCondition.text = item.conditionText
            binding.tvDayLowTemp.text =
                WeatherDisplayFormatter.formatTemperature(context, item.lowC, displaySettings)
            binding.tvDayHighTemp.text =
                WeatherDisplayFormatter.formatTemperature(context, item.highC, displaySettings)
        }
    }

    private companion object {
        val DiffCallback = object : DiffUtil.ItemCallback<DailyForecastItem>() {
            override fun areItemsTheSame(
                oldItem: DailyForecastItem,
                newItem: DailyForecastItem
            ): Boolean = oldItem.date == newItem.date

            override fun areContentsTheSame(
                oldItem: DailyForecastItem,
                newItem: DailyForecastItem
            ): Boolean = oldItem == newItem
        }
    }
}

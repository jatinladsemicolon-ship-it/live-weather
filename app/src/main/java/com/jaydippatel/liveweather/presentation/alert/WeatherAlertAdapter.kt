package com.jaydippatel.liveweather.presentation.alert

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.databinding.ItemWeatherAlertBinding
import com.jaydippatel.liveweather.domain.model.WeatherAlert
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplayFormatter
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplaySettings

internal class WeatherAlertAdapter :
    ListAdapter<WeatherAlert, WeatherAlertAdapter.AlertViewHolder>(DiffCallback) {

    private var displaySettings = WeatherDisplaySettings()

    fun updateDisplaySettings(settings: WeatherDisplaySettings) {
        if (displaySettings == settings) return
        displaySettings = settings
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AlertViewHolder {
        val binding = ItemWeatherAlertBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return AlertViewHolder(binding) { displaySettings }
    }

    override fun onBindViewHolder(holder: AlertViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class AlertViewHolder(
        private val binding: ItemWeatherAlertBinding,
        private val getDisplaySettings: () -> WeatherDisplaySettings
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: WeatherAlert) {
            val displaySettings = getDisplaySettings()
            binding.tvAlertLocation.text = item.locationDisplay
            binding.tvAlertLocation.isVisible = item.locationDisplay.isNotBlank()
            binding.dividerTop.isVisible = item.locationDisplay.isNotBlank()

            binding.tvAlertTitle.text = item.title
            val startTime = item.startEpochMillis?.let {
                WeatherDisplayFormatter.formatEpochDateTime(it, item.timeZoneId, displaySettings)
            } ?: item.startTime
            val endTime = item.endEpochMillis?.let {
                WeatherDisplayFormatter.formatEpochDateTime(it, item.timeZoneId, displaySettings)
            } ?: item.endTime
            binding.layoutAlertStart.isVisible = startTime.isNotBlank()
            binding.tvAlertStartTime.text = startTime
            binding.layoutAlertEnd.isVisible = endTime.isNotBlank()
            binding.tvAlertEndTime.text = endTime

            val showHeadline = item.headline.isNotBlank() && item.headline != item.title
            binding.tvAlertHeadline.text = item.headline
            binding.tvAlertHeadline.isVisible = showHeadline

            binding.tvAlertDescription.text = item.description
            binding.tvAlertDescription.isVisible = item.description.isNotBlank()

            binding.tvAlertInstruction.text = item.instruction
            binding.tvAlertInstruction.isVisible = item.instruction.isNotBlank()
        }
    }

    private companion object {
        val DiffCallback = object : DiffUtil.ItemCallback<WeatherAlert>() {
            override fun areItemsTheSame(
                oldItem: WeatherAlert,
                newItem: WeatherAlert
            ): Boolean = oldItem.title == newItem.title &&
                oldItem.startTime == newItem.startTime &&
                oldItem.endTime == newItem.endTime

            override fun areContentsTheSame(
                oldItem: WeatherAlert,
                newItem: WeatherAlert
            ): Boolean = oldItem == newItem
        }
    }
}

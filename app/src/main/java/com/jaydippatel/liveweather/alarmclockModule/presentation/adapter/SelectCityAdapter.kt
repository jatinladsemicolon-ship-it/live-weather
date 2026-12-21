package com.jaydippatel.liveweather.alarmclockModule.presentation.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.alarmclockModule.domain.model.WorldClock
import com.jaydippatel.liveweather.databinding.ItemSelectCityBinding

class SelectCityAdapter(
    private val onCityClicked: (WorldClock) -> Unit
) : ListAdapter<WorldClock, SelectCityAdapter.ViewHolder>(DiffCallback) {

    private var selectedTimezoneId: String? = null

    fun submit(list: List<WorldClock>, selectedTimezoneId: String?) {
        val previousSelected = this.selectedTimezoneId
        this.selectedTimezoneId = selectedTimezoneId
        submitList(list) {
            refreshSelection(previousSelected, selectedTimezoneId)
        }
    }

    private fun refreshSelection(previous: String?, current: String?) {
        currentList.forEachIndexed { index, item ->
            if (item.timezoneId == previous || item.timezoneId == current) {
                notifyItemChanged(index)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemSelectCityBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position), selectedTimezoneId)
    }

    inner class ViewHolder(
        private val binding: ItemSelectCityBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: WorldClock, selectedId: String?) {
            binding.tvCityName.text = item.cityName
            binding.tvCountry.text = item.country
            val selected = item.timezoneId == selectedId
            binding.ivRadio.setImageResource(
                if (selected) R.drawable.ic_alarm_clock_radio_selected else R.drawable.ic_radio_unselected
            )
            binding.root.setOnClickListener { onCityClicked(item) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<WorldClock>() {
        override fun areItemsTheSame(oldItem: WorldClock, newItem: WorldClock): Boolean {
            return oldItem.timezoneId == newItem.timezoneId
        }

        override fun areContentsTheSame(oldItem: WorldClock, newItem: WorldClock): Boolean {
            return oldItem == newItem
        }
    }
}

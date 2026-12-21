package com.jaydippatel.liveweather.alarmclockModule.presentation.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.alarmclockModule.presentation.snooze.SnoozeOption
import com.jaydippatel.liveweather.databinding.ItemSnoozeOptionBinding

class SnoozeOptionAdapter(
    private val onOptionClicked: (SnoozeOption) -> Unit
) : ListAdapter<SnoozeOption, SnoozeOptionAdapter.ViewHolder>(DiffCallback) {

    private var selectedMinutes: Int = 0
    private var isCustomSelected: Boolean = false

    fun submit(list: List<SnoozeOption>, selectedMinutes: Int, isCustomSelected: Boolean) {
        val previousMinutes = this.selectedMinutes
        val previousCustom = this.isCustomSelected
        this.selectedMinutes = selectedMinutes
        this.isCustomSelected = isCustomSelected
        submitList(list) {
            currentList.forEachIndexed { index, item ->
                val wasSelected = item.isSelected(previousMinutes, previousCustom)
                val isSelected = item.isSelected(selectedMinutes, isCustomSelected)
                if (wasSelected || isSelected) notifyItemChanged(index)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemSnoozeOptionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position), selectedMinutes, isCustomSelected)
    }

    inner class ViewHolder(
        private val binding: ItemSnoozeOptionBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(
            item: SnoozeOption,
            selectedMinutes: Int,
            isCustomSelected: Boolean
        ) = with(binding) {
            tvLabel.text = if (item.isCustom) {
                root.context.getString(R.string.alarm_snooze_custom)
            } else {
                root.context.getString(R.string.alarm_snooze_minute, item.minutes)
            }
            val selected = item.isSelected(selectedMinutes, isCustomSelected)
            ivRadio.setImageResource(
                if (selected) R.drawable.ic_alarm_clock_radio_selected else R.drawable.ic_radio_unselected
            )
            root.setOnClickListener { onOptionClicked(item) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<SnoozeOption>() {
        override fun areItemsTheSame(oldItem: SnoozeOption, newItem: SnoozeOption): Boolean {
            return oldItem.isCustom == newItem.isCustom && oldItem.minutes == newItem.minutes
        }

        override fun areContentsTheSame(oldItem: SnoozeOption, newItem: SnoozeOption): Boolean {
            return oldItem == newItem
        }
    }

    private fun SnoozeOption.isSelected(selectedMinutes: Int, isCustomSelected: Boolean): Boolean {
        return if (isCustom) isCustomSelected else !isCustomSelected && minutes == selectedMinutes
    }
}

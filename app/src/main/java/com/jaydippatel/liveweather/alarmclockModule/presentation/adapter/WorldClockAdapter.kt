package com.jaydippatel.liveweather.alarmclockModule.presentation.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.alarmclockModule.presentation.worldclock.WorldClockItemUi
import com.jaydippatel.liveweather.databinding.ItemWorldClockBinding

class WorldClockAdapter(
    private val onItemLongClicked: (WorldClockItemUi, View) -> Unit
) : ListAdapter<WorldClockItemUi, WorldClockAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemWorldClockBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(
        private val binding: ItemWorldClockBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: WorldClockItemUi) {
            binding.tvCityName.text = item.cityLine
            binding.tvOffset.text = item.offsetText
            binding.tvTime.text = item.timeText
            binding.tvDate.text = item.dateText
            binding.root.setOnLongClickListener {
                onItemLongClicked(item, binding.root)
                true
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<WorldClockItemUi>() {
        override fun areItemsTheSame(oldItem: WorldClockItemUi, newItem: WorldClockItemUi): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: WorldClockItemUi, newItem: WorldClockItemUi): Boolean {
            return oldItem == newItem
        }
    }
}

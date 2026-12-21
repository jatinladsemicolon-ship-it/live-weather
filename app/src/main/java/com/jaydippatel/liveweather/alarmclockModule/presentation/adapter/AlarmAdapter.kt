package com.jaydippatel.liveweather.alarmclockModule.presentation.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.presentation.alarm.AlarmDaysFormatter
import com.jaydippatel.liveweather.databinding.ItemAlarmBinding

class AlarmAdapter(
    private val onToggle: (Alarm, Boolean) -> Unit,
    private val onClick: (Alarm) -> Unit,
    private val onLongClick: (Alarm, View) -> Unit
) : ListAdapter<Alarm, AlarmAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemAlarmBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(
        private val binding: ItemAlarmBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: Alarm) = with(binding) {
            tvLabel.text = item.title
            tvTime.text = String.format("%02d:%02d", item.hour, item.minute)
            tvAmPm.text = root.context.getString(if (item.isAm) R.string.alarm_am else R.string.alarm_pm)
            tvDays.text = AlarmDaysFormatter.format(root.context, item.days)
            switchEnabled.setOnCheckedChangeListener(null)
            switchEnabled.isChecked = item.isEnabled
            switchEnabled.setOnCheckedChangeListener { _, isChecked ->
                onToggle(item, isChecked)
            }
            root.setOnClickListener { onClick(item) }
            root.setOnLongClickListener {
                onLongClick(item, root)
                true
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<Alarm>() {
        override fun areItemsTheSame(oldItem: Alarm, newItem: Alarm) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Alarm, newItem: Alarm) = oldItem == newItem
    }
}

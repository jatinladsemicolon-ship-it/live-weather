package com.jaydippatel.liveweather.alarmclockModule.presentation.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.alarmclockModule.domain.model.AlarmSound
import com.jaydippatel.liveweather.databinding.ItemAlarmSoundBinding

class AlarmSoundAdapter(
    private val onSoundClicked: (AlarmSound) -> Unit
) : ListAdapter<AlarmSound, AlarmSoundAdapter.ViewHolder>(DiffCallback) {

    private var selectedUri: String = ""

    fun submit(list: List<AlarmSound>, selectedUri: String) {
        val previous = this.selectedUri
        this.selectedUri = selectedUri
        submitList(list) {
            currentList.forEachIndexed { index, item ->
                if (item.uri == previous || item.uri == selectedUri) {
                    notifyItemChanged(index)
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemAlarmSoundBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position), selectedUri)
    }

    inner class ViewHolder(
        private val binding: ItemAlarmSoundBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: AlarmSound, selectedUri: String) = with(binding) {
            tvName.text = item.name
            ivIcon.setImageResource(
                if (item.isSilent) R.drawable.ic_alarm_silent else R.drawable.ic_alarm_bell
            )
            ivRadio.setImageResource(
                if (item.uri == selectedUri) R.drawable.ic_alarm_clock_radio_selected
                else R.drawable.ic_radio_unselected
            )
            root.setOnClickListener { onSoundClicked(item) }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<AlarmSound>() {
        override fun areItemsTheSame(oldItem: AlarmSound, newItem: AlarmSound) = oldItem.uri == newItem.uri
        override fun areContentsTheSame(oldItem: AlarmSound, newItem: AlarmSound) = oldItem == newItem
    }
}

package com.jaydippatel.liveweather.smsModule.presentation.aftercall

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.databinding.ItemSmsAfterCallReminderBinding

class SmsAfterCallReminderAdapter(
    private val onDeleteClick: (AfterCallReminderUiItem) -> Unit
) : ListAdapter<AfterCallReminderUiItem, SmsAfterCallReminderAdapter.ReminderViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReminderViewHolder {
        val binding = ItemSmsAfterCallReminderBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ReminderViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ReminderViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ReminderViewHolder(
        private val binding: ItemSmsAfterCallReminderBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: AfterCallReminderUiItem) {
            with(binding) {
                tvReminderTitle.text = item.title
                tvReminderTime.text = item.formattedTime
                btnDeleteReminder.setOnClickListener { onDeleteClick(item) }
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<AfterCallReminderUiItem>() {
        override fun areItemsTheSame(
            oldItem: AfterCallReminderUiItem,
            newItem: AfterCallReminderUiItem
        ): Boolean = oldItem.id == newItem.id

        override fun areContentsTheSame(
            oldItem: AfterCallReminderUiItem,
            newItem: AfterCallReminderUiItem
        ): Boolean = oldItem == newItem
    }
}

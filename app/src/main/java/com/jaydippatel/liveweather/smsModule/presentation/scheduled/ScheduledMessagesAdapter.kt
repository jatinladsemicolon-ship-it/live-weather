package com.jaydippatel.liveweather.smsModule.presentation.scheduled

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.common.extension.popVisible
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemSmsScheduledBinding

class ScheduledMessagesAdapter(
    private val onItemClick: (ScheduledMessageUiModel) -> Unit,
    private val onItemLongClick: (View, ScheduledMessageUiModel) -> Unit
) : ListAdapter<ScheduledMessageUiModel, ScheduledMessagesAdapter.ScheduledViewHolder>(DiffCallback) {

    private var isSelectionMode: Boolean = false
    private var selectedIds: Set<String> = emptySet()

    fun updateSelection(selectionMode: Boolean, ids: Set<String>) {
        val changed = isSelectionMode != selectionMode || selectedIds != ids
        isSelectionMode = selectionMode
        selectedIds = ids
        if (changed) {
            notifyItemRangeChanged(0, itemCount, PAYLOAD_SELECTION)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ScheduledViewHolder {
        val binding = ItemSmsScheduledBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ScheduledViewHolder(binding, onItemClick, onItemLongClick)
    }

    override fun onBindViewHolder(holder: ScheduledViewHolder, position: Int) {
        val item = getItem(position)
        holder.bind(item, isSelectionMode, item.id in selectedIds)
    }

    override fun onBindViewHolder(
        holder: ScheduledViewHolder,
        position: Int,
        payloads: MutableList<Any>
    ) {
        if (payloads.contains(PAYLOAD_SELECTION)) {
            val item = getItem(position)
            holder.bindSelection(isSelectionMode, item.id in selectedIds)
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    class ScheduledViewHolder(
        private val binding: ItemSmsScheduledBinding,
        private val onItemClick: (ScheduledMessageUiModel) -> Unit,
        private val onItemLongClick: (View, ScheduledMessageUiModel) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var currentItem: ScheduledMessageUiModel? = null

        init {
            binding.root.setOnClickListener {
                currentItem?.let(onItemClick)
            }
            binding.root.setOnLongClickListener { view ->
                currentItem?.let { item ->
                    onItemLongClick(view, item)
                    true
                } ?: false
            }
        }

        fun bind(item: ScheduledMessageUiModel, selectionMode: Boolean, isSelected: Boolean) {
            currentItem = item
            val context = binding.root.context
            binding.tvRecipient.text = item.recipientAddress
            binding.tvScheduledTime.text = item.formattedScheduleTime
            binding.tvBody.text = item.body
            binding.layoutAvatar.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(context, item.avatarColorRes)
            )
            bindSelection(selectionMode, isSelected)
        }

        fun bindSelection(selectionMode: Boolean, isSelected: Boolean) {
            binding.ivSelectCheck.isVisible = selectionMode
            binding.ivSelectCheck.setImageResource(
                if (isSelected) R.drawable.ic_sms_radio_selected else R.drawable.ic_sms_radio_unselected
            )
        }
    }

    private companion object {
        const val PAYLOAD_SELECTION = "payload_selection"

        val DiffCallback = object : DiffUtil.ItemCallback<ScheduledMessageUiModel>() {
            override fun areItemsTheSame(
                oldItem: ScheduledMessageUiModel,
                newItem: ScheduledMessageUiModel
            ): Boolean = oldItem.id == newItem.id

            override fun areContentsTheSame(
                oldItem: ScheduledMessageUiModel,
                newItem: ScheduledMessageUiModel
            ): Boolean = oldItem == newItem
        }
    }
}

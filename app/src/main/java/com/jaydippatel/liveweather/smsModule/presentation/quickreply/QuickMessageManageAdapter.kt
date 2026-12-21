package com.jaydippatel.liveweather.smsModule.presentation.quickreply

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.databinding.ItemQuickMessageManageBinding
import com.jaydippatel.liveweather.smsModule.domain.model.QuickMessage

class QuickMessageManageAdapter(
    private val onDeleteClick: (QuickMessage) -> Unit
) : ListAdapter<QuickMessage, QuickMessageManageAdapter.ManageViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ManageViewHolder {
        val binding = ItemQuickMessageManageBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ManageViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ManageViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ManageViewHolder(
        private val binding: ItemQuickMessageManageBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: QuickMessage) {
            with(binding) {
                tvQuickText.text = item.text
                btnDelete.isVisible = item.isCustom
                btnDelete.setOnClickListener { onDeleteClick(item) }
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<QuickMessage>() {
        override fun areItemsTheSame(oldItem: QuickMessage, newItem: QuickMessage): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: QuickMessage, newItem: QuickMessage): Boolean =
            oldItem == newItem
    }
}

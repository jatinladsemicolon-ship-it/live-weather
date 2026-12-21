package com.jaydippatel.liveweather.contactModule.presentation.block

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.contactModule.domain.model.BlockedCallNumber
import com.jaydippatel.liveweather.databinding.ItemBlockedNumberBinding

class BlockedNumberAdapter(
    private val onUnblock: (BlockedCallNumber) -> Unit
) : ListAdapter<BlockedCallNumber, BlockedNumberAdapter.BlockedNumberViewHolder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BlockedNumberViewHolder {
        val binding = ItemBlockedNumberBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return BlockedNumberViewHolder(binding, onUnblock)
    }

    override fun onBindViewHolder(holder: BlockedNumberViewHolder, position: Int) {
        holder.bind(getItem(position), position == itemCount - 1)
    }

    class BlockedNumberViewHolder(
        private val binding: ItemBlockedNumberBinding,
        private val onUnblock: (BlockedCallNumber) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var current: BlockedCallNumber? = null

        init {
            binding.btnUnblock.setOnClickListener {
                current?.let(onUnblock)
            }
        }

        fun bind(item: BlockedCallNumber, isLast: Boolean) {
            current = item
            with(binding) {
                val name = item.contactName?.takeIf { it.isNotBlank() }
                tvNumber.text = name ?: item.displayNumber
                tvContactName.text = item.displayNumber
                tvContactName.isVisible = name != null && name != item.displayNumber
                viewDivider.isVisible = !isLast
            }
        }
    }

    private companion object {
        val Diff = object : DiffUtil.ItemCallback<BlockedCallNumber>() {
            override fun areItemsTheSame(oldItem: BlockedCallNumber, newItem: BlockedCallNumber): Boolean =
                oldItem.normalizedNumber == newItem.normalizedNumber

            override fun areContentsTheSame(oldItem: BlockedCallNumber, newItem: BlockedCallNumber): Boolean =
                oldItem.normalizedNumber == newItem.normalizedNumber &&
                    oldItem.displayNumber == newItem.displayNumber &&
                    oldItem.contactName == newItem.contactName &&
                    oldItem.blockedAtMillis == newItem.blockedAtMillis
        }
    }
}

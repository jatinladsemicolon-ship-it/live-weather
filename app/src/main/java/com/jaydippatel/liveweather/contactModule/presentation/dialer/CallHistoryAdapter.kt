package com.jaydippatel.liveweather.contactModule.presentation.dialer

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemCallHistoryBinding

class CallHistoryAdapter : ListAdapter<CallHistoryRow, CallHistoryAdapter.HistoryViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val binding = ItemCallHistoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return HistoryViewHolder(binding)
    }

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class HistoryViewHolder(
        private val binding: ItemCallHistoryBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: CallHistoryRow) {
            with(binding) {
                root.setBackgroundResource(
                    when (item.cardEdge) {
                        RecentCardEdge.SINGLE -> R.drawable.bg_contact_recent_single
                        RecentCardEdge.TOP -> R.drawable.bg_contact_recent_top
                        RecentCardEdge.MIDDLE -> R.drawable.bg_contact_recent_middle
                        RecentCardEdge.BOTTOM -> R.drawable.bg_contact_recent_bottom
                    }
                )
                ivHistoryDirection.setImageResource(item.iconRes)
                tvHistoryTitle.setText(item.titleRes)
                tvHistoryTitle.setTextColor(ContextCompat.getColor(root.context, item.titleColorRes))
                tvHistoryTime.text = item.timeText
                viewHistoryDivider.isVisible = item.cardEdge == RecentCardEdge.TOP ||
                    item.cardEdge == RecentCardEdge.MIDDLE
            }
        }
    }

    private companion object {
        val DiffCallback = object : DiffUtil.ItemCallback<CallHistoryRow>() {
            override fun areItemsTheSame(oldItem: CallHistoryRow, newItem: CallHistoryRow): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: CallHistoryRow, newItem: CallHistoryRow): Boolean =
                oldItem == newItem
        }
    }
}

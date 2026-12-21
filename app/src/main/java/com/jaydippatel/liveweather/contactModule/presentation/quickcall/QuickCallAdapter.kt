package com.jaydippatel.liveweather.contactModule.presentation.quickcall

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.domain.model.QuickCallResponse
import com.jaydippatel.liveweather.databinding.ItemQuickCallResponseBinding

class QuickCallAdapter(
    private val onDelete: (QuickCallResponse) -> Unit
) : ListAdapter<QuickCallResponse, QuickCallAdapter.QuickCallViewHolder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): QuickCallViewHolder {
        val binding = ItemQuickCallResponseBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return QuickCallViewHolder(binding, onDelete)
    }

    override fun onBindViewHolder(holder: QuickCallViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class QuickCallViewHolder(
        private val binding: ItemQuickCallResponseBinding,
        private val onDelete: (QuickCallResponse) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var current: QuickCallResponse? = null

        init {
            binding.btnDelete.setOnClickListener {
                current?.let(onDelete)
            }
        }

        fun bind(item: QuickCallResponse) {
            current = item
            with(binding) {
                tvMessage.text = item.text
                btnDelete.setImageResource(
                    if (item.canDelete) R.drawable.ic_remove_dash_fill else R.drawable.ic_remove_dash
                )
            }
        }
    }

    private companion object {
        val Diff = object : DiffUtil.ItemCallback<QuickCallResponse>() {
            override fun areItemsTheSame(oldItem: QuickCallResponse, newItem: QuickCallResponse): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: QuickCallResponse, newItem: QuickCallResponse): Boolean =
                oldItem == newItem
        }
    }
}

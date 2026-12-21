package com.jaydippatel.liveweather.smsModule.presentation.quickreply

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemQuickReplyOptionBinding

data class QuickReplyOptionUiModel(
    val id: String,
    val text: String,
    val isSelected: Boolean
)

class QuickReplyOptionAdapter(
    private val onOptionClick: (QuickReplyOptionUiModel) -> Unit
) : ListAdapter<QuickReplyOptionUiModel, QuickReplyOptionAdapter.OptionViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OptionViewHolder {
        val binding = ItemQuickReplyOptionBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return OptionViewHolder(binding)
    }

    override fun onBindViewHolder(holder: OptionViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class OptionViewHolder(
        private val binding: ItemQuickReplyOptionBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: QuickReplyOptionUiModel) {
            with(binding) {
                tvQuickText.text = item.text
                ivRadio.setImageResource(
                    if (item.isSelected) {
                        R.drawable.ic_sms_radio_selected
                    } else {
                        R.drawable.ic_sms_radio_unselected
                    }
                )
                root.setOnClickListener { onOptionClick(item) }
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<QuickReplyOptionUiModel>() {
        override fun areItemsTheSame(
            oldItem: QuickReplyOptionUiModel,
            newItem: QuickReplyOptionUiModel
        ): Boolean = oldItem.id == newItem.id

        override fun areContentsTheSame(
            oldItem: QuickReplyOptionUiModel,
            newItem: QuickReplyOptionUiModel
        ): Boolean = oldItem == newItem
    }
}

package com.jaydippatel.liveweather.smsModule.presentation.privatevault

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.databinding.ItemSmsSecurityQuestionBinding

class SecurityQuestionAdapter(
    private val onQuestionSelected: (String) -> Unit
) : ListAdapter<String, SecurityQuestionAdapter.ViewHolder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemSmsSecurityQuestionBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding, onQuestionSelected)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position), position == itemCount - 1)
    }

    class ViewHolder(
        private val binding: ItemSmsSecurityQuestionBinding,
        private val onQuestionSelected: (String) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(question: String, isLast: Boolean) {
            binding.tvQuestionText.text = question
            binding.divider.isVisible = !isLast
            binding.root.setOnClickListener { onQuestionSelected(question) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<String>() {
        override fun areItemsTheSame(oldItem: String, newItem: String): Boolean = oldItem == newItem
        override fun areContentsTheSame(oldItem: String, newItem: String): Boolean = oldItem == newItem
    }
}

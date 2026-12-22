package com.jaydippatel.liveweather.smsModule.presentation.spam

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemSmsBlockedEntryBinding
import com.jaydippatel.liveweather.smsModule.domain.model.BlockedContact
import com.jaydippatel.liveweather.smsModule.domain.model.BlockedKeyword

class CustomBlockingAdapter(
    private val onRemoveKeyword: (BlockedKeyword) -> Unit,
    private val onUnblockNumber: (BlockedContact) -> Unit
) : ListAdapter<CustomBlockingRow, CustomBlockingAdapter.EntryViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EntryViewHolder {
        val binding = ItemSmsBlockedEntryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return EntryViewHolder(binding)
    }

    override fun onBindViewHolder(holder: EntryViewHolder, position: Int) {
        holder.bind(getItem(position), isLast = position == itemCount - 1)
    }

    inner class EntryViewHolder(
        private val binding: ItemSmsBlockedEntryBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private var currentRow: CustomBlockingRow? = null

        init {
            val trigger = {
                when (val row = currentRow) {
                    is CustomBlockingRow.KeywordItem -> onRemoveKeyword(row.keyword)
                    is CustomBlockingRow.NumberItem -> onUnblockNumber(row.contact)
                    null -> Unit
                }
            }
            binding.rowContainer.setOnClickListener { trigger() }
            binding.btnRemove.setOnClickListener { trigger() }
        }

        fun bind(row: CustomBlockingRow, isLast: Boolean) {
            currentRow = row
            with(binding) {
                viewDivider.isVisible = !isLast
                when (row) {
                    is CustomBlockingRow.KeywordItem -> {
                        ivIcon.setImageResource(R.drawable.ic_sms_keyboard)
                        tvTitle.text = row.keyword.keyword
                        tvSubtitle.isVisible = false
                        btnRemove.contentDescription =
                            root.context.getString(R.string.sms_spam_remove_keyword_cd)
                    }
                    is CustomBlockingRow.NumberItem -> {
                        val contact = row.contact
                        val savedName = contact.contactName?.takeIf {
                            it.isNotBlank() && it != contact.displayNumber
                        }
                        ivIcon.setImageResource(R.drawable.ic_contact_person)
                        tvTitle.text = savedName ?: contact.displayNumber
                        tvSubtitle.text = contact.displayNumber
                        tvSubtitle.isVisible = savedName != null
                        btnRemove.contentDescription =
                            root.context.getString(R.string.sms_spam_unblock_number_cd)
                    }
                }
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<CustomBlockingRow>() {
        override fun areItemsTheSame(
            oldItem: CustomBlockingRow,
            newItem: CustomBlockingRow
        ): Boolean = when {
            oldItem is CustomBlockingRow.KeywordItem && newItem is CustomBlockingRow.KeywordItem ->
                oldItem.keyword.normalizedKeyword == newItem.keyword.normalizedKeyword
            oldItem is CustomBlockingRow.NumberItem && newItem is CustomBlockingRow.NumberItem ->
                oldItem.contact.normalizedNumber == newItem.contact.normalizedNumber
            else -> false
        }

        override fun areContentsTheSame(
            oldItem: CustomBlockingRow,
            newItem: CustomBlockingRow
        ): Boolean = oldItem == newItem
    }
}

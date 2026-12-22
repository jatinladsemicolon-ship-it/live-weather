package com.jaydippatel.liveweather.presentation.tabs

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import coil.transform.CircleCropTransformation
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemDrawerSearchHeaderBinding
import com.jaydippatel.liveweather.databinding.ItemDrawerSearchRowBinding

class UnifiedSearchAdapter(
    private val onContactClick: (UnifiedSearchListItem.Contact) -> Unit,
    private val onConversationClick: (UnifiedSearchListItem.Conversation) -> Unit,
    private val onMessageClick: (UnifiedSearchListItem.Message) -> Unit
) : ListAdapter<UnifiedSearchListItem, RecyclerView.ViewHolder>(DiffCallback) {

    override fun getItemViewType(position: Int): Int {
        return when (getItem(position)) {
            is UnifiedSearchListItem.Header -> VIEW_HEADER
            is UnifiedSearchListItem.Contact,
            is UnifiedSearchListItem.Conversation,
            is UnifiedSearchListItem.Message -> VIEW_ROW
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_HEADER) {
            HeaderViewHolder(ItemDrawerSearchHeaderBinding.inflate(inflater, parent, false))
        } else {
            RowViewHolder(
                binding = ItemDrawerSearchRowBinding.inflate(inflater, parent, false),
                onContactClick = onContactClick,
                onConversationClick = onConversationClick,
                onMessageClick = onMessageClick
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is UnifiedSearchListItem.Header -> (holder as HeaderViewHolder).bind(item)
            is UnifiedSearchListItem.Contact,
            is UnifiedSearchListItem.Conversation,
            is UnifiedSearchListItem.Message -> (holder as RowViewHolder).bind(
                item = item,
                isLast = position == itemCount - 1 || getItem(position + 1) is UnifiedSearchListItem.Header
            )
        }
    }

    private class HeaderViewHolder(
        private val binding: ItemDrawerSearchHeaderBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: UnifiedSearchListItem.Header) {
            val titleRes = when (item.section) {
                UnifiedSearchSection.CONTACTS -> R.string.drawer_search_section_contacts
                UnifiedSearchSection.CONVERSATIONS -> R.string.drawer_search_section_conversations
                UnifiedSearchSection.MESSAGES -> R.string.drawer_search_section_messages
            }
            binding.tvHeaderTitle.text = binding.root.context.getString(titleRes, item.count)
        }
    }

    private class RowViewHolder(
        private val binding: ItemDrawerSearchRowBinding,
        private val onContactClick: (UnifiedSearchListItem.Contact) -> Unit,
        private val onConversationClick: (UnifiedSearchListItem.Conversation) -> Unit,
        private val onMessageClick: (UnifiedSearchListItem.Message) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var current: UnifiedSearchListItem? = null

        init {
            binding.root.setOnClickListener {
                when (val item = current) {
                    is UnifiedSearchListItem.Contact -> onContactClick(item)
                    is UnifiedSearchListItem.Conversation -> onConversationClick(item)
                    is UnifiedSearchListItem.Message -> onMessageClick(item)
                    else -> Unit
                }
            }
        }

        fun bind(item: UnifiedSearchListItem, isLast: Boolean) {
            current = item
            with(binding) {
                viewDivider.isVisible = !isLast
                when (item) {
                    is UnifiedSearchListItem.Contact -> bindRow(
                        title = item.name,
                        subtitle = item.number,
                        timeText = "",
                        photoUri = item.photoUri,
                        avatarLetter = item.avatarLetter,
                        avatarColorRes = item.avatarColorRes
                    )
                    is UnifiedSearchListItem.Conversation -> bindRow(
                        title = item.title,
                        subtitle = item.snippet.ifBlank { item.address },
                        timeText = item.timeText,
                        photoUri = item.photoUri,
                        avatarLetter = item.avatarLetter,
                        avatarColorRes = item.avatarColorRes
                    )
                    is UnifiedSearchListItem.Message -> bindRow(
                        title = item.address.ifBlank { item.body },
                        subtitle = item.body,
                        timeText = item.timeText,
                        photoUri = null,
                        avatarLetter = item.avatarLetter,
                        avatarColorRes = item.avatarColorRes
                    )
                    is UnifiedSearchListItem.Header -> Unit
                }
            }
        }

        private fun bindRow(
            title: String,
            subtitle: String,
            timeText: String,
            photoUri: String?,
            avatarLetter: String,
            avatarColorRes: Int
        ) {
            with(binding) {
                tvTitle.text = title
                tvSubtitle.text = subtitle
                tvTime.text = timeText
                tvTime.isVisible = timeText.isNotBlank()
                tvAvatarLetter.text = avatarLetter
                tvAvatarLetter.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(ContextCompat.getColor(root.context, avatarColorRes))
                }
                if (photoUri.isNullOrBlank()) {
                    ivAvatar.isVisible = false
                    tvAvatarLetter.isVisible = true
                } else {
                    ivAvatar.isVisible = true
                    ivAvatar.load(photoUri) {
                        transformations(CircleCropTransformation())
                        listener(
                            onError = { _, _ ->
                                ivAvatar.isVisible = false
                                tvAvatarLetter.isVisible = true
                            },
                            onSuccess = { _, _ ->
                                tvAvatarLetter.isVisible = false
                            }
                        )
                    }
                }
            }
        }
    }

    private companion object {
        const val VIEW_HEADER = 1
        const val VIEW_ROW = 2

        val DiffCallback = object : DiffUtil.ItemCallback<UnifiedSearchListItem>() {
            override fun areItemsTheSame(
                oldItem: UnifiedSearchListItem,
                newItem: UnifiedSearchListItem
            ): Boolean = oldItem.stableId == newItem.stableId

            override fun areContentsTheSame(
                oldItem: UnifiedSearchListItem,
                newItem: UnifiedSearchListItem
            ): Boolean = oldItem == newItem
        }
    }
}

package com.jaydippatel.liveweather.smsModule.presentation.inbox

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.transition.ChangeBounds
import androidx.transition.TransitionManager
import coil.load
import coil.transform.CircleCropTransformation
import com.jaydippatel.common.extension.popVisible
import com.jaydippatel.liveweather.databinding.ItemSmsConversationBinding

class SmsConversationAdapter(
    private val onItemClick: (SmsConversationUiModel) -> Unit,
    private val onItemLongClick: (View, SmsConversationUiModel) -> Unit
) : ListAdapter<SmsConversationUiModel, SmsConversationAdapter.ConversationViewHolder>(DiffCallback) {

    private var isSelectionMode: Boolean = false
    private var selectedIds: Set<String> = emptySet()

    init {
        setHasStableIds(true)
    }

    fun updateSelection(isSelectionMode: Boolean, selectedIds: Set<String>) {
        if (this.isSelectionMode == isSelectionMode && this.selectedIds == selectedIds) return
        this.isSelectionMode = isSelectionMode
        this.selectedIds = selectedIds
        if (itemCount > 0) {
            notifyItemRangeChanged(0, itemCount, PAYLOAD_SELECTION)
        }
    }

    override fun getItemId(position: Int): Long = getItem(position).id.hashCode().toLong()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ConversationViewHolder {
        val binding = ItemSmsConversationBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ConversationViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ConversationViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onBindViewHolder(
        holder: ConversationViewHolder,
        position: Int,
        payloads: MutableList<Any>
    ) {
        if (payloads.contains(PAYLOAD_SELECTION)) {
            holder.bindSelection(getItem(position))
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    inner class ConversationViewHolder(
        private val binding: ItemSmsConversationBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private var currentItem: SmsConversationUiModel? = null

        init {
            binding.root.setOnClickListener {
                currentItem?.let(onItemClick)
            }
            binding.root.setOnLongClickListener { view ->
                currentItem?.let { item -> onItemLongClick(view, item) }
                true
            }
        }

        fun bind(item: SmsConversationUiModel) {
            currentItem = item
            with(binding) {
                tvTitle.text = item.title
                tvTitle.setTextAppearance(
                    if (item.isUnread) {
                        com.jaydippatel.liveweather.R.style.MediumDarkMediumX
                    } else {
                        com.jaydippatel.liveweather.R.style.RegularDarkMediumX
                    }
                )
                if (item.hasDraft) {
                    val prefix = root.context.getString(com.jaydippatel.liveweather.R.string.sms_inbox_draft_prefix)
                    val full = android.text.SpannableStringBuilder()
                        .append(prefix)
                        .append(" ")
                        .append(item.snippet)
                    full.setSpan(
                        android.text.style.ForegroundColorSpan(
                            ContextCompat.getColor(root.context, com.jaydippatel.liveweather.R.color.sms_red)
                        ),
                        0,
                        prefix.length,
                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                    tvSnippet.text = full
                } else {
                    tvSnippet.text = item.snippet
                }
                tvTimestamp.text = item.formattedTime
                val secondaryTextColor = ContextCompat.getColor(
                    root.context,
                    if (item.isUnread) {
                        com.jaydippatel.liveweather.R.color.sms_snippet_unread
                    } else {
                        com.jaydippatel.liveweather.R.color.sms_snippet_read
                    }
                )
                tvSnippet.setTextColor(secondaryTextColor)
                tvTimestamp.setTextColor(secondaryTextColor)

                val accentColor = ContextCompat.getColor(root.context, item.avatarColorRes)
                val avatarBgColor = if (item.useColoredAvatar) {
                    accentColor
                } else {
                    ContextCompat.getColor(root.context, com.jaydippatel.liveweather.R.color.gray_3)
                }
                layoutAvatar.backgroundTintList = ColorStateList.valueOf(avatarBgColor)

                if (!item.avatarUri.isNullOrBlank()) {
                    ivAvatarPhoto.isVisible = true
                    ivAvatarFallback.isVisible = false
                    ivAvatarPhoto.load(item.avatarUri) {
                        crossfade(true)
                        transformations(CircleCropTransformation())
                    }
                } else {
                    ivAvatarPhoto.isVisible = false
                    ivAvatarFallback.isVisible = true
                }

                viewUnreadDot.isVisible = item.isUnread
                viewUnreadDot.backgroundTintList = ColorStateList.valueOf(accentColor)
                ivPinned.isVisible = item.isPinned
                bindSelection(item)
            }
        }

        fun bindSelection(item: SmsConversationUiModel) {
            currentItem = item
            val selected = item.id in selectedIds
            with(binding) {
                if (ivSelectCheck.isVisible != isSelectionMode) {
                    TransitionManager.beginDelayedTransition(
                        root as ViewGroup,
                        ChangeBounds().apply {
                            duration = 120L
                            interpolator = DecelerateInterpolator()
                        }
                    )
                    ivSelectCheck.isVisible = isSelectionMode
                    ivSelectCheck.isVisible = isSelectionMode
                }
                ivSelectCheck.setImageResource(
                    if (selected) {
                        com.jaydippatel.liveweather.R.drawable.ic_sms_check_selected
                    } else {
                        com.jaydippatel.liveweather.R.drawable.ic_sms_radio_unselected
                    }
                )
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<SmsConversationUiModel>() {
        override fun areItemsTheSame(
            oldItem: SmsConversationUiModel,
            newItem: SmsConversationUiModel
        ): Boolean = oldItem.id == newItem.id

        override fun areContentsTheSame(
            oldItem: SmsConversationUiModel,
            newItem: SmsConversationUiModel
        ): Boolean = oldItem == newItem
    }

    private companion object {
        const val PAYLOAD_SELECTION = "payload_selection"
    }
}

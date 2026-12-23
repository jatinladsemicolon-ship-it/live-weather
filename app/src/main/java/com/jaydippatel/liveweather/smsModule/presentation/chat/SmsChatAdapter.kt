package com.jaydippatel.liveweather.smsModule.presentation.chat

import android.graphics.Color
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.BackgroundColorSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemSmsDateHeaderBinding
import com.jaydippatel.liveweather.databinding.ItemSmsMessageIncomingBinding
import com.jaydippatel.liveweather.databinding.ItemSmsMessageOutgoingBinding
import com.jaydippatel.liveweather.smsModule.domain.model.MessageStatus

class SmsChatAdapter(
    private val onRetryClick: (SmsChatItem.MessageItem) -> Unit,
    private val onScheduledStatusClick: (SmsChatItem.MessageItem) -> Unit,
    private val onMessageClick: (SmsChatItem.MessageItem) -> Unit,
    private val onMessageLongClick: (View, SmsChatItem.MessageItem) -> Unit,
    private val onCopyOtpClick: (String) -> Unit,
    private val onDeleteOtpClick: (SmsChatItem.MessageItem) -> Unit,
    private val onContactCall: (SmsSharedContact) -> Unit,
    private val onContactMessage: (SmsSharedContact) -> Unit,
    private val onContactSave: (SmsSharedContact) -> Unit
) : ListAdapter<SmsChatItem, RecyclerView.ViewHolder>(DiffCallback) {

    private var searchQuery: String = ""
    private var isSelectionMode: Boolean = false
    private var selectedIds: Set<String> = emptySet()

    fun setSearchQuery(query: String) {
        if (searchQuery == query) return
        searchQuery = query
        if (itemCount > 0) {
            notifyItemRangeChanged(0, itemCount)
        }
    }

    fun updateSelection(selectionMode: Boolean, ids: Set<String>) {
        if (isSelectionMode == selectionMode && selectedIds == ids) return
        isSelectionMode = selectionMode
        selectedIds = ids
        if (itemCount > 0) {
            notifyItemRangeChanged(0, itemCount)
        }
    }

    override fun getItemViewType(position: Int): Int = when (val item = getItem(position)) {
        is SmsChatItem.DateHeader -> VIEW_TYPE_DATE_HEADER
        is SmsChatItem.MessageItem -> if (item.isIncoming) VIEW_TYPE_INCOMING else VIEW_TYPE_OUTGOING
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_TYPE_DATE_HEADER -> DateHeaderViewHolder(
                ItemSmsDateHeaderBinding.inflate(inflater, parent, false)
            )
            VIEW_TYPE_INCOMING -> IncomingViewHolder(
                ItemSmsMessageIncomingBinding.inflate(inflater, parent, false)
            )
            VIEW_TYPE_OUTGOING -> OutgoingViewHolder(
                ItemSmsMessageOutgoingBinding.inflate(inflater, parent, false)
            )
            else -> throw IllegalArgumentException("Unknown viewType: $viewType")
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is SmsChatItem.DateHeader -> (holder as DateHeaderViewHolder).bind(item)
            is SmsChatItem.MessageItem -> if (item.isIncoming) {
                (holder as IncomingViewHolder).bind(item)
            } else {
                (holder as OutgoingViewHolder).bind(item)
            }
        }
    }

    inner class DateHeaderViewHolder(
        private val binding: ItemSmsDateHeaderBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: SmsChatItem.DateHeader) {
            with(binding) {
                tvDateHeader.text = item.dateLabel
            }
        }
    }

    inner class IncomingViewHolder(
        private val binding: ItemSmsMessageIncomingBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: SmsChatItem.MessageItem) {
            with(binding) {
                val isSelected = isSelectionMode && item.id in selectedIds
                root.setBackgroundResource(
                    if (isSelected) R.drawable.bg_sms_message_selected else 0
                )
                bindContactOrText(
                    bodyView = tvMessageBody,
                    cardsContainer = layoutContactCards,
                    item = item
                )
                tvMessageBody.linksClickable = !isSelectionMode
                ivStar.isVisible = item.isStarred
                val otpCode = item.otpCode
                cardOtp.isVisible = otpCode != null
                if (otpCode != null) {
                    tvOtpCode.text = otpCode
                    btnCopyOtp.setOnClickListener {
                        if (isSelectionMode) {
                            onMessageClick(item)
                        } else {
                            onCopyOtpClick(otpCode)
                        }
                    }
                    btnDeleteOtp.setOnClickListener {
                        if (isSelectionMode) {
                            onMessageClick(item)
                        } else {
                            onDeleteOtpClick(item)
                        }
                    }
                } else {
                    btnCopyOtp.setOnClickListener(null)
                    btnDeleteOtp.setOnClickListener(null)
                }
                tvTimestamp.isVisible = item.showTimestamp
                tvTimestamp.text = item.formattedTime
                val onTap = View.OnClickListener {
                    if (isSelectionMode) onMessageClick(item)
                }
                val onLongTap = View.OnLongClickListener {
                    onMessageLongClick(it, item)
                    true
                }
                root.setOnClickListener(onTap)
                root.setOnLongClickListener(onLongTap)
                tvMessageBody.setOnClickListener(onTap)
                tvMessageBody.setOnLongClickListener(onLongTap)
                cardOtp.setOnClickListener(onTap)
                cardOtp.setOnLongClickListener(onLongTap)
                layoutContactCards.setOnClickListener(onTap)
                layoutContactCards.setOnLongClickListener(onLongTap)
            }
        }
    }

    inner class OutgoingViewHolder(
        private val binding: ItemSmsMessageOutgoingBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: SmsChatItem.MessageItem) {
            with(binding) {
                val isSelected = isSelectionMode && item.id in selectedIds
                root.setBackgroundResource(
                    if (isSelected) R.drawable.bg_sms_message_selected else 0
                )
                bindContactOrText(
                    bodyView = tvMessageBody,
                    cardsContainer = layoutContactCards,
                    item = item
                )
                tvMessageBody.linksClickable = !isSelectionMode
                ivStar.isVisible = item.isStarred
                tvTimestamp.isVisible = item.showTimestamp
                tvTimestamp.text = item.formattedTime

                if (item.isScheduled) {
                    layoutStatus.isVisible = true
                    ivStatusIcon.isVisible = true
                    ivStatusIcon.imageTintList = android.content.res.ColorStateList.valueOf(
                        ContextCompat.getColor(root.context, R.color.sms_primary)
                    )
                    tvStatus.text = root.context.getString(
                        R.string.sms_chat_status_scheduled_fmt,
                        item.scheduledTimeLabel.orEmpty()
                    )
                    tvStatus.setTextColor(ContextCompat.getColor(root.context, R.color.sms_primary))
                    layoutStatus.setOnClickListener {
                        if (isSelectionMode) onMessageClick(item) else onScheduledStatusClick(item)
                    }
                } else {
                    when (item.status) {
                        MessageStatus.QUEUED -> {
                            layoutStatus.isVisible = true
                            ivStatusIcon.isVisible = false
                            tvStatus.setText(R.string.sms_chat_status_queued)
                            tvStatus.setTextColor(ContextCompat.getColor(root.context, R.color.gray_1))
                            layoutStatus.setOnClickListener(null)
                        }
                        MessageStatus.SENDING -> {
                            layoutStatus.isVisible = true
                            ivStatusIcon.isVisible = false
                            tvStatus.setText(R.string.sms_chat_status_sending)
                            tvStatus.setTextColor(ContextCompat.getColor(root.context, R.color.gray_1))
                            layoutStatus.setOnClickListener(null)
                        }
                        MessageStatus.FAILED -> {
                            layoutStatus.isVisible = true
                            ivStatusIcon.isVisible = true
                            ivStatusIcon.imageTintList = android.content.res.ColorStateList.valueOf(
                                ContextCompat.getColor(root.context, R.color.sms_red)
                            )
                            tvStatus.setText(R.string.sms_chat_status_failed)
                            tvStatus.setTextColor(ContextCompat.getColor(root.context, R.color.city_remove))
                            layoutStatus.setOnClickListener {
                                if (isSelectionMode) onMessageClick(item) else onRetryClick(item)
                            }
                        }
                        MessageStatus.SENT,
                        MessageStatus.DELIVERED,
                        MessageStatus.READ -> {
                            layoutStatus.isVisible = false
                            layoutStatus.setOnClickListener(null)
                        }
                    }
                }

                val onTap = View.OnClickListener {
                    if (isSelectionMode) onMessageClick(item)
                }
                val onLongTap = View.OnLongClickListener {
                    onMessageLongClick(it, item)
                    true
                }
                root.setOnClickListener(onTap)
                root.setOnLongClickListener(onLongTap)
                tvMessageBody.setOnClickListener(onTap)
                tvMessageBody.setOnLongClickListener(onLongTap)
                layoutContactCards.setOnClickListener(onTap)
                layoutContactCards.setOnLongClickListener(onLongTap)
            }
        }
    }

    private fun bindContactOrText(
        bodyView: android.widget.TextView,
        cardsContainer: android.widget.LinearLayout,
        item: SmsChatItem.MessageItem
    ) {
        SmsContactCardBinder.bind(
            bodyView = bodyView,
            cardsContainer = cardsContainer,
            body = item.body,
            isIncoming = item.isIncoming,
            highlight = ::highlightSearchQuery,
            selectionMode = isSelectionMode,
            onMessageTap = { onMessageClick(item) },
            onMessageLongTap = { onMessageLongClick(bodyView, item) },
            onCall = onContactCall,
            onMessage = onContactMessage,
            onSave = onContactSave
        )
    }

    private fun highlightSearchQuery(text: String): CharSequence {
        if (searchQuery.isEmpty()) return text
        val startPos = text.indexOf(searchQuery, ignoreCase = true)
        if (startPos == -1) return text

        val spannable = SpannableStringBuilder(text)
        var currentPos = startPos
        while (currentPos != -1) {
            val endPos = currentPos + searchQuery.length
            spannable.setSpan(
                BackgroundColorSpan(Color.YELLOW),
                currentPos,
                endPos,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            currentPos = text.indexOf(searchQuery, endPos, ignoreCase = true)
        }
        return spannable
    }

    private object DiffCallback : DiffUtil.ItemCallback<SmsChatItem>() {
        override fun areItemsTheSame(oldItem: SmsChatItem, newItem: SmsChatItem): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: SmsChatItem, newItem: SmsChatItem): Boolean =
            oldItem == newItem
    }

    private companion object {
        const val VIEW_TYPE_DATE_HEADER = 0
        const val VIEW_TYPE_INCOMING = 1
        const val VIEW_TYPE_OUTGOING = 2
    }
}

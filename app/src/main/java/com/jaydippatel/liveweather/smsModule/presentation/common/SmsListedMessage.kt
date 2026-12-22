package com.jaydippatel.liveweather.smsModule.presentation.common

import android.content.res.ColorStateList
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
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
import com.jaydippatel.liveweather.databinding.ItemSmsListedMessageBinding
import com.jaydippatel.liveweather.smsModule.domain.model.Message
import com.jaydippatel.liveweather.smsModule.domain.model.Participant
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class SmsListedMessageUiModel(
    val id: String,
    val conversationId: String,
    val title: String,
    val recipientAddress: String,
    val body: String,
    val formattedTime: String,
    val avatarColorRes: Int,
    val avatarUri: String? = null
)

object SmsListedMessageMapper {

    private val avatarColors = intArrayOf(
        R.color.sms_avatar_purple,
        R.color.sms_avatar_pink,
        R.color.sms_avatar_blue,
        R.color.sms_avatar_orange,
        R.color.sms_avatar_red,
        R.color.sms_avatar_cyan
    )

    fun map(message: Message, participant: Participant?, nowMillis: Long): SmsListedMessageUiModel {
        val address = if (message.isIncoming) message.senderId else message.recipientAddress
        val title = participant?.displayName?.takeIf { it.isNotBlank() } ?: address
        val colorKey = message.conversationId.ifBlank { title }
        return SmsListedMessageUiModel(
            id = message.id,
            conversationId = message.conversationId,
            title = title.ifBlank { address },
            recipientAddress = address,
            body = message.body,
            formattedTime = formatTimestamp(message.createdAtMillis, nowMillis),
            avatarColorRes = avatarColors[abs(colorKey.hashCode()) % avatarColors.size],
            avatarUri = participant?.avatarUri
        )
    }

    private fun formatTimestamp(timestampMillis: Long, nowMillis: Long): String {
        if (timestampMillis <= 0L) return ""
        val targetCal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val isSameDay = targetCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
            targetCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)
        if (isSameDay) {
            return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(timestampMillis))
        }
        val sevenDaysMillis = 7L * 24L * 60L * 60L * 1000L
        if (nowMillis - timestampMillis in 1 until sevenDaysMillis) {
            return SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(timestampMillis))
        }
        return SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(timestampMillis))
    }
}

class SmsListedMessageAdapter(
    private val showStar: Boolean,
    private val onItemClick: (SmsListedMessageUiModel) -> Unit,
    private val onStarClick: (SmsListedMessageUiModel) -> Unit = {}
) : ListAdapter<SmsListedMessageUiModel, SmsListedMessageAdapter.Holder>(Diff) {

    private var highlightQuery: String = ""

    fun updateHighlightQuery(query: String) {
        val normalized = query.trim()
        if (highlightQuery == normalized) return
        highlightQuery = normalized
        if (itemCount > 0) {
            notifyItemRangeChanged(0, itemCount, PAYLOAD_HIGHLIGHT)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemSmsListedMessageBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return Holder(binding, showStar, onItemClick, onStarClick)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(getItem(position), highlightQuery)
    }

    override fun onBindViewHolder(holder: Holder, position: Int, payloads: MutableList<Any>) {
        if (payloads.contains(PAYLOAD_HIGHLIGHT)) {
            holder.bindText(getItem(position), highlightQuery)
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    class Holder(
        private val binding: ItemSmsListedMessageBinding,
        showStar: Boolean,
        onItemClick: (SmsListedMessageUiModel) -> Unit,
        onStarClick: (SmsListedMessageUiModel) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var current: SmsListedMessageUiModel? = null

        init {
            binding.btnStar.isVisible = showStar
            binding.root.setOnClickListener { current?.let(onItemClick) }
            binding.btnStar.setOnClickListener { current?.let(onStarClick) }
        }

        fun bind(item: SmsListedMessageUiModel, highlightQuery: String) {
            current = item
            with(binding) {
                bindText(item, highlightQuery)
                tvTime.text = item.formattedTime
                layoutAvatar.backgroundTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(root.context, item.avatarColorRes)
                )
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
            }
        }

        fun bindText(item: SmsListedMessageUiModel, highlightQuery: String) {
            current = item
            with(binding) {
                val highlightBg = ContextCompat.getColor(root.context, R.color.sms_primary_light)
                val highlightFg = ContextCompat.getColor(root.context, R.color.sms_primary)
                tvTitle.text = highlightMatches(item.title, highlightQuery, highlightBg, highlightFg)
                tvBody.text = highlightMatches(item.body, highlightQuery, highlightBg, highlightFg)
            }
        }

        private fun highlightMatches(
            text: String,
            query: String,
            backgroundColor: Int,
            foregroundColor: Int
        ): CharSequence {
            if (query.isEmpty() || text.isEmpty()) return text
            var startPos = text.indexOf(query, ignoreCase = true)
            if (startPos == -1) return text

            val spannable = SpannableStringBuilder(text)
            while (startPos != -1 && startPos < text.length) {
                val endPos = (startPos + query.length).coerceAtMost(text.length)
                if (endPos <= startPos) break
                spannable.setSpan(
                    BackgroundColorSpan(backgroundColor),
                    startPos,
                    endPos,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                spannable.setSpan(
                    ForegroundColorSpan(foregroundColor),
                    startPos,
                    endPos,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
                startPos = text.indexOf(query, endPos, ignoreCase = true)
            }
            return spannable
        }
    }

    private object Diff : DiffUtil.ItemCallback<SmsListedMessageUiModel>() {
        override fun areItemsTheSame(
            oldItem: SmsListedMessageUiModel,
            newItem: SmsListedMessageUiModel
        ): Boolean = oldItem.id == newItem.id

        override fun areContentsTheSame(
            oldItem: SmsListedMessageUiModel,
            newItem: SmsListedMessageUiModel
        ): Boolean = oldItem == newItem
    }

    private companion object {
        const val PAYLOAD_HIGHLIGHT = "payload_highlight"
    }
}

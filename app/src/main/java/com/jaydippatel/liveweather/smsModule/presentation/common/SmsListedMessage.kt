package com.jaydippatel.liveweather.smsModule.presentation.common

import android.content.res.ColorStateList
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

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemSmsListedMessageBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return Holder(binding, showStar, onItemClick, onStarClick)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(getItem(position))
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

        fun bind(item: SmsListedMessageUiModel) {
            current = item
            with(binding) {
                tvTitle.text = item.title
                tvBody.text = item.body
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
}

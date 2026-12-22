package com.jaydippatel.liveweather.presentation.tabs

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.dispose
import coil.load
import coil.transform.CircleCropTransformation
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.presentation.dialer.RecentListItem
import com.jaydippatel.liveweather.databinding.ItemDialerHomeRecentBinding

class DialerHomeRecentAdapter(
    private val onRowClick: (RecentListItem.Call) -> Unit,
    private val onCallClick: (RecentListItem.Call) -> Unit
) : ListAdapter<RecentListItem.Call, DialerHomeRecentAdapter.RecentViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecentViewHolder {
        val binding = ItemDialerHomeRecentBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return RecentViewHolder(binding, onRowClick, onCallClick)
    }

    override fun onBindViewHolder(holder: RecentViewHolder, position: Int) {
        holder.bind(getItem(position), position == itemCount - 1)
    }

    class RecentViewHolder(
        private val binding: ItemDialerHomeRecentBinding,
        private val onRowClick: (RecentListItem.Call) -> Unit,
        private val onCallClick: (RecentListItem.Call) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var current: RecentListItem.Call? = null

        init {
            binding.root.setOnClickListener { current?.let(onRowClick) }
            binding.btnPlaceCall.setOnClickListener { current?.let(onCallClick) }
        }

        fun bind(item: RecentListItem.Call, isLast: Boolean) {
            current = item
            with(binding) {
                tvCallTitle.text = if (item.callCount > 1) {
                    root.context.getString(
                        R.string.contact_search_recent_title_count,
                        item.title,
                        item.callCount
                    )
                } else {
                    item.title
                }
                ivCallDirection.setImageResource(item.directionIconRes)
                val context = root.context
                val subtitle = if (item.detailPrefixRes != null) {
                    context.getString(
                        R.string.contact_recent_detail,
                        context.getString(item.detailPrefixRes),
                        item.timeText
                    )
                } else {
                    item.timeText
                }
                tvCallSubtitle.text = subtitle
                tvCallSubtitle.setTextColor(ContextCompat.getColor(context, item.subtitleColorRes))
                viewDivider.isVisible = !isLast

                tvAvatarLetter.text = item.avatarLetter
                tvAvatarLetter.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(ContextCompat.getColor(context, item.avatarColorRes))
                }
                ivAvatar.dispose()
                ivAvatar.setImageDrawable(null)
                val photo = item.photoUri
                if (photo.isNullOrBlank()) {
                    ivAvatar.isVisible = false
                    tvAvatarLetter.isVisible = true
                } else {
                    tvAvatarLetter.isVisible = true
                    ivAvatar.isVisible = true
                    ivAvatar.load(photo) {
                        transformations(CircleCropTransformation())
                        listener(
                            onError = { _, _ ->
                                if (current?.id == item.id) {
                                    ivAvatar.isVisible = false
                                    tvAvatarLetter.isVisible = true
                                }
                            },
                            onSuccess = { _, _ ->
                                if (current?.id == item.id) {
                                    tvAvatarLetter.isVisible = false
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    private companion object {
        val DiffCallback = object : DiffUtil.ItemCallback<RecentListItem.Call>() {
            override fun areItemsTheSame(
                oldItem: RecentListItem.Call,
                newItem: RecentListItem.Call
            ): Boolean = oldItem.id == newItem.id

            override fun areContentsTheSame(
                oldItem: RecentListItem.Call,
                newItem: RecentListItem.Call
            ): Boolean = oldItem == newItem
        }
    }
}

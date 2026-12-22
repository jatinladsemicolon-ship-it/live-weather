package com.jaydippatel.liveweather.contactModule.presentation.search

import android.graphics.drawable.GradientDrawable
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.dispose
import coil.load
import coil.transform.CircleCropTransformation
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.presentation.dialer.RecentCardEdge
import com.jaydippatel.liveweather.databinding.ItemDialerSearchContactBinding
import com.jaydippatel.liveweather.databinding.ItemDialerSearchHeaderBinding
import com.jaydippatel.liveweather.databinding.ItemDialerSearchRecentBinding

class DialerSearchAdapter(
    private val onHeaderToggle: (DialerSearchSection) -> Unit,
    private val onContactClick: (DialerSearchItem.ContactItem) -> Unit,
    private val onRecentClick: (DialerSearchItem.RecentItem) -> Unit
) : ListAdapter<DialerSearchItem, RecyclerView.ViewHolder>(DiffCallback) {

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is DialerSearchItem.Header -> VIEW_HEADER
        is DialerSearchItem.ContactItem -> VIEW_CONTACT
        is DialerSearchItem.RecentItem -> VIEW_RECENT
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            VIEW_HEADER -> HeaderHolder(
                ItemDialerSearchHeaderBinding.inflate(inflater, parent, false),
                onHeaderToggle
            )
            VIEW_CONTACT -> ContactHolder(
                ItemDialerSearchContactBinding.inflate(inflater, parent, false),
                onContactClick
            )
            else -> RecentHolder(
                ItemDialerSearchRecentBinding.inflate(inflater, parent, false),
                onRecentClick
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is DialerSearchItem.Header -> (holder as HeaderHolder).bind(item)
            is DialerSearchItem.ContactItem -> (holder as ContactHolder).bind(item)
            is DialerSearchItem.RecentItem -> (holder as RecentHolder).bind(item)
        }
    }

    private class HeaderHolder(
        private val binding: ItemDialerSearchHeaderBinding,
        private val onHeaderToggle: (DialerSearchSection) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var current: DialerSearchItem.Header? = null

        init {
            binding.root.setOnClickListener {
                current?.let { onHeaderToggle(it.section) }
            }
        }

        fun bind(item: DialerSearchItem.Header) {
            current = item
            with(binding) {
                val labelRes = if (item.section == DialerSearchSection.CONTACTS) {
                    R.string.contact_search_section_contacts
                } else {
                    R.string.contact_search_section_recents
                }
                tvHeaderTitle.text = root.context.getString(labelRes, item.count)
                ivHeaderChevron.rotation = if (item.isExpanded) 90f else 0f
            }
        }
    }

    private class ContactHolder(
        private val binding: ItemDialerSearchContactBinding,
        private val onContactClick: (DialerSearchItem.ContactItem) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var current: DialerSearchItem.ContactItem? = null

        init {
            binding.root.setOnClickListener {
                current?.let(onContactClick)
            }
        }

        fun bind(item: DialerSearchItem.ContactItem) {
            current = item
            with(binding) {
                applyCardEdge(root, viewDivider, item.cardEdge)
                val highlightBg = ContextCompat.getColor(root.context, R.color.sms_primary_light)
                val highlightFg = ContextCompat.getColor(root.context, R.color.sms_primary)
                tvName.text = highlightMatches(item.name, item.query, highlightBg, highlightFg)
                tvNumber.text = highlightMatches(item.number, item.query, highlightBg, highlightFg)
                bindAvatar(tvAvatarLetter, ivAvatar, item.avatarLetter, item.avatarColorRes, item.photoUri, isBlocked = false)
            }
        }
    }

    private class RecentHolder(
        private val binding: ItemDialerSearchRecentBinding,
        private val onRecentClick: (DialerSearchItem.RecentItem) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var current: DialerSearchItem.RecentItem? = null

        init {
            binding.root.setOnClickListener {
                current?.let(onRecentClick)
            }
        }

        fun bind(item: DialerSearchItem.RecentItem) {
            current = item
            with(binding) {
                val context = root.context
                applyCardEdge(root, viewDivider, item.cardEdge)
                val highlightBg = ContextCompat.getColor(context, R.color.sms_primary_light)
                val highlightFg = ContextCompat.getColor(context, R.color.sms_primary)
                val rawTitle = if (item.callCount > 1) {
                    context.getString(R.string.contact_search_recent_title_count, item.title, item.callCount)
                } else {
                    item.title
                }
                tvTitle.text = highlightMatches(rawTitle, item.query, highlightBg, highlightFg)
                val rawSubtitle = if (item.detailPrefixRes != null) {
                    context.getString(
                        R.string.contact_recent_detail,
                        context.getString(item.detailPrefixRes),
                        item.number
                    )
                } else {
                    item.number
                }
                tvSubtitle.text = highlightMatches(rawSubtitle, item.query, highlightBg, highlightFg)
                tvSubtitle.setTextColor(ContextCompat.getColor(context, item.subtitleColorRes))
                ivCallDirection.setImageResource(item.directionIconRes)
                tvTime.text = item.timeText
                bindAvatar(tvAvatarLetter, ivAvatar, item.avatarLetter, item.avatarColorRes, item.photoUri, item.isBlocked)
            }
        }
    }

    private companion object {
        const val VIEW_HEADER = 0
        const val VIEW_CONTACT = 1
        const val VIEW_RECENT = 2

        val DiffCallback = object : DiffUtil.ItemCallback<DialerSearchItem>() {
            override fun areItemsTheSame(oldItem: DialerSearchItem, newItem: DialerSearchItem): Boolean =
                oldItem.stableId == newItem.stableId

            override fun areContentsTheSame(oldItem: DialerSearchItem, newItem: DialerSearchItem): Boolean =
                oldItem == newItem
        }

        fun applyCardEdge(root: View, divider: View, edge: RecentCardEdge) {
            root.setBackgroundResource(
                when (edge) {
                    RecentCardEdge.SINGLE -> R.drawable.bg_contact_recent_single
                    RecentCardEdge.TOP -> R.drawable.bg_contact_recent_top
                    RecentCardEdge.MIDDLE -> R.drawable.bg_contact_recent_middle
                    RecentCardEdge.BOTTOM -> R.drawable.bg_contact_recent_bottom
                }
            )
            val showDivider = edge == RecentCardEdge.TOP || edge == RecentCardEdge.MIDDLE
            divider.isVisible = showDivider
            val bottomMargin = if (showDivider) {
                0
            } else {
                (8 * root.resources.displayMetrics.density).toInt()
            }
            (root.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                if (lp.bottomMargin != bottomMargin) {
                    lp.bottomMargin = bottomMargin
                    root.layoutParams = lp
                }
            }
        }

        fun bindAvatar(
            letterView: TextView,
            imageView: ImageView,
            letter: String,
            colorRes: Int,
            photoUri: String?,
            isBlocked: Boolean
        ) {
            imageView.dispose()
            letterView.text = letter
            letterView.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(ContextCompat.getColor(letterView.context, colorRes))
            }
            when {
                isBlocked -> {
                    imageView.tag = null
                    letterView.isVisible = false
                    imageView.isVisible = true
                    imageView.setImageResource(R.drawable.ic_blocked_contact)
                }
                photoUri.isNullOrBlank() -> {
                    imageView.tag = null
                    imageView.setImageDrawable(null)
                    imageView.isVisible = false
                    letterView.isVisible = true
                }
                else -> {
                    val requestKey = photoUri
                    imageView.tag = requestKey
                    imageView.setImageDrawable(null)
                    imageView.isVisible = true
                    letterView.isVisible = true
                    imageView.load(photoUri) {
                        crossfade(true)
                        transformations(CircleCropTransformation())
                        listener(
                            onError = { _, _ ->
                                if (imageView.tag == requestKey) {
                                    imageView.isVisible = false
                                    letterView.isVisible = true
                                }
                            },
                            onCancel = {
                                if (imageView.tag == requestKey) {
                                    imageView.isVisible = false
                                    letterView.isVisible = true
                                }
                            },
                            onSuccess = { _, _ ->
                                if (imageView.tag == requestKey) {
                                    letterView.isVisible = false
                                }
                            }
                        )
                    }
                }
            }
        }

        fun highlightMatches(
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
}

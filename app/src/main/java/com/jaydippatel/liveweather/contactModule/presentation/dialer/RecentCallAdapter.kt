package com.jaydippatel.liveweather.contactModule.presentation.dialer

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
import com.jaydippatel.liveweather.databinding.ItemRecentCallBinding
import com.jaydippatel.liveweather.databinding.ItemRecentHeaderBinding

class RecentCallAdapter(
    private val onPlaceCall: (RecentListItem.Call) -> Unit,
    private val onOpenHistory: (RecentListItem.Call) -> Unit,
    private val onOpenProfile: (RecentListItem.Call) -> Unit,
    private val onOpenMessage: (RecentListItem.Call) -> Unit,
    private val onStartSelection: (RecentListItem.Call) -> Unit,
    private val onToggleSelection: (RecentListItem.Call) -> Unit
) : ListAdapter<RecentListItem, RecyclerView.ViewHolder>(DiffCallback) {

    private var expandedCallId: Long? = null
    private var selectedIds: Set<Long> = emptySet()
    private val selectionMode: Boolean
        get() = selectedIds.isNotEmpty()

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is RecentListItem.Header -> VIEW_HEADER
        is RecentListItem.Call -> VIEW_CALL
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_HEADER) {
            HeaderViewHolder(ItemRecentHeaderBinding.inflate(inflater, parent, false))
        } else {
            CallViewHolder(
                ItemRecentCallBinding.inflate(inflater, parent, false),
                onPlaceCall,
                onToggleRow = ::toggleExpanded,
                onOpenHistory = onOpenHistory,
                onOpenProfile = onOpenProfile,
                onOpenMessage = onOpenMessage,
                onStartSelection = onStartSelection,
                onToggleSelection = onToggleSelection,
                isSelectionMode = { selectionMode }
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is RecentListItem.Header -> (holder as HeaderViewHolder).bind(item)
            is RecentListItem.Call -> (holder as CallViewHolder).bind(
                item,
                item.id == expandedCallId && !selectionMode,
                selectionMode,
                item.groupedIds.all { it in selectedIds }
            )
        }
    }

    fun setSelection(ids: Set<Long>) {
        val previous = selectedIds
        val modeChanged = previous.isEmpty() != ids.isEmpty()
        selectedIds = ids
        if (ids.isNotEmpty()) expandedCallId = null
        if (modeChanged) {
            notifyItemRangeChanged(0, itemCount, PAYLOAD_SELECTION)
            return
        }
        currentList.forEachIndexed { index, item ->
            if (item is RecentListItem.Call && (item.id in previous) != (item.id in ids)) {
                notifyItemChanged(index, PAYLOAD_SELECTION)
            }
        }
    }

    override fun onBindViewHolder(
        holder: RecyclerView.ViewHolder,
        position: Int,
        payloads: MutableList<Any>
    ) {
        if (payloads.contains(PAYLOAD_SELECTION) && holder is CallViewHolder) {
            val item = getItem(position)
            if (item is RecentListItem.Call) {
                holder.bindSelection(selectionMode, item.groupedIds.all { it in selectedIds })
                return
            }
        }
        if (payloads.contains(PAYLOAD_EXPAND) && holder is CallViewHolder) {
            val item = getItem(position)
            if (item is RecentListItem.Call) {
                holder.bindExpanded(item.id == expandedCallId && !selectionMode)
                return
            }
        }
        super.onBindViewHolder(holder, position, payloads)
    }

    private fun toggleExpanded(call: RecentListItem.Call) {
        val previousId = expandedCallId
        expandedCallId = if (previousId == call.id) null else call.id
        notifyExpanded(previousId)
        if (expandedCallId != previousId) {
            notifyExpanded(expandedCallId)
        }
    }

    private fun notifyExpanded(callId: Long?) {
        if (callId == null) return
        val index = currentList.indexOfFirst { it is RecentListItem.Call && it.id == callId }
        if (index >= 0) {
            notifyItemChanged(index, PAYLOAD_EXPAND)
        }
    }

    private class HeaderViewHolder(
        private val binding: ItemRecentHeaderBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: RecentListItem.Header) {
            binding.tvRecentHeader.text = when (val label = item.label) {
                DayLabel.Today -> binding.root.context.getString(R.string.contact_section_today)
                DayLabel.Yesterday -> binding.root.context.getString(R.string.contact_section_yesterday)
                is DayLabel.Other -> label.text
            }
        }
    }

    private class CallViewHolder(
        private val binding: ItemRecentCallBinding,
        private val onPlaceCall: (RecentListItem.Call) -> Unit,
        private val onToggleRow: (RecentListItem.Call) -> Unit,
        private val onOpenHistory: (RecentListItem.Call) -> Unit,
        private val onOpenProfile: (RecentListItem.Call) -> Unit,
        private val onOpenMessage: (RecentListItem.Call) -> Unit,
        private val onStartSelection: (RecentListItem.Call) -> Unit,
        private val onToggleSelection: (RecentListItem.Call) -> Unit,
        private val isSelectionMode: () -> Boolean
    ) : RecyclerView.ViewHolder(binding.root) {

        private var current: RecentListItem.Call? = null

        init {
            binding.btnPlaceCall.setOnClickListener {
                current?.let(onPlaceCall)
            }
            binding.layoutCallContent.setOnClickListener {
                current?.let { call ->
                    if (isSelectionMode()) onToggleSelection(call) else onToggleRow(call)
                }
            }
            binding.layoutCallContent.setOnLongClickListener {
                current?.let(onStartSelection)
                true
            }
            binding.layoutAvatar.setOnClickListener {
                current?.let { call ->
                    if (isSelectionMode()) onToggleSelection(call) else onOpenProfile(call)
                }
            }
            binding.layoutAvatar.setOnLongClickListener {
                current?.let(onStartSelection)
                true
            }
            binding.actionHistory.setOnClickListener {
                current?.let(onOpenHistory)
            }
            binding.actionInfo.setOnClickListener {
                current?.let(onOpenProfile)
            }
            binding.actionMessage.setOnClickListener {
                current?.let(onOpenMessage)
            }
        }

        fun bindExpanded(expanded: Boolean) {
            binding.layoutCallActions.isVisible = expanded
        }

        fun bindSelection(selecting: Boolean, selected: Boolean) {
            with(binding) {
                btnPlaceCall.isVisible = !selecting
                ivSelection.isVisible = selecting
                if (selecting) {
                    layoutCallActions.isVisible = false
                    ivSelection.setImageResource(
                        if (selected) {
                            R.drawable.ic_sms_radio_selected
                        } else {
                            R.drawable.ic_sms_radio_unselected
                        }
                    )
                }
            }
        }

        fun bind(item: RecentListItem.Call, expanded: Boolean, selecting: Boolean, selected: Boolean) {
            current = item
            with(binding) {
                root.setBackgroundResource(
                    when (item.cardEdge) {
                        RecentCardEdge.SINGLE -> R.drawable.bg_contact_recent_single
                        RecentCardEdge.TOP -> R.drawable.bg_contact_recent_top
                        RecentCardEdge.MIDDLE -> R.drawable.bg_contact_recent_middle
                        RecentCardEdge.BOTTOM -> R.drawable.bg_contact_recent_bottom
                    }
                )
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
                layoutCallActions.isVisible = expanded && !selecting
                bindSelection(selecting, selected)
                val showDivider = item.cardEdge == RecentCardEdge.TOP ||
                    item.cardEdge == RecentCardEdge.MIDDLE
                viewCallDivider.isVisible = showDivider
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
                tvAvatarLetter.text = item.avatarLetter
                tvAvatarLetter.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(ContextCompat.getColor(context, item.avatarColorRes))
                }
                ivAvatar.dispose()
                ivAvatar.setImageDrawable(null)
                val photo = item.photoUri
                if (item.isBlocked) {
                    tvAvatarLetter.isVisible = false
                    ivAvatar.isVisible = true
                    ivAvatar.setImageResource(R.drawable.ic_blocked_contact)
                } else if (photo.isNullOrBlank()) {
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
        const val VIEW_HEADER = 0
        const val VIEW_CALL = 1
        const val PAYLOAD_EXPAND = "expand"
        const val PAYLOAD_SELECTION = "selection"

        val DiffCallback = object : DiffUtil.ItemCallback<RecentListItem>() {
            override fun areItemsTheSame(oldItem: RecentListItem, newItem: RecentListItem): Boolean =
                when {
                    oldItem is RecentListItem.Header && newItem is RecentListItem.Header ->
                        oldItem.key == newItem.key
                    oldItem is RecentListItem.Call && newItem is RecentListItem.Call ->
                        oldItem.id == newItem.id
                    else -> false
                }

            override fun areContentsTheSame(oldItem: RecentListItem, newItem: RecentListItem): Boolean =
                oldItem == newItem
        }
    }
}

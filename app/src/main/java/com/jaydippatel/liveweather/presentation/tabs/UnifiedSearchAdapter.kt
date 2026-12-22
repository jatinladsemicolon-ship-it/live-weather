package com.jaydippatel.liveweather.presentation.tabs

import android.graphics.drawable.GradientDrawable
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.dispose
import coil.load
import coil.transform.CircleCropTransformation
import com.jaydippatel.common.extension.applyExpanded
import com.jaydippatel.common.extension.fadeVisible
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemDrawerSearchRowBinding
import com.jaydippatel.liveweather.databinding.ItemDrawerSearchSectionBinding

class UnifiedSearchAdapter(
    private val onContactClick: (UnifiedSearchRow.Contact) -> Unit,
    private val onConversationClick: (UnifiedSearchRow.Conversation) -> Unit,
    private val onMessageClick: (UnifiedSearchRow.Message) -> Unit,
    private val onShowMoreClick: (UnifiedSearchSection) -> Unit,
    private val onToggleSection: (UnifiedSearchSection) -> Unit
) : ListAdapter<UnifiedSearchSectionItem, UnifiedSearchAdapter.SectionViewHolder>(DiffCallback) {

    private var highlightQuery: String = ""

    fun updateHighlightQuery(query: String) {
        val normalized = query.trim()
        if (highlightQuery == normalized) return
        highlightQuery = normalized
        if (itemCount > 0) {
            notifyItemRangeChanged(0, itemCount, PAYLOAD_HIGHLIGHT)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SectionViewHolder {
        return SectionViewHolder(
            binding = ItemDrawerSearchSectionBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            ),
            onContactClick = onContactClick,
            onConversationClick = onConversationClick,
            onMessageClick = onMessageClick,
            onShowMoreClick = onShowMoreClick,
            onToggleSection = onToggleSection
        )
    }

    override fun onBindViewHolder(holder: SectionViewHolder, position: Int) {
        holder.bind(getItem(position), highlightQuery)
    }

    override fun onBindViewHolder(holder: SectionViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.contains(PAYLOAD_HIGHLIGHT)) {
            holder.bindHighlights(getItem(position), highlightQuery)
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    class SectionViewHolder(
        private val binding: ItemDrawerSearchSectionBinding,
        private val onContactClick: (UnifiedSearchRow.Contact) -> Unit,
        private val onConversationClick: (UnifiedSearchRow.Conversation) -> Unit,
        private val onMessageClick: (UnifiedSearchRow.Message) -> Unit,
        private val onShowMoreClick: (UnifiedSearchSection) -> Unit,
        private val onToggleSection: (UnifiedSearchSection) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var section: UnifiedSearchSection? = null
        private var boundExpanded: Boolean? = null

        init {
            binding.layoutSectionHeader.tvShowMore.setOnClickListener {
                section?.let(onShowMoreClick)
            }
            binding.layoutSectionHeader.btnToggleSection.setOnClickListener {
                section?.let(onToggleSection)
            }
            binding.layoutSectionHeader.root.setOnClickListener {
                section?.let(onToggleSection)
            }
        }

        fun bind(item: UnifiedSearchSectionItem, highlightQuery: String) {
            section = item.section
            val header = binding.layoutSectionHeader
            val titleRes = when (item.section) {
                UnifiedSearchSection.CONTACTS -> R.string.drawer_search_section_contacts
                UnifiedSearchSection.CONVERSATIONS -> R.string.drawer_search_section_conversations
                UnifiedSearchSection.MESSAGES -> R.string.drawer_search_section_messages
            }
            header.tvHeaderTitle.text = binding.root.context.getString(titleRes, item.count)
            header.tvShowMore.fadeVisible(item.showMore && item.isExpanded)
            bindRows(item.rows, highlightQuery)
            val animate = boundExpanded != null && boundExpanded != item.isExpanded
            if (animate) {
                binding.layoutSectionBody.applyExpanded(
                    expanded = item.isExpanded,
                    chevron = header.btnToggleSection,
                    animate = true
                )
            } else {
                binding.layoutSectionBody.isVisible = item.isExpanded
                binding.layoutSectionBody.alpha = 1f
                binding.layoutSectionBody.updateLayoutParams {
                    height = ViewGroup.LayoutParams.WRAP_CONTENT
                }
                header.btnToggleSection.rotation = if (item.isExpanded) 0f else -90f
            }
            boundExpanded = item.isExpanded
        }

        fun bindHighlights(item: UnifiedSearchSectionItem, highlightQuery: String) {
            bindRowTexts(item.rows, highlightQuery)
        }

        private fun bindRows(rows: List<UnifiedSearchRow>, highlightQuery: String) {
            val body = binding.layoutSectionBody
            val inflater = LayoutInflater.from(body.context)
            while (body.childCount < rows.size) {
                body.addView(
                    ItemDrawerSearchRowBinding.inflate(inflater, body, false).root
                )
            }
            while (body.childCount > rows.size) {
                body.removeViewAt(body.childCount - 1)
            }
            rows.forEachIndexed { index, row ->
                val rowBinding = ItemDrawerSearchRowBinding.bind(body.getChildAt(index))
                bindRow(rowBinding, row, highlightQuery, isLast = index == rows.lastIndex)
            }
        }

        private fun bindRowTexts(rows: List<UnifiedSearchRow>, highlightQuery: String) {
            val body = binding.layoutSectionBody
            rows.forEachIndexed { index, row ->
                if (index >= body.childCount) return@forEachIndexed
                val rowBinding = ItemDrawerSearchRowBinding.bind(body.getChildAt(index))
                bindRowText(rowBinding, row, highlightQuery)
            }
        }

        private fun bindRow(
            rowBinding: ItemDrawerSearchRowBinding,
            row: UnifiedSearchRow,
            highlightQuery: String,
            isLast: Boolean
        ) {
            rowBinding.viewDivider.isVisible = !isLast
            rowBinding.root.setOnClickListener {
                when (row) {
                    is UnifiedSearchRow.Contact -> onContactClick(row)
                    is UnifiedSearchRow.Conversation -> onConversationClick(row)
                    is UnifiedSearchRow.Message -> onMessageClick(row)
                }
            }
            when (row) {
                is UnifiedSearchRow.Contact -> bindContent(
                    rowBinding = rowBinding,
                    title = row.name,
                    subtitle = row.number,
                    timeText = "",
                    photoUri = row.photoUri,
                    avatarLetter = row.avatarLetter,
                    avatarColorRes = row.avatarColorRes,
                    highlightQuery = highlightQuery
                )
                is UnifiedSearchRow.Conversation -> bindContent(
                    rowBinding = rowBinding,
                    title = row.title,
                    subtitle = row.snippet.ifBlank { row.address },
                    timeText = row.timeText,
                    photoUri = row.photoUri,
                    avatarLetter = row.avatarLetter,
                    avatarColorRes = row.avatarColorRes,
                    highlightQuery = highlightQuery
                )
                is UnifiedSearchRow.Message -> bindContent(
                    rowBinding = rowBinding,
                    title = row.address.ifBlank { row.body },
                    subtitle = row.body,
                    timeText = row.timeText,
                    photoUri = null,
                    avatarLetter = row.avatarLetter,
                    avatarColorRes = row.avatarColorRes,
                    highlightQuery = highlightQuery
                )
            }
        }

        private fun bindRowText(
            rowBinding: ItemDrawerSearchRowBinding,
            row: UnifiedSearchRow,
            highlightQuery: String
        ) {
            val title: String
            val subtitle: String
            when (row) {
                is UnifiedSearchRow.Contact -> {
                    title = row.name
                    subtitle = row.number
                }
                is UnifiedSearchRow.Conversation -> {
                    title = row.title
                    subtitle = row.snippet.ifBlank { row.address }
                }
                is UnifiedSearchRow.Message -> {
                    title = row.address.ifBlank { row.body }
                    subtitle = row.body
                }
            }
            val highlightBg = ContextCompat.getColor(rowBinding.root.context, R.color.sms_primary_light)
            val highlightFg = ContextCompat.getColor(rowBinding.root.context, R.color.sms_primary)
            rowBinding.tvTitle.text = highlightMatches(title, highlightQuery, highlightBg, highlightFg)
            rowBinding.tvSubtitle.text = highlightMatches(subtitle, highlightQuery, highlightBg, highlightFg)
        }

        private fun bindContent(
            rowBinding: ItemDrawerSearchRowBinding,
            title: String,
            subtitle: String,
            timeText: String,
            photoUri: String?,
            avatarLetter: String,
            avatarColorRes: Int,
            highlightQuery: String
        ) {
            with(rowBinding) {
                val highlightBg = ContextCompat.getColor(root.context, R.color.sms_primary_light)
                val highlightFg = ContextCompat.getColor(root.context, R.color.sms_primary)
                tvTitle.text = highlightMatches(title, highlightQuery, highlightBg, highlightFg)
                tvSubtitle.text = highlightMatches(subtitle, highlightQuery, highlightBg, highlightFg)
                tvTime.text = timeText
                tvTime.isVisible = timeText.isNotBlank()
                tvAvatarLetter.text = avatarLetter
                tvAvatarLetter.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(ContextCompat.getColor(root.context, avatarColorRes))
                }
                tvAvatarLetter.isVisible = true
                ivAvatar.dispose()
                ivAvatar.setImageDrawable(null)
                if (photoUri.isNullOrBlank()) {
                    ivAvatar.isVisible = false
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
        const val PAYLOAD_HIGHLIGHT = "payload_highlight"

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

        val DiffCallback = object : DiffUtil.ItemCallback<UnifiedSearchSectionItem>() {
            override fun areItemsTheSame(
                oldItem: UnifiedSearchSectionItem,
                newItem: UnifiedSearchSectionItem
            ): Boolean = oldItem.stableId == newItem.stableId

            override fun areContentsTheSame(
                oldItem: UnifiedSearchSectionItem,
                newItem: UnifiedSearchSectionItem
            ): Boolean = oldItem == newItem
        }
    }
}

package com.jaydippatel.liveweather.contactModule.presentation.dialer

import android.text.SpannableString
import android.text.Spanned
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
import com.jaydippatel.liveweather.databinding.ItemKeypadMatchBinding

class KeypadMatchAdapter(
    private val onItemClick: (KeypadMatchItem) -> Unit,
    private val onCallClick: (KeypadMatchItem) -> Unit
) : ListAdapter<KeypadMatchItem, KeypadMatchAdapter.MatchViewHolder>(DiffCallback) {

    private var queryDigits: String = ""

    fun submitMatches(items: List<KeypadMatchItem>, query: String) {
        queryDigits = query.filter { it.isDigit() }
        submitList(items)
        notifyItemRangeChanged(0, items.size)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MatchViewHolder {
        val binding = ItemKeypadMatchBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return MatchViewHolder(binding, onItemClick, onCallClick)
    }

    override fun onBindViewHolder(holder: MatchViewHolder, position: Int) {
        holder.bind(getItem(position), queryDigits)
    }

    class MatchViewHolder(
        private val binding: ItemKeypadMatchBinding,
        private val onItemClick: (KeypadMatchItem) -> Unit,
        private val onCallClick: (KeypadMatchItem) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var current: KeypadMatchItem? = null

        init {
            binding.root.setOnClickListener { current?.let(onItemClick) }
            binding.btnMatchCall.setOnClickListener { current?.let(onCallClick) }
        }

        fun bind(item: KeypadMatchItem, queryDigits: String) {
            current = item
            with(binding) {
                val highlightColor = ContextCompat.getColor(root.context, R.color.sms_primary)
                if (item.isSaved) {
                    tvMatchTitle.text = item.title
                    tvMatchSubtitle.text = highlightDigits(item.number, queryDigits, highlightColor)
                } else {
                    tvMatchTitle.text = highlightDigits(item.number, queryDigits, highlightColor)
                    tvMatchSubtitle.setText(R.string.contact_keypad_unsaved)
                }

                val photo = item.photoUri
                if (!item.isSaved) {
                    ivAvatar.isVisible = false
                    tvAvatarLetter.isVisible = false
                    ivPersonPlaceholder.isVisible = true
                } else if (photo.isNullOrBlank()) {
                    ivAvatar.isVisible = false
                    ivPersonPlaceholder.isVisible = false
                    tvAvatarLetter.isVisible = true
                    tvAvatarLetter.setBackgroundResource(R.drawable.bg_sms_avatar_circle)
                    tvAvatarLetter.backgroundTintList = ContextCompat.getColorStateList(
                        root.context,
                        R.color.sms_primary
                    )
                    tvAvatarLetter.text = item.title.firstOrNull { it.isLetter() }
                        ?.uppercaseChar()?.toString() ?: "#"
                } else {
                    ivPersonPlaceholder.isVisible = false
                    tvAvatarLetter.isVisible = false
                    ivAvatar.isVisible = true
                    ivAvatar.load(photo) {
                        transformations(CircleCropTransformation())
                        listener(
                            onError = { _, _ ->
                                ivAvatar.isVisible = false
                                ivPersonPlaceholder.isVisible = true
                            }
                        )
                    }
                }
            }
        }

        private fun highlightDigits(text: String, queryDigits: String, color: Int): CharSequence {
            if (queryDigits.isEmpty()) return text
            val digitsOnly = StringBuilder()
            val indexMap = mutableListOf<Int>()
            text.forEachIndexed { index, ch ->
                if (ch.isDigit()) {
                    digitsOnly.append(ch)
                    indexMap.add(index)
                }
            }
            val matchStart = digitsOnly.indexOf(queryDigits)
            if (matchStart < 0) return text
            val spannable = SpannableString(text)
            val startIdx = indexMap[matchStart]
            val endIdx = indexMap[(matchStart + queryDigits.length - 1).coerceAtMost(indexMap.lastIndex)] + 1
            spannable.setSpan(
                ForegroundColorSpan(color),
                startIdx,
                endIdx,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            return spannable
        }
    }

    private companion object {
        val DiffCallback = object : DiffUtil.ItemCallback<KeypadMatchItem>() {
            override fun areItemsTheSame(oldItem: KeypadMatchItem, newItem: KeypadMatchItem): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: KeypadMatchItem, newItem: KeypadMatchItem): Boolean =
                oldItem == newItem
        }
    }
}

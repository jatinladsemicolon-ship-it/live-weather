package com.jaydippatel.liveweather.presentation.language

import android.content.res.ColorStateList
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemLanguageBinding

class LanguageAdapter(
    @ColorRes private val accentColorRes: Int = R.color.primary,
    @ColorRes private val accentRippleColorRes: Int = R.color.primary_light,
    private val onLanguageClick: (String) -> Unit
) : ListAdapter<LanguageUiItem, LanguageAdapter.LanguageViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LanguageViewHolder {
        val binding = ItemLanguageBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return LanguageViewHolder(binding, accentColorRes, accentRippleColorRes, onLanguageClick)
    }

    override fun onBindViewHolder(holder: LanguageViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onBindViewHolder(
        holder: LanguageViewHolder,
        position: Int,
        payloads: MutableList<Any>
    ) {
        if (payloads.contains(PAYLOAD_SELECTION)) {
            holder.bindSelection(getItem(position).isSelected)
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    class LanguageViewHolder(
        private val binding: ItemLanguageBinding,
        @ColorRes private val accentColorRes: Int,
        @ColorRes private val accentRippleColorRes: Int,
        private val onLanguageClick: (String) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var currentCode: String? = null

        init {
            binding.cardLanguage.rippleColor = ColorStateList.valueOf(
                ContextCompat.getColor(binding.root.context, accentRippleColorRes)
            )
            binding.cardLanguage.setOnClickListener {
                currentCode?.let(onLanguageClick)
            }
        }

        fun bind(item: LanguageUiItem) {
            currentCode = item.code
            val context = binding.root.context

            binding.ivFlag.setImageResource(item.iconRes)
            binding.tvNativeName.text = item.nativeName
            binding.tvSubtitle.isVisible = item.isDefault
            binding.tvEnglishName.text = item.secondaryName
            binding.tvEnglishName.setTextColor(
                ContextCompat.getColor(
                    context,
                    if (item.isDefault) R.color.dark else R.color.sub_text
                )
            )

            bindSelection(item.isSelected)
        }

        fun bindSelection(isSelected: Boolean) {
            val context = binding.root.context
            val strokeColorRes = if (isSelected) {
                accentColorRes
            } else {
                R.color.card_border_unselected
            }
            val strokeWidthDp = if (isSelected) 1.5f else 1f
            val strokeWidthPx = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                strokeWidthDp,
                context.resources.displayMetrics
            ).toInt()

            binding.cardLanguage.strokeColor = ContextCompat.getColor(context, strokeColorRes)
            binding.cardLanguage.strokeWidth = strokeWidthPx
            binding.ivRadio.setImageResource(
                if (isSelected) R.drawable.ic_radio_selected else R.drawable.ic_radio_unselected
            )
            binding.ivRadio.imageTintList = if (isSelected) {
                ColorStateList.valueOf(ContextCompat.getColor(context, accentColorRes))
            } else {
                null
            }
            binding.cardLanguage.isSelected = isSelected
            binding.tvEnglishName.setTextColor(
                ContextCompat.getColor(
                    context,
                    if (isSelected) R.color.dark else R.color.sub_text
                )
            )
        }
    }

    private companion object {
        const val PAYLOAD_SELECTION = "payload_selection"

        val DiffCallback = object : DiffUtil.ItemCallback<LanguageUiItem>() {
            override fun areItemsTheSame(
                oldItem: LanguageUiItem,
                newItem: LanguageUiItem
            ): Boolean = oldItem.code == newItem.code

            override fun areContentsTheSame(
                oldItem: LanguageUiItem,
                newItem: LanguageUiItem
            ): Boolean = oldItem == newItem

            override fun getChangePayload(
                oldItem: LanguageUiItem,
                newItem: LanguageUiItem
            ): Any? = if (oldItem.isSelected != newItem.isSelected) {
                PAYLOAD_SELECTION
            } else {
                null
            }
        }
    }
}


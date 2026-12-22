package com.jaydippatel.liveweather.newsModule.presentation.preview

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.databinding.ItemNewsModuleCardBinding
import com.jaydippatel.liveweather.newsModule.presentation.common.NewsArticleUiModel
import com.jaydippatel.liveweather.newsModule.presentation.common.NewsImageLoader

class NewsVerticalPreviewAdapter(
    private val onArticleClick: (NewsArticleUiModel) -> Unit
) : ListAdapter<NewsArticleUiModel, NewsVerticalPreviewAdapter.CardViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CardViewHolder {
        val binding = ItemNewsModuleCardBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        (binding.root.layoutParams as? ViewGroup.MarginLayoutParams)?.apply {
            marginStart = 0
            marginEnd = 0
            leftMargin = 0
            rightMargin = 0
            binding.root.layoutParams = this
        }
        return CardViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CardViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onViewRecycled(holder: CardViewHolder) {
        super.onViewRecycled(holder)
        holder.clearImage()
    }

    inner class CardViewHolder(
        private val binding: ItemNewsModuleCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private var currentItem: NewsArticleUiModel? = null
        private var boundImageUrl: String? = null

        init {
            binding.root.setOnClickListener {
                currentItem?.let(onArticleClick)
            }
        }

        fun clearImage() {
            boundImageUrl = null
            NewsImageLoader.clearWithPlaceholder(binding.ivArticleImage, binding.ivPlaceholder)
        }

        fun bind(item: NewsArticleUiModel) {
            currentItem = item
            val cleanUrl = item.imageUrl?.trim()?.takeIf { it.isNotEmpty() }
            boundImageUrl = cleanUrl
            val metaText = listOf(item.sourceName, item.formattedTime)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            with(binding) {
                frameThumb.isVisible = true
                tvMeta.text = metaText
                tvMeta.isVisible = metaText.isNotEmpty()
                tvTitle.text = item.title
                NewsImageLoader.loadImageWithPlaceholder(
                    imageView = ivArticleImage,
                    placeholderView = ivPlaceholder,
                    imageUrl = cleanUrl,
                    topCornerRadiusDp = 16f,
                    getBoundUrl = { boundImageUrl }
                )
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<NewsArticleUiModel>() {
        override fun areItemsTheSame(
            oldItem: NewsArticleUiModel,
            newItem: NewsArticleUiModel
        ): Boolean = oldItem.id == newItem.id

        override fun areContentsTheSame(
            oldItem: NewsArticleUiModel,
            newItem: NewsArticleUiModel
        ): Boolean = oldItem == newItem
    }
}

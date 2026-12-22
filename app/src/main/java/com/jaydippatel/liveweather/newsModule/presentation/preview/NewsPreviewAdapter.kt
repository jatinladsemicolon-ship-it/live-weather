package com.jaydippatel.liveweather.newsModule.presentation.preview

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.databinding.ItemNewsModulePreviewBinding
import com.jaydippatel.liveweather.newsModule.presentation.common.NewsArticleUiModel
import com.jaydippatel.liveweather.newsModule.presentation.common.NewsImageLoader

class NewsPreviewAdapter(
    private val onArticleClick: (NewsArticleUiModel) -> Unit
) : ListAdapter<NewsArticleUiModel, NewsPreviewAdapter.PreviewViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PreviewViewHolder {
        val binding = ItemNewsModulePreviewBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return PreviewViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PreviewViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onViewRecycled(holder: PreviewViewHolder) {
        super.onViewRecycled(holder)
        holder.clearImage()
    }

    inner class PreviewViewHolder(
        private val binding: ItemNewsModulePreviewBinding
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
            NewsImageLoader.clearWithPlaceholder(binding.ivPreviewImage, binding.ivPlaceholder)
        }

        fun bind(item: NewsArticleUiModel) {
            currentItem = item
            boundImageUrl = item.imageUrl
            val metaText = listOf(item.sourceName, item.formattedTime)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            with(binding) {
                tvMeta.text = metaText
                tvMeta.isVisible = metaText.isNotEmpty()
                tvTitle.text = item.title
                NewsImageLoader.loadImageWithPlaceholder(
                    imageView = ivPreviewImage,
                    placeholderView = ivPlaceholder,
                    imageUrl = item.imageUrl,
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

package com.jaydippatel.liveweather.newsModule.presentation.list

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.databinding.ItemNewsModuleCardBinding
import com.jaydippatel.liveweather.databinding.ItemNewsModuleFooterBinding
import com.jaydippatel.liveweather.databinding.ItemNewsModuleHeroBinding
import com.jaydippatel.liveweather.newsModule.presentation.common.NewsArticleUiModel
import com.jaydippatel.liveweather.newsModule.presentation.common.NewsImageLoader

sealed interface NewsFeedRow {
    data class Hero(val article: NewsArticleUiModel) : NewsFeedRow
    data class Compact(val article: NewsArticleUiModel) : NewsFeedRow
    data object SeeMoreFooter : NewsFeedRow
}

class NewsListAdapter(
    private val onArticleClick: (NewsArticleUiModel) -> Unit,
    private val onSeeMoreClick: () -> Unit
) : ListAdapter<NewsFeedRow, RecyclerView.ViewHolder>(DiffCallback) {

    fun submitFeed(articles: List<NewsArticleUiModel>, canLoadMore: Boolean) {
        val rows = buildList {
            articles.forEachIndexed { index, article ->
                add(if (index == 0) NewsFeedRow.Hero(article) else NewsFeedRow.Compact(article))
            }
            if (canLoadMore && articles.isNotEmpty()) {
                add(NewsFeedRow.SeeMoreFooter)
            }
        }
        submitList(rows)
    }

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is NewsFeedRow.Hero -> TYPE_HERO
        is NewsFeedRow.Compact -> TYPE_COMPACT
        NewsFeedRow.SeeMoreFooter -> TYPE_FOOTER
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_HERO -> HeroViewHolder(ItemNewsModuleHeroBinding.inflate(inflater, parent, false))
            TYPE_COMPACT -> CompactViewHolder(ItemNewsModuleCardBinding.inflate(inflater, parent, false))
            else -> FooterViewHolder(ItemNewsModuleFooterBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is NewsFeedRow.Hero -> (holder as HeroViewHolder).bind(row.article)
            is NewsFeedRow.Compact -> (holder as CompactViewHolder).bind(row.article)
            NewsFeedRow.SeeMoreFooter -> Unit
        }
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        super.onViewRecycled(holder)
        when (holder) {
            is HeroViewHolder -> holder.clearImage()
            is CompactViewHolder -> holder.clearImage()
        }
    }

    inner class HeroViewHolder(
        private val binding: ItemNewsModuleHeroBinding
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
            NewsImageLoader.clear(binding.ivHeroImage, binding.frameHeroImage)
        }

        fun bind(item: NewsArticleUiModel) {
            currentItem = item
            boundImageUrl = item.imageUrl
            with(binding) {
                tvTitle.text = item.title
                tvSource.text = item.sourceName
                tvSource.isVisible = item.sourceName.isNotBlank()
                tvTime.text = item.formattedTime
                tvTime.isVisible = item.formattedTime.isNotBlank()
                layoutMeta.isVisible = item.sourceName.isNotBlank() || item.formattedTime.isNotBlank()
                NewsImageLoader.loadOptionalImage(
                    imageView = ivHeroImage,
                    containerView = frameHeroImage,
                    imageUrl = item.imageUrl,
                    topCornerRadiusDp = 16f,
                    getBoundUrl = { boundImageUrl }
                )
            }
        }
    }

    inner class CompactViewHolder(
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
            NewsImageLoader.clear(binding.ivArticleImage, binding.frameThumb)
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
                NewsImageLoader.loadOptionalImage(
                    imageView = ivArticleImage,
                    containerView = frameThumb,
                    imageUrl = item.imageUrl,
                    topCornerRadiusDp = 16f,
                    getBoundUrl = { boundImageUrl }
                )
            }
        }
    }

    inner class FooterViewHolder(
        binding: ItemNewsModuleFooterBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        init {
            binding.btnSeeMore.setOnClickListener { onSeeMoreClick() }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<NewsFeedRow>() {
        override fun areItemsTheSame(oldItem: NewsFeedRow, newItem: NewsFeedRow): Boolean = when {
            oldItem is NewsFeedRow.Hero && newItem is NewsFeedRow.Hero ->
                oldItem.article.id == newItem.article.id
            oldItem is NewsFeedRow.Compact && newItem is NewsFeedRow.Compact ->
                oldItem.article.id == newItem.article.id
            oldItem is NewsFeedRow.SeeMoreFooter && newItem is NewsFeedRow.SeeMoreFooter -> true
            else -> false
        }

        override fun areContentsTheSame(oldItem: NewsFeedRow, newItem: NewsFeedRow): Boolean =
            oldItem == newItem
    }

    private companion object {
        const val TYPE_HERO = 0
        const val TYPE_COMPACT = 1
        const val TYPE_FOOTER = 2
    }
}

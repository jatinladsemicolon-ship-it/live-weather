package com.jaydippatel.liveweather.launcher.adapter

import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemNewsFeedCardBinding
import com.jaydippatel.liveweather.databinding.ItemNewsFeedHeroBinding
import com.jaydippatel.liveweather.launcher.model.NewsItem

class FeedCardAdapter(
    newsList: List<NewsItem> = emptyList(),
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val items = newsList.toMutableList()
    private val bookmarkedUrls = mutableSetOf<String>()

    class HeroViewHolder(val binding: ItemNewsFeedHeroBinding) : RecyclerView.ViewHolder(binding.root)
    class ItemViewHolder(val binding: ItemNewsFeedCardBinding) : RecyclerView.ViewHolder(binding.root)

    fun submit(news: List<NewsItem>) {
        items.clear()
        items.addAll(news)
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int =
        if (position == 0 && items.isNotEmpty()) VIEW_HERO else VIEW_ITEM

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_HERO) {
            HeroViewHolder(ItemNewsFeedHeroBinding.inflate(inflater, parent, false))
        } else {
            ItemViewHolder(ItemNewsFeedCardBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val news = items.getOrNull(position) ?: return
        when (holder) {
            is HeroViewHolder -> bindHero(holder, news)
            is ItemViewHolder -> bindItem(holder, news)
        }
    }

    override fun getItemCount(): Int = items.size

    private fun bindHero(holder: HeroViewHolder, news: NewsItem) {
        val binding = holder.binding
        binding.tvNewsTitle.text = news.title
        binding.tvNewsSource.text = news.source
        binding.tvNewsTimeAgo.text = news.timeAgo
        bindSourceIcon(binding.ivNewsSourceIcon, news.source)
        bindBookmark(binding.btnNewsBookmark, news)
        val openArticle = View.OnClickListener { openUrl(holder.itemView, news.articleUrl) }
        binding.root.setOnClickListener(openArticle)
        binding.btnReadFullArticle.setOnClickListener(openArticle)
    }

    private fun bindItem(holder: ItemViewHolder, news: NewsItem) {
        val binding = holder.binding
        binding.tvNewsTitle.text = news.title
        binding.tvNewsSource.text = news.source
        binding.tvNewsTimeAgo.text = news.timeAgo
        bindSourceIcon(binding.ivNewsChromeIcon, news.source)
        bindBookmark(binding.btnNewsBookmark, news)
        holder.itemView.setOnClickListener { openUrl(holder.itemView, news.articleUrl) }
    }

    private fun bindSourceIcon(imageView: ImageView, source: String) {
        val context = imageView.context
        val chromeIcon: Drawable? = try {
            context.packageManager.getApplicationIcon("com.android.chrome")
        } catch (_: Exception) {
            null
        }
        if (chromeIcon != null && source.contains("google", ignoreCase = true)) {
            imageView.setImageDrawable(chromeIcon)
        } else {
            imageView.setImageResource(com.jaydippatel.liveweather.R.drawable.ic_chrome)
        }
    }

    private fun bindBookmark(button: ImageView, news: NewsItem) {
        val saved = bookmarkedUrls.contains(news.articleUrl)
        button.setImageResource(
            if (saved) R.drawable.ic_news_bookmark_filled else R.drawable.ic_news_bookmark,
        )
        button.setOnClickListener {
            if (bookmarkedUrls.contains(news.articleUrl)) {
                bookmarkedUrls.remove(news.articleUrl)
            } else {
                bookmarkedUrls.add(news.articleUrl)
            }
            bindBookmark(button, news)
        }
    }

    private fun openUrl(anchor: View, url: String) {
        try {
            anchor.context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {}
    }

    companion object {
        private const val VIEW_HERO = 0
        private const val VIEW_ITEM = 1
    }
}

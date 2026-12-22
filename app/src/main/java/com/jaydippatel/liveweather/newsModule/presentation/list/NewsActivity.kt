package com.jaydippatel.liveweather.newsModule.presentation.list

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityNewsModuleBinding
import com.jaydippatel.liveweather.newsModule.domain.model.NewsCategory
import com.jaydippatel.liveweather.newsModule.presentation.article.NewsArticleActivity
import com.jaydippatel.liveweather.newsModule.presentation.common.NewsArticleMapper
import com.jaydippatel.liveweather.newsModule.presentation.common.NewsArticleUiModel
import com.jaydippatel.liveweather.newsModule.presentation.common.animateChipSelection
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class NewsActivity : BaseActivity<ActivityNewsModuleBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityNewsModuleBinding
        get() = ActivityNewsModuleBinding::inflate

    private val viewModel: NewsViewModel by viewModels()
    private lateinit var listAdapter: NewsListAdapter
    private var lastSelectedCategory: NewsCategory? = null

    override fun onCreated(savedInstanceState: Bundle?) {
        val bgColor = ContextCompat.getColor(this, R.color.alarm_clock_bg)
        window.decorView.setBackgroundColor(bgColor)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(bgColor, bgColor),
            navigationBarStyle = SystemBarStyle.light(bgColor, bgColor)
        )
        setupToolbar()
        setupList()
        setupListeners()
        observeViewModel()
    }

    private fun setupToolbar() {
        with(binding.toolbar) {
            setBackgroundResource(R.color.alarm_clock_bg)
            setDefaultButtonBackground(R.drawable.bg_news_module_back_circle)
            setTitle(R.string.news_module_all)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = getString(R.string.toolbar_back)
            )
            hideRightAction1()
            hideRightAction2()
            hideRightAction3()
            hideRightTextAction()
        }
    }

    private fun setupList() {
        listAdapter = NewsListAdapter(
            onArticleClick = ::openArticle,
            onSeeMoreClick = { viewModel.loadMore() }
        )
        with(binding) {
            rvNews.adapter = listAdapter
            rvNews.itemAnimator = null
        }
    }

    private fun setupListeners() {
        with(binding) {
            chipAll.setOnClickListener { viewModel.selectCategory(NewsCategory.ALL) }
            chipTopStory.setOnClickListener { viewModel.selectCategory(NewsCategory.TOP_STORY) }
            chipTrending.setOnClickListener { viewModel.selectCategory(NewsCategory.TRENDING) }
            btnRetry.setOnClickListener { viewModel.retry() }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.selectedCategory.collect { category ->
                        updateChips(category)
                        binding.toolbar.setTitle(NewsArticleMapper.categoryTitleRes(category))
                    }
                }
                launch {
                    viewModel.uiState.collect { state -> renderState(state) }
                }
            }
        }
    }

    private fun updateChips(selected: NewsCategory) {
        val previous = lastSelectedCategory
        lastSelectedCategory = selected
        val activeColor = ContextCompat.getColor(this, R.color.white)
        val inactiveColor = ContextCompat.getColor(this, R.color.gray_1)
        val chips = listOf(
            NewsCategory.ALL to binding.chipAll,
            NewsCategory.TOP_STORY to binding.chipTopStory,
            NewsCategory.TRENDING to binding.chipTrending
        )
        chips.forEach { (category, view) ->
            val isSelected = category == selected
            val wasSelected = previous != null && category == previous
            val shouldAnimate = previous != null && previous != selected && (isSelected || wasSelected)
            view.animateChipSelection(
                backgroundRes = if (isSelected) {
                    R.drawable.bg_news_chip_selected
                } else {
                    R.drawable.bg_news_module_chip_unselected
                },
                textColor = if (isSelected) activeColor else inactiveColor,
                animate = shouldAnimate
            )
        }
    }

    private fun renderState(state: NewsUiState) {
        with(binding) {
            when (state) {
                NewsUiState.Loading -> {
                    progressLoading.isVisible = true
                    layoutError.isVisible = false
                    rvNews.isVisible = false
                    tvOfflineBadge.isVisible = false
                }
                is NewsUiState.Content -> {
                    progressLoading.isVisible = false
                    layoutError.isVisible = false
                    rvNews.isVisible = true
                    tvOfflineBadge.isVisible = state.fromCache && !state.isRefreshing
                    listAdapter.submitFeed(state.articles, state.canLoadMore)
                }
                is NewsUiState.Empty -> {
                    progressLoading.isVisible = false
                    rvNews.isVisible = false
                    tvOfflineBadge.isVisible = false
                    layoutError.isVisible = true
                    tvErrorMessage.setText(R.string.news_module_empty)
                }
                is NewsUiState.Error -> {
                    progressLoading.isVisible = false
                    rvNews.isVisible = false
                    tvOfflineBadge.isVisible = false
                    layoutError.isVisible = true
                    tvErrorMessage.setText(state.messageRes)
                }
            }
        }
    }

    private fun openArticle(item: NewsArticleUiModel) {
        val validated = viewModel.validateArticleForOpen(item) ?: return
        val mapped = NewsArticleMapper.toUiModel(this, validated)
        startActivity(NewsArticleActivity.createIntent(this, mapped))
    }

    companion object {
        fun createIntent(context: Context): Intent = Intent(context, NewsActivity::class.java)
    }
}

package com.jaydippatel.liveweather.newsModule.presentation.article

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.LayoutInflater
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityNewsModuleArticleBinding
import com.jaydippatel.liveweather.newsModule.core.NewsConstants
import com.jaydippatel.liveweather.newsModule.presentation.common.NewsArticleUiModel
import com.jaydippatel.liveweather.newsModule.presentation.common.NewsImageLoader
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class NewsArticleActivity : BaseActivity<ActivityNewsModuleArticleBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityNewsModuleArticleBinding
        get() = ActivityNewsModuleArticleBinding::inflate

    private var articleUrl: String = ""
    private var articleTitle: String = ""
    private var showingWebView: Boolean = false
    private var boundHeroUrl: String? = null

    override fun onBackPress(): Boolean {
        if (showingWebView && binding.newsWebView.canGoBack()) {
            binding.newsWebView.goBack()
            return true
        }
        return false
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        articleUrl = intent.getStringExtra(EXTRA_ARTICLE_URL).orEmpty().trim()
        if (articleUrl.isBlank()) {
            finish()
            return
        }
        articleTitle = intent.getStringExtra(EXTRA_ARTICLE_TITLE).orEmpty().trim()
        val bgColor = ContextCompat.getColor(this, R.color.alarm_clock_bg)
        window.decorView.setBackgroundColor(bgColor)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(bgColor, bgColor),
            navigationBarStyle = SystemBarStyle.light(bgColor, bgColor)
        )

        setupToolbar()
        val showPreview = intent.getBooleanExtra(EXTRA_SHOW_PREVIEW, true)
        if (showPreview) {
            bindPreview()
            binding.btnReadFullArticle.setOnClickListener { openFullArticleInWebView() }
        } else {
            openFullArticleInWebView()
        }
    }

    private fun setupToolbar() {
        with(binding.toolbar) {
            setBackgroundResource(R.color.alarm_clock_bg)
            setDefaultButtonBackground(R.drawable.bg_news_module_back_circle)
            setTitle(R.string.news_module_all)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = getString(R.string.toolbar_back)
            ) {
                if (!onBackPress()) finish()
            }
            hideRightAction1()
            hideRightAction2()
            hideRightAction3()
            hideRightTextAction()
        }
    }

    private fun bindPreview() {
        showingWebView = false
        val summary = intent.getStringExtra(EXTRA_SUMMARY).orEmpty().trim()
        val source = intent.getStringExtra(EXTRA_SOURCE).orEmpty().trim()
        val timestamp = intent.getStringExtra(EXTRA_TIME_TEXT).orEmpty().trim()
        val imageUrl = intent.getStringExtra(EXTRA_IMAGE_URL)?.trim()?.takeIf { it.isNotEmpty() }
        boundHeroUrl = imageUrl

        with(binding) {
            toolbar.setTitle(R.string.news_module_all)
            scrollPreview.isVisible = true
            newsWebView.isVisible = false
            progressWeb.isVisible = false

            tvHeadline.text = articleTitle.ifBlank { getString(R.string.news_read_full_article) }
            tvSummary.text = summary
            tvSummary.isVisible = summary.isNotBlank()
            tvSource.text = source
            tvSource.isVisible = source.isNotBlank()
            tvTimestamp.text = timestamp
            tvTimestamp.isVisible = timestamp.isNotBlank()
            layoutMeta.isVisible = source.isNotBlank() || timestamp.isNotBlank()

            NewsImageLoader.loadOptionalImage(
                imageView = ivHeroImage,
                containerView = frameHeroImage,
                imageUrl = imageUrl,
                topCornerRadiusDp = 16f,
                getBoundUrl = { boundHeroUrl }
            )
        }
    }

    private fun openFullArticleInWebView() {
        showingWebView = true
        with(binding) {
            scrollPreview.isVisible = false
            newsWebView.isVisible = true
            toolbar.setTitle(articleTitle.ifBlank { getString(R.string.news_read_full_article) })
            setupWebView(newsWebView)
            newsWebView.loadUrl(articleUrl)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView(webView: WebView) {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadsImagesAutomatically = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            userAgentString = NewsConstants.HTTP_USER_AGENT
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                if (request.isForMainFrame) {
                    view.loadUrl(request.url.toString())
                }
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (!isDestroyed && !isFinishing) {
                    binding.progressWeb.isVisible = true
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (!isDestroyed && !isFinishing) {
                    binding.progressWeb.isVisible = false
                }
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (newProgress >= 90 && !isDestroyed && !isFinishing) {
                    binding.progressWeb.isVisible = false
                }
            }
        }
    }

    override fun onDestroy() {
        runCatching {
            binding.newsWebView.apply {
                stopLoading()
                loadUrl("about:blank")
                webChromeClient = WebChromeClient()
                webViewClient = WebViewClient()
                destroy()
            }
        }
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_ARTICLE_URL = "extra_news_article_url"
        private const val EXTRA_ARTICLE_TITLE = "extra_news_article_title"
        private const val EXTRA_SUMMARY = "extra_news_summary"
        private const val EXTRA_IMAGE_URL = "extra_news_image_url"
        private const val EXTRA_SOURCE = "extra_news_source"
        private const val EXTRA_TIME_TEXT = "extra_news_time_text"
        private const val EXTRA_SHOW_PREVIEW = "extra_news_show_preview"

        fun createIntent(
            context: Context,
            article: NewsArticleUiModel,
            showPreview: Boolean = true
        ): Intent = Intent(context, NewsArticleActivity::class.java).apply {
            putExtra(EXTRA_ARTICLE_URL, article.articleUrl)
            putExtra(EXTRA_ARTICLE_TITLE, article.title)
            putExtra(EXTRA_SUMMARY, article.description)
            putExtra(EXTRA_IMAGE_URL, article.imageUrl.orEmpty())
            putExtra(EXTRA_SOURCE, article.sourceName)
            putExtra(EXTRA_TIME_TEXT, article.formattedTime)
            putExtra(EXTRA_SHOW_PREVIEW, showPreview)
        }
    }
}

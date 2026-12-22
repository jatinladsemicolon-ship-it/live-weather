package com.jaydippatel.common.presentation.shimmer

import android.os.SystemClock
import android.view.View
import androidx.core.view.isVisible
import com.jaydippatel.liveweather.R

class LoadStateController(
    private val host: View,
    private val skeleton: View,
    private val content: View,
    private val emptyView: View? = null,
    private val errorView: View? = null
) {

    private val showDelayMs = host.resources.getInteger(R.integer.shimmer_show_delay_ms).toLong()
    private val minVisibleMs = host.resources.getInteger(R.integer.shimmer_min_visible_ms).toLong()
    private val crossfadeMs = host.resources.getInteger(R.integer.shimmer_crossfade_ms).toLong()

    private var loadStartedAtMs = 0L
    private var skeletonShownAtMs = 0L
    private var skeletonVisible = false
    private var loadingActive = false
    private var announcedLoading = false
    private var pendingResult: LoadUiState<*>? = null

    private val showSkeletonRunnable = Runnable { revealSkeleton() }
    private val showResultRunnable = Runnable { applyPendingResult() }

    fun render(state: LoadUiState<*>) {
        when (state) {
            LoadUiState.Loading -> onLoading()
            is LoadUiState.Content<*>, LoadUiState.Empty, is LoadUiState.Error -> onResult(state)
        }
    }

    fun release() {
        host.removeCallbacks(showSkeletonRunnable)
        host.removeCallbacks(showResultRunnable)
        pendingResult = null
        loadingActive = false
        stopSkeletonAnimation()
        skeleton.animate().cancel()
        content.animate().cancel()
        emptyView?.animate()?.cancel()
        errorView?.animate()?.cancel()
    }

    private fun onLoading() {
        if (hasContentOnScreen() || loadingActive) {
            return
        }
        loadingActive = true
        host.removeCallbacks(showResultRunnable)
        pendingResult = null
        loadStartedAtMs = SystemClock.uptimeMillis()
        announcedLoading = false
        host.removeCallbacks(showSkeletonRunnable)
        host.postDelayed(showSkeletonRunnable, showDelayMs)
    }

    private fun onResult(state: LoadUiState<*>) {
        loadingActive = false
        host.removeCallbacks(showSkeletonRunnable)
        val elapsed = SystemClock.uptimeMillis() - loadStartedAtMs
        if (!skeletonVisible && LoadTiming.shouldSkipSkeleton(elapsed, showDelayMs)) {
            showResult(state, animate = false)
            return
        }
        pendingResult = state
        val shownFor = if (skeletonVisible) {
            SystemClock.uptimeMillis() - skeletonShownAtMs
        } else {
            0L
        }
        val waitMs = if (skeletonVisible) {
            LoadTiming.remainingMinVisibleMs(shownFor, minVisibleMs)
        } else {
            0L
        }
        host.removeCallbacks(showResultRunnable)
        if (waitMs == 0L) {
            applyPendingResult()
        } else {
            host.postDelayed(showResultRunnable, waitMs)
        }
    }

    private fun revealSkeleton() {
        if (hasContentOnScreen()) return
        skeletonVisible = true
        skeletonShownAtMs = SystemClock.uptimeMillis()
        hide(content)
        hide(emptyView)
        hide(errorView)
        skeleton.alpha = 1f
        skeleton.isVisible = true
        startSkeletonAnimation()
        announceLoadingOnce()
    }

    private fun applyPendingResult() {
        val result = pendingResult ?: return
        pendingResult = null
        val animate = skeletonVisible && ShimmerMotion.areAnimatorsEnabled(host.context)
        showResult(result, animate)
    }

    private fun showResult(state: LoadUiState<*>, animate: Boolean) {
        val target = when (state) {
            is LoadUiState.Content<*> -> content
            LoadUiState.Empty -> emptyView ?: content
            is LoadUiState.Error -> errorView ?: content
            LoadUiState.Loading -> return
        }
        hide(content)
        hide(emptyView)
        hide(errorView)
        if (animate && skeletonVisible) {
            crossfade(from = skeleton, to = target)
        } else {
            stopSkeletonAnimation()
            hide(skeleton)
            target.alpha = 1f
            target.isVisible = true
            skeletonVisible = false
        }
    }

    private fun crossfade(from: View, to: View) {
        to.alpha = 0f
        to.isVisible = true
        to.animate()
            .alpha(1f)
            .setDuration(crossfadeMs)
            .start()
        from.animate()
            .alpha(0f)
            .setDuration(crossfadeMs)
            .withEndAction {
                stopSkeletonAnimation()
                hide(from)
                from.alpha = 1f
                skeletonVisible = false
            }
            .start()
    }

    private fun hasContentOnScreen(): Boolean {
        return content.isVisible &&
            emptyView?.isVisible != true &&
            errorView?.isVisible != true
    }

    private fun announceLoadingOnce() {
        if (announcedLoading) return
        announcedLoading = true
        skeleton.announceForAccessibility(host.context.getString(R.string.shimmer_loading))
    }

    private fun startSkeletonAnimation() {
        (skeleton as? ShimmerLayout)?.startShimmer()
    }

    private fun stopSkeletonAnimation() {
        (skeleton as? ShimmerLayout)?.stopShimmer()
    }

    private fun hide(view: View?) {
        view ?: return
        view.animate().cancel()
        view.isVisible = false
    }
}

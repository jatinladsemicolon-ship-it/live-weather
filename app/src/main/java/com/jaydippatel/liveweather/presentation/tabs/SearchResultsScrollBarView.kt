package com.jaydippatel.liveweather.presentation.tabs

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.widget.NestedScrollView
import com.jaydippatel.liveweather.R

class SearchResultsScrollBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.primary)
        style = Paint.Style.FILL
    }
    private val thumbRect = RectF()
    private val density = resources.displayMetrics.density
    private val thumbWidthPx = 6f * density
    private val thumbHeightPx = 24f * density
    private val thumbRadiusPx = 3f * density
    private val verticalInsetPx = 6f * density
    private val endInsetPx = 3f * density
    private val hideRunnable = Runnable { fadeOut() }

    private var scrollView: NestedScrollView? = null

    init {
        isClickable = false
        isFocusable = false
        alpha = 0f
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun attach(target: NestedScrollView) {
        scrollView = target
        target.setOnScrollChangeListener { _, _, _, _, _ ->
            invalidate()
            showTemporarily()
        }
        target.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> invalidate() }
        target.getChildAt(0)?.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            invalidate()
        }
    }

    fun showTemporarily() {
        if (!canScroll()) {
            hideImmediately()
            return
        }
        animate().cancel()
        removeCallbacks(hideRunnable)
        animate().alpha(1f).setDuration(FADE_IN_MS).start()
        postDelayed(hideRunnable, HIDE_DELAY_MS)
    }

    fun hideImmediately() {
        animate().cancel()
        removeCallbacks(hideRunnable)
        alpha = 0f
    }

    override fun onDetachedFromWindow() {
        hideImmediately()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!updateThumbRect()) return
        canvas.drawRoundRect(thumbRect, thumbRadiusPx, thumbRadiusPx, thumbPaint)
    }

    private fun fadeOut() {
        animate().cancel()
        animate()
            .alpha(0f)
            .setDuration(FADE_OUT_MS)
            .setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    animate().setListener(null)
                }
            })
            .start()
    }

    private fun updateThumbRect(): Boolean {
        if (!canScroll() || height <= 0) {
            thumbRect.setEmpty()
            return false
        }
        val travel = thumbTravel()
        val range = scrollRange()
        val scrollY = scrollView?.scrollY ?: 0
        val ratio = if (range == 0) 0f else scrollY.toFloat() / range.toFloat()
        val top = verticalInsetPx + (ratio * travel)
        val right = width - endInsetPx
        thumbRect.set(right - thumbWidthPx, top, right, top + thumbHeightPx)
        return true
    }

    private fun canScroll(): Boolean = scrollRange() > 0 && height > thumbHeightPx

    private fun scrollRange(): Int {
        val target = scrollView ?: return 0
        val contentHeight = target.getChildAt(0)?.height ?: 0
        return (contentHeight - target.height).coerceAtLeast(0)
    }

    private fun thumbTravel(): Float {
        return (height - thumbHeightPx - (verticalInsetPx * 2f)).coerceAtLeast(0f)
    }

    private companion object {
        const val FADE_IN_MS = 120L
        const val FADE_OUT_MS = 220L
        const val HIDE_DELAY_MS = 900L
    }
}

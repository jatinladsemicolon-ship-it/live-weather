package com.jaydippatel.liveweather.presentation.tabs

import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.TransitionDrawable
import android.transition.ChangeBounds
import android.transition.Fade
import android.transition.TransitionManager
import android.transition.TransitionSet
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.R as AppR
import com.jaydippatel.liveweather.databinding.ViewCustomTabIndicatorBinding

class CustomTabIndicatorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val binding: ViewCustomTabIndicatorBinding =
        ViewCustomTabIndicatorBinding.inflate(LayoutInflater.from(context), this, true)

    var onTabClicked: ((Int) -> Unit)? = null

    private val dots = listOf(binding.ivDot1, binding.ivDot2, binding.ivDot3)
    private val labels = listOf(binding.tvLabel1, binding.tvLabel2, binding.tvLabel3)

    /** Width kept between two page labels when the hint segment between them is hidden. */
    private val collapsedSegmentWidthPx =
        (COLLAPSED_SEGMENT_WIDTH_DP * resources.displayMetrics.density).toInt()

    private val easing = PathInterpolator(0.4f, 0f, 0.2f, 1f)

    /** Slides the page labels and fades hint segments in/out when the layout changes. */
    private val layoutTransition = TransitionSet().apply {
        ordering = TransitionSet.ORDERING_TOGETHER
        addTransition(ChangeBounds())
        addTransition(Fade())
        duration = ANIM_DURATION_MS
        interpolator = easing
    }

    private var currentPage = NO_PAGE
    private val labelColorAnimators = arrayOfNulls<ObjectAnimator>(3)
    private val hintArrowRes = IntArray(2)
    private val hintTextRes = IntArray(2)

    init {
        binding.layoutTab1.setOnClickListener { onTabClicked?.invoke(0) }
        binding.layoutTab2.setOnClickListener { onTabClicked?.invoke(1) }
        binding.layoutTab3.setOnClickListener { onTabClicked?.invoke(2) }
        setCurrentPage(0)
    }

    fun setCurrentPage(position: Int) {
        if (position !in 0..2 || position == currentPage) return

        val previous = currentPage
        currentPage = position
        // First bind (and binds before the view is on screen) are applied instantly.
        val animate = previous != NO_PAGE && isAttachedToWindow && isLaidOut

        val textColorActive = ContextCompat.getColor(context, R.color.text)
        val textColorSub = ContextCompat.getColor(context, R.color.sub_text)

        if (animate) {
            TransitionManager.beginDelayedTransition(binding.rootIndicator, layoutTransition)
        }

        dots.forEachIndexed { index, dot ->
            val changed = (index == position) != (index == previous)
            bindDot(dot, selected = index == position, animate = animate && changed)
        }
        labels.forEachIndexed { index, label ->
            val changed = (index == position) != (index == previous)
            bindLabelColor(
                index, label,
                if (index == position) textColorActive else textColorSub,
                animate = animate && changed
            )
        }

        // Segment 1 sits between page 1 & 2, segment 2 between page 2 & 3.
        setSegmentVisible(binding.layoutSegment1, visible = position != 2)
        setSegmentVisible(binding.layoutSegment2, visible = position != 0)

        // A hint that stays on screen swaps its arrow/text with a quick cross-fade.
        val seg1WasVisible = previous != NO_PAGE && previous != 2
        val seg2WasVisible = previous != NO_PAGE && previous != 0

        when (position) {
            0 -> bindHint(
                0, binding.ivArrow1, binding.tvSwipe1,
                AppR.drawable.ic_tab_arrow_right, R.string.swipe_to_page_2,
                crossfade = animate && seg1WasVisible
            )
            1 -> {
                bindHint(
                    0, binding.ivArrow1, binding.tvSwipe1,
                    AppR.drawable.ic_tab_arrow_left, R.string.swipe_to_page_1,
                    crossfade = animate && seg1WasVisible
                )
                bindHint(
                    1, binding.ivArrow2, binding.tvSwipe2,
                    AppR.drawable.ic_tab_arrow_right, R.string.swipe_to_page_3,
                    crossfade = animate && seg2WasVisible
                )
            }
            2 -> bindHint(
                1, binding.ivArrow2, binding.tvSwipe2,
                AppR.drawable.ic_tab_arrow_left, R.string.swipe_to_page_2,
                crossfade = animate && seg2WasVisible
            )
        }
    }

    /**
     * All dots reserve the same 10dp slot so labels stay on one baseline;
     * the unselected dot is scaled down to its 8dp look instead of being smaller in layout.
     */
    private fun bindDot(dot: ImageView, selected: Boolean, animate: Boolean) {
        val targetRes =
            if (selected) AppR.drawable.ic_dot_selected else AppR.drawable.ic_dot_unselected
        val fromRes =
            if (selected) AppR.drawable.ic_dot_unselected else AppR.drawable.ic_dot_selected
        val targetScale = if (selected) 1f else UNSELECTED_DOT_SCALE

        dot.animate().cancel()
        if (!animate) {
            dot.setBackgroundResource(targetRes)
            dot.scaleX = targetScale
            dot.scaleY = targetScale
            return
        }

        val from: Drawable? = ContextCompat.getDrawable(context, fromRes)
        val to: Drawable? = ContextCompat.getDrawable(context, targetRes)
        if (from != null && to != null) {
            dot.background = TransitionDrawable(arrayOf(from, to)).apply {
                startTransition(ANIM_DURATION_MS.toInt())
            }
        } else {
            dot.setBackgroundResource(targetRes)
        }
        dot.animate()
            .scaleX(targetScale)
            .scaleY(targetScale)
            .setDuration(ANIM_DURATION_MS)
            .setInterpolator(easing)
            .start()
    }

    private fun bindLabelColor(index: Int, label: TextView, color: Int, animate: Boolean) {
        labelColorAnimators[index]?.cancel()
        labelColorAnimators[index] = null
        if (!animate) {
            label.setTextColor(color)
            return
        }
        labelColorAnimators[index] =
            ObjectAnimator.ofArgb(label, "textColor", label.currentTextColor, color).apply {
                duration = ANIM_DURATION_MS
                interpolator = easing
                start()
            }
    }

    /**
     * A hidden segment keeps a small fixed width instead of being GONE, so the two page
     * labels next to it keep a gap rather than collapsing together.
     */
    private fun setSegmentVisible(segment: LinearLayout, visible: Boolean) {
        val params = segment.layoutParams as LayoutParams
        params.width = if (visible) 0 else collapsedSegmentWidthPx
        params.weight = if (visible) 1f else 0f
        segment.layoutParams = params
        for (i in 0 until segment.childCount) {
            segment.getChildAt(i).visibility = if (visible) VISIBLE else GONE
        }
    }

    private fun bindHint(
        index: Int,
        arrow: ImageView,
        label: TextView,
        @DrawableRes arrowRes: Int,
        @StringRes textRes: Int,
        crossfade: Boolean
    ) {
        val changed = hintArrowRes[index] != arrowRes || hintTextRes[index] != textRes
        hintArrowRes[index] = arrowRes
        hintTextRes[index] = textRes

        arrow.animate().cancel()
        label.animate().cancel()

        if (crossfade && changed) {
            fadeSwap(arrow) { arrow.setImageResource(arrowRes) }
            fadeSwap(label) { label.text = context.getString(textRes) }
        } else {
            arrow.alpha = 1f
            label.alpha = 1f
            arrow.setImageResource(arrowRes)
            label.text = context.getString(textRes)
        }
    }

    private fun fadeSwap(view: View, swap: () -> Unit) {
        view.animate()
            .alpha(0f)
            .setDuration(HINT_FADE_OUT_MS)
            .withEndAction {
                swap()
                view.animate().alpha(1f).setDuration(HINT_FADE_IN_MS).start()
            }
            .start()
    }

    private companion object {
        const val NO_PAGE = -1
        const val COLLAPSED_SEGMENT_WIDTH_DP = 16
        const val UNSELECTED_DOT_SCALE = 0.8f
        const val ANIM_DURATION_MS = 250L
        const val HINT_FADE_OUT_MS = 90L
        const val HINT_FADE_IN_MS = 160L
    }
}
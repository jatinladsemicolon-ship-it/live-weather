package com.jaydippatel.liveweather.presentation.tabs

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import androidx.viewpager2.widget.ViewPager2
import androidx.viewpager2.widget.ViewPager2.ORIENTATION_HORIZONTAL
import kotlin.math.absoluteValue
import kotlin.math.sign

/**
 * Wrap a ViewPager2 that lives inside another ViewPager2 (same orientation).
 *
 * Without this, the outer pager (launcher home <-> right drawer) intercepts every
 * horizontal drag, so the inner pager (Dialer / Quick Action / Tools) never scrolls.
 * This host lets the inner pager keep the gesture while it can still scroll in the drag
 * direction, and hands the gesture back to the outer pager at the inner pager's edges.
 */
class NestedScrollableHost @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var initialX = 0f
    private var initialY = 0f

    private val parentViewPager: ViewPager2?
        get() {
            var v: View? = parent as? View
            while (v != null && v !is ViewPager2) v = v.parent as? View
            return v as? ViewPager2
        }

    private val child: View? get() = if (childCount > 0) getChildAt(0) else null

    private fun canChildScroll(orientation: Int, delta: Float): Boolean {
        val direction = -delta.sign.toInt()
        return when (orientation) {
            ORIENTATION_HORIZONTAL -> child?.canScrollHorizontally(direction) ?: false
            else -> child?.canScrollVertically(direction) ?: false
        }
    }

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        handleInterceptTouchEvent(e)
        return super.onInterceptTouchEvent(e)
    }

    private fun handleInterceptTouchEvent(e: MotionEvent) {
        val orientation = parentViewPager?.orientation ?: return

        // Nothing to do if the child can't scroll in either direction.
        if (!canChildScroll(orientation, -1f) && !canChildScroll(orientation, 1f)) return

        if (e.action == MotionEvent.ACTION_DOWN) {
            initialX = e.x
            initialY = e.y
            parent.requestDisallowInterceptTouchEvent(true)
        } else if (e.action == MotionEvent.ACTION_MOVE) {
            val dx = e.x - initialX
            val dy = e.y - initialY
            val isVpHorizontal = orientation == ORIENTATION_HORIZONTAL

            // ViewPager2's touch slop is about 2x the child's.
            val scaledDx = dx.absoluteValue * if (isVpHorizontal) .5f else 1f
            val scaledDy = dy.absoluteValue * if (isVpHorizontal) 1f else .5f

            if (scaledDx > touchSlop || scaledDy > touchSlop) {
                if (isVpHorizontal == (scaledDy > scaledDx)) {
                    // Perpendicular gesture: let every parent handle it.
                    parent.requestDisallowInterceptTouchEvent(false)
                } else {
                    // Parallel gesture: keep it only while the child can still scroll that way.
                    parent.requestDisallowInterceptTouchEvent(
                        canChildScroll(orientation, if (isVpHorizontal) dx else dy)
                    )
                }
            }
        }
    }
}

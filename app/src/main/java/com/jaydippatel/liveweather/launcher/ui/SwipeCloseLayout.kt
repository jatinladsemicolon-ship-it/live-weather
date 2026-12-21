package com.jaydippatel.liveweather.launcher.ui

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * Container layout that intercepts horizontal swipe gestures to close an overlaid
 * screen (such as [com.jaydippatel.liveweather.launcher.ui.main.MainFragment]) back to the home desktop.
 * Adapts dynamically to LTR and RTL layout directions.
 */
class SwipeCloseLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    var onSwipeClose: (() -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val closeDistance = (touchSlop * 5).toFloat()
    private val isRtl: Boolean
        get() = context.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL

    private var downX = 0f
    private var downY = 0f
    private var closing = false

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.rawX
                downY = ev.rawY
                closing = false
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.rawX - downX
                val dy = ev.rawY - downY
                if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                    val isSwipeCloseDir = if (isRtl) dx > 0 else dx < 0
                    if (isSwipeCloseDir && abs(dx) > abs(dy)) {
                        closing = true
                        parent?.requestDisallowInterceptTouchEvent(true)
                        val reachedDistance = if (isRtl) dx >= closeDistance else dx <= -closeDistance
                        if (reachedDistance) {
                            closing = false
                            onSwipeClose?.invoke()
                        }
                        return true
                    }
                    val isOppositeDir = if (isRtl) dx < 0 else dx > 0
                    if (isOppositeDir && abs(dx) > abs(dy)) {
                        parent?.requestDisallowInterceptTouchEvent(false)
                    }
                }
            }
        }
        return closing
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE,
            MotionEvent.ACTION_UP -> {
                val dx = ev.rawX - downX
                val dy = abs(ev.rawY - downY)
                val reachedDistance = if (isRtl) dx >= closeDistance else dx <= -closeDistance
                if (reachedDistance && abs(dx) > dy) {
                    closing = false
                    onSwipeClose?.invoke()
                    return true
                }
            }
            MotionEvent.ACTION_CANCEL -> closing = false
        }
        return closing || super.onTouchEvent(ev)
    }
}

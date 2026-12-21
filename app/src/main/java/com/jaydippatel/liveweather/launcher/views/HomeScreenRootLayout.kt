package com.jaydippatel.liveweather.launcher.views

import android.content.Context
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.widget.RelativeLayout
import com.jaydippatel.liveweather.launcher.util.AppIconPopupMenu
import com.jaydippatel.liveweather.launcher.util.FolderPopupMenu
import kotlin.math.abs

class HomeScreenRootLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RelativeLayout(context, attrs, defStyleAttr) {

    var onSwipeUp: (() -> Unit)? = null
    var onDoubleTapEmpty: (() -> Unit)? = null
    var onLongPressEmpty: ((rawX: Float, rawY: Float) -> Unit)? = null
    var isEmptyLongPressArea: ((rawX: Float, rawY: Float) -> Boolean)? = null

    private var downX = 0f
    private var downY = 0f
    private var openedThisGesture = false
    private var longPressedThisGesture = false
    private val openDistance = 56f * resources.displayMetrics.density
    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean = true
        override fun onDoubleTap(e: MotionEvent): Boolean {
            onDoubleTapEmpty?.invoke()
            return true
        }

        override fun onLongPress(e: MotionEvent) {
            if (openedThisGesture) return
            if (isEmptyLongPressArea?.invoke(e.rawX, e.rawY) == false) return
            longPressedThisGesture = true
            onLongPressEmpty?.invoke(e.rawX, e.rawY)
        }
    })

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                openedThisGesture = false
                longPressedThisGesture = false
            }
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                tryOpenAllApps(ev.x, ev.y)
            }
            MotionEvent.ACTION_CANCEL -> {
                openedThisGesture = false
                longPressedThisGesture = false
            }
        }
        val handled = super.dispatchTouchEvent(ev)
        if (!handled && ev.actionMasked == MotionEvent.ACTION_DOWN) {
            return true
        }
        return handled
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        return true
    }

    private fun tryOpenAllApps(x: Float, y: Float): Boolean {
        if (openedThisGesture || longPressedThisGesture) return openedThisGesture
        if (HomeScreenGrid.isDragOrLongPressActive ||
            AppIconPopupMenu.isShowing() ||
            FolderPopupMenu.isShowing()
        ) {
            return false
        }
        val dy = downY - y
        val dx = abs(x - downX)
        if (dy >= openDistance && dy > dx) {
            openedThisGesture = true
            onSwipeUp?.invoke()
            return true
        }
        return false
    }
}

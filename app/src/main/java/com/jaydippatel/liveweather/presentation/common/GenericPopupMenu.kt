package com.jaydippatel.liveweather.presentation.common

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.os.SystemClock
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.R
import java.lang.ref.WeakReference

/**
 * Reusable contextual popup menu. Mirrors [com.jaydippatel.liveweather.launcher.util.AppIconPopupMenu]
 * placement and anchor animation UX, while accepting dynamic icon/title/click items.
 */
object GenericPopupMenu {

    private var currentPopup: PopupWindow? = null
    private var anchorAnimator: ObjectAnimator? = null
    private var animatedAnchorRef: WeakReference<View>? = null
    private var lastDismissedAtMs: Long = 0L

    fun isShowing(): Boolean = currentPopup?.isShowing == true

    fun consumeTapIfShowingOrRecent(): Boolean {
        if (isShowing()) {
            dismissCurrent()
            lastDismissedAtMs = 0L
            return true
        }
        if (lastDismissedAtMs > 0L && (SystemClock.uptimeMillis() - lastDismissedAtMs) < 300L) {
            lastDismissedAtMs = 0L
            return true
        }
        return false
    }

    fun dismissCurrent() {
        if (currentPopup != null) {
            lastDismissedAtMs = SystemClock.uptimeMillis()
        }
        stopAnchorAnimation(immediate = true)
        runCatching { currentPopup?.dismiss() }
        currentPopup = null
    }

    fun show(
        anchor: View,
        items: List<PopupMenuItem>,
        animateAnchor: Boolean = true,
        placement: PopupMenuPlacement = PopupMenuPlacement.AROUND_ANCHOR,
        onDismiss: (() -> Unit)? = null
    ) {
        if (items.isEmpty()) return
        dismissCurrent()

        val context = anchor.context
        val inflater = LayoutInflater.from(context)
        val container = inflater.inflate(R.layout.popup_generic_menu, null) as LinearLayout

        val density = context.resources.displayMetrics.density
        val popup = PopupWindow(
            container,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            false
        ).apply {
            elevation = 16f
            isOutsideTouchable = true
            isFocusable = false
            isClippingEnabled = false
            overlapAnchor = false
            animationStyle = android.R.style.Animation_Dialog
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setOnDismissListener {
                currentPopup = null
                lastDismissedAtMs = SystemClock.uptimeMillis()
                stopAnchorAnimation(immediate = false)
                onDismiss?.invoke()
            }
        }
        currentPopup = popup
        if (animateAnchor) {
            startAnchorAnimation(anchor)
        }

        items.forEach { item ->
            val row = inflater.inflate(R.layout.item_generic_popup_menu, container, false)
            val iconView = row.findViewById<ImageView>(R.id.ivIcon)
            val titleView = row.findViewById<TextView>(R.id.tvTitle)

            iconView.setImageResource(item.iconRes)
            if (item.iconTintRes != null) {
                iconView.setColorFilter(ContextCompat.getColor(context, item.iconTintRes))
            } else {
                iconView.clearColorFilter()
            }

            titleView.text = item.title
            if (item.titleColorRes != null) {
                titleView.setTextColor(ContextCompat.getColor(context, item.titleColorRes))
            }

            row.setOnClickListener {
                popup.dismiss()
                item.onClick()
            }
            container.addView(row)
        }

        when (placement) {
            PopupMenuPlacement.AROUND_ANCHOR ->
                showFullyOnScreen(anchor, popup, container, density)

            PopupMenuPlacement.BELOW_ANCHOR_END ->
                showBelowAnchorEnd(anchor, popup, container)
        }
    }

    private fun showBelowAnchorEnd(
        anchor: View,
        popup: PopupWindow,
        content: View
    ) {
        val density = anchor.resources.displayMetrics.density
        val maxWidth = (240 * density).toInt()
        content.measure(
            View.MeasureSpec.makeMeasureSpec(maxWidth, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val popupWidth = content.measuredWidth.coerceAtLeast((200 * density).toInt())
        popup.width = popupWidth
        popup.height = content.measuredHeight

        val horizontalOffset = anchor.width - popupWidth
        val verticalOffset = anchor.resources.getDimensionPixelSize(R.dimen._8sdp)
        popup.showAsDropDown(anchor, horizontalOffset, verticalOffset)
    }

    private fun startAnchorAnimation(anchor: View) {
        stopAnchorAnimation(immediate = true)
        anchor.animate().cancel()
        animatedAnchorRef = WeakReference(anchor)
        val floatDistance = anchor.resources.getDimension(R.dimen._4sdp)
        anchorAnimator = ObjectAnimator.ofPropertyValuesHolder(
            anchor,
            PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, 0f, -floatDistance),
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.06f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.06f)
        ).apply {
            duration = 750L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = PathInterpolator(0.42f, 0f, 0.58f, 1f)
            start()
        }
    }

    private fun stopAnchorAnimation(immediate: Boolean) {
        anchorAnimator?.cancel()
        anchorAnimator = null
        val anchor = animatedAnchorRef?.get()
        animatedAnchorRef = null
        if (anchor != null) {
            if (immediate || !anchor.isAttachedToWindow) {
                anchor.animate().cancel()
                anchor.translationY = 0f
                anchor.scaleX = 1f
                anchor.scaleY = 1f
            } else {
                anchor.animate()
                    .translationY(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(120L)
                    .start()
            }
        }
    }

    private fun showFullyOnScreen(
        anchor: View,
        popup: PopupWindow,
        content: View,
        density: Float
    ) {
        val maxWidth = (240 * density).toInt()
        content.measure(
            View.MeasureSpec.makeMeasureSpec(maxWidth, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val popupWidth = content.measuredWidth.coerceAtLeast((200 * density).toInt())
        val popupHeight = content.measuredHeight
        popup.width = popupWidth
        popup.height = popupHeight

        val location = IntArray(2)
        anchor.getLocationOnScreen(location)
        val anchorInWindow = IntArray(2)
        anchor.getLocationInWindow(anchorInWindow)
        val windowOffsetX = location[0] - anchorInWindow[0]
        val windowOffsetY = location[1] - anchorInWindow[1]

        val screen = Rect()
        val displayRoot = anchor.context.findActivity()?.window?.decorView ?: anchor.rootView
        displayRoot.getWindowVisibleDisplayFrame(screen)
        val margin = (10 * density).toInt()

        var targetScreenX = location[0] + (anchor.width - popupWidth) / 2
        targetScreenX = targetScreenX.coerceIn(
            screen.left + margin,
            (screen.right - popupWidth - margin).coerceAtLeast(screen.left + margin)
        )

        val spaceAbove = location[1] - screen.top
        val spaceBelow = screen.bottom - (location[1] + anchor.height)
        val targetScreenY = if (spaceAbove >= popupHeight + margin) {
            location[1] - popupHeight - margin
        } else if (spaceBelow >= popupHeight + margin) {
            location[1] + anchor.height + margin
        } else {
            (location[1] - popupHeight - margin).coerceAtLeast(screen.top + margin)
        }

        val x = targetScreenX - windowOffsetX
        val y = targetScreenY - windowOffsetY

        try {
            popup.showAtLocation(anchor.rootView, Gravity.NO_GRAVITY, x, y)
        } catch (_: Exception) {
            popup.showAsDropDown(anchor)
        }
    }

    private fun Context.findActivity(): Activity? {
        var current: Context? = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }
}

enum class PopupMenuPlacement {
    AROUND_ANCHOR,
    BELOW_ANCHOR_END
}

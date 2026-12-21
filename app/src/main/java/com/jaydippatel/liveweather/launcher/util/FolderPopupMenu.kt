package com.jaydippatel.liveweather.launcher.util

import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import com.jaydippatel.liveweather.databinding.PopupFolderMenuBinding

object FolderPopupMenu {

    private var currentPopup: PopupWindow? = null

    fun isShowing(): Boolean = currentPopup?.isShowing == true

    fun dismissCurrent() {
        try {
            currentPopup?.dismiss()
        } catch (_: Exception) {
        }
        currentPopup = null
    }

    fun show(
        anchor: View,
        onDeleteFolder: () -> Unit
    ) {
        dismissCurrent()
        val context = anchor.context
        val binding = PopupFolderMenuBinding.inflate(LayoutInflater.from(context))

        val popup = PopupWindow(
            binding.root,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            false
        ).apply {
            elevation = 12f
            isOutsideTouchable = true
            isFocusable = false
            animationStyle = android.R.style.Animation_Dialog
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setOnDismissListener { currentPopup = null }
        }

        currentPopup = popup

        binding.rowAddToHome.setOnClickListener {
            popup.dismiss()
            onDeleteFolder()
        }

        val density = context.resources.displayMetrics.density
        binding.root.measure(
            View.MeasureSpec.makeMeasureSpec((220 * density).toInt(), View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val popupWidth = binding.root.measuredWidth.coerceAtLeast((160 * density).toInt())
        val popupHeight = binding.root.measuredHeight
        popup.width = popupWidth
        popup.height = popupHeight

        val location = IntArray(2)
        anchor.getLocationOnScreen(location)
        val screen = Rect()
        anchor.rootView.getWindowVisibleDisplayFrame(screen)
        val margin = (10 * density).toInt()

        var x = location[0] + (anchor.width - popupWidth) / 2
        x = x.coerceIn(
            screen.left + margin,
            (screen.right - popupWidth - margin).coerceAtLeast(screen.left + margin)
        )

        val spaceAbove = location[1] - screen.top
        val spaceBelow = screen.bottom - (location[1] + anchor.height)
        val y = if (spaceAbove >= popupHeight + margin) {
            location[1] - popupHeight - margin
        } else if (spaceBelow >= popupHeight + margin) {
            location[1] + anchor.height + margin
        } else {
            (location[1] - popupHeight - margin).coerceAtLeast(screen.top + margin)
        }

        try {
            popup.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y)
        } catch (_: Exception) {
            popup.showAsDropDown(anchor)
        }
    }
}

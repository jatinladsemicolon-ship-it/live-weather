package com.jaydippatel.liveweather.launcher.util

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Applies system bar and display cutout insets as additional padding on top of
 * the view's existing XML padding.
 */
fun View.applySystemBarPadding(
    applyLeft: Boolean = true,
    applyTop: Boolean = true,
    applyRight: Boolean = true,
    applyBottom: Boolean = true
) {
    val baseLeft = paddingLeft
    val baseTop = paddingTop
    val baseRight = paddingRight
    val baseBottom = paddingBottom

    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val bars = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        view.setPadding(
            if (applyLeft) baseLeft + bars.left else baseLeft,
            if (applyTop) baseTop + bars.top else baseTop,
            if (applyRight) baseRight + bars.right else baseRight,
            if (applyBottom) baseBottom + bars.bottom else baseBottom
        )
        insets
    }
    ViewCompat.requestApplyInsets(this)
}

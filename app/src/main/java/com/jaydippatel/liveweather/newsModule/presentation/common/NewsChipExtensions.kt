package com.jaydippatel.liveweather.newsModule.presentation.common

import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes

fun TextView.animateChipSelection(
    @DrawableRes backgroundRes: Int,
    @ColorInt textColor: Int,
    animate: Boolean,
    fadeOutAlpha: Float = 0.35f,
    fadeOutDurationMs: Long = 90L,
    fadeInDurationMs: Long = 160L
) {
    animate().cancel()
    if (!animate) {
        setBackgroundResource(backgroundRes)
        setTextColor(textColor)
        alpha = 1f
        return
    }
    animate()
        .alpha(fadeOutAlpha)
        .setDuration(fadeOutDurationMs)
        .withEndAction {
            setBackgroundResource(backgroundRes)
            setTextColor(textColor)
            animate()
                .alpha(1f)
                .setDuration(fadeInDurationMs)
                .start()
        }
        .start()
}

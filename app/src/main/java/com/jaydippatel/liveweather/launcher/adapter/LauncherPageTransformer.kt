package com.jaydippatel.liveweather.launcher.adapter

import android.view.View
import androidx.viewpager2.widget.ViewPager2

/**
 * Page transformer for the launcher ViewPager2.
 * Applies scale and alpha transitions between Desktop (Page 0) and AppFolder (Page 1).
 */
class LauncherPageTransformer : ViewPager2.PageTransformer {
    override fun transformPage(page: View, position: Float) {
        page.apply {
            val absPos = kotlin.math.abs(position)
            when {
                position < -1 -> { // [-∞, -1)
                    alpha = 0f
                    scaleX = 1f
                    scaleY = 1f
                }
                position <= 1 -> { // [-1, 1]
                    alpha = 1f - absPos * 0.3f
                    scaleX = 1f - absPos * 0.15f
                    scaleY = 1f - absPos * 0.15f
                }
                else -> { // (1, +∞]
                    alpha = 0f
                    scaleX = 1f
                    scaleY = 1f
                }
            }
        }
    }
}

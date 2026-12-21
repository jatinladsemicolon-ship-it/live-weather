package com.jaydippatel.liveweather.launcher.model

import android.graphics.drawable.Drawable

/**
 * Represents an installed application on the device.
 */
data class AppItem(
    val label: String,
    val packageName: String,
    val icon: Drawable,
    val categoryName: String = "Other"
)

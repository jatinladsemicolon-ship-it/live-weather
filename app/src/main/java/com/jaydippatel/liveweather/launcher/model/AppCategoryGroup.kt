package com.jaydippatel.liveweather.launcher.model

/**
 * Represents a category folder in the app library (e.g., Social, Games, Productivity).
 */
data class AppCategoryGroup(
    val categoryName: String,
    val iconResId: Int,
    val apps: List<AppItem>
)

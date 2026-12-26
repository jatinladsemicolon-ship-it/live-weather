package com.jaydippatel.liveweather.recentAppsModule.domain.model

data class RecentAppEntry(
    val packageName: String,
    val lastOpenedTime: Long
)

data class RecentApp(
    val packageName: String,
    val lastOpenedTime: Long
)

data class RecentAppsLoad(
    val apps: List<RecentApp>,
    val usageAccessGranted: Boolean
)

package com.jaydippatel.liveweather.recentAppsModule.presentation

import android.graphics.drawable.Drawable

data class RecentAppUi(
    val packageName: String,
    val label: String,
    val icon: Drawable,
    val lastOpenedTime: Long
)

data class RecentAppsUiState(
    val isLoading: Boolean = true,
    val apps: List<RecentAppUi> = emptyList(),
    val usageAccessGranted: Boolean = false
) {
    val isEmpty: Boolean get() = !isLoading && apps.isEmpty()
    val showUsageAccessPrompt: Boolean get() = !usageAccessGranted
}

sealed interface RecentAppsEvent {
    data object CloseScreen : RecentAppsEvent
    data object OpenAllApps : RecentAppsEvent
    data object OpenHome : RecentAppsEvent
    data object OpenUsageAccessSettings : RecentAppsEvent
    data object LaunchFailed : RecentAppsEvent
}

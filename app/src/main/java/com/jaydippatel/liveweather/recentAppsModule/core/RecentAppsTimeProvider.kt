package com.jaydippatel.liveweather.recentAppsModule.core

import javax.inject.Inject
import javax.inject.Singleton

interface RecentAppsTimeProvider {
    fun nowMillis(): Long
}

@Singleton
class SystemRecentAppsTimeProvider @Inject constructor() : RecentAppsTimeProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

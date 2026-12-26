package com.jaydippatel.liveweather.recentAppsModule.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Inject
import javax.inject.Singleton

interface RecentAppsDispatcherProvider {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
}

@Singleton
class DefaultRecentAppsDispatcherProvider @Inject constructor() : RecentAppsDispatcherProvider {
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}

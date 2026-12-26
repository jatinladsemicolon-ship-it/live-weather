package com.jaydippatel.liveweather.recentAppsModule.di

import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsDispatcherProvider
import com.jaydippatel.liveweather.recentAppsModule.domain.usecase.RecordRecentAppUseCase
import com.jaydippatel.liveweather.recentAppsModule.domain.usecase.RemoveRecentAppUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface RecentAppsEntryPoint {
    fun recordRecentAppUseCase(): RecordRecentAppUseCase
    fun removeRecentAppUseCase(): RemoveRecentAppUseCase
    fun dispatcherProvider(): RecentAppsDispatcherProvider
}

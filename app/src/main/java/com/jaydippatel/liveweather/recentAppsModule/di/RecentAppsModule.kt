package com.jaydippatel.liveweather.recentAppsModule.di

import com.jaydippatel.liveweather.recentAppsModule.core.DefaultRecentAppsDispatcherProvider
import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsDispatcherProvider
import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsTimeProvider
import com.jaydippatel.liveweather.recentAppsModule.core.SystemRecentAppsTimeProvider
import com.jaydippatel.liveweather.recentAppsModule.data.repository.RecentAppsRepositoryImpl
import com.jaydippatel.liveweather.recentAppsModule.domain.repository.RecentAppsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RecentAppsModule {

    @Binds
    @Singleton
    abstract fun bindRecentAppsDispatcherProvider(
        impl: DefaultRecentAppsDispatcherProvider
    ): RecentAppsDispatcherProvider

    @Binds
    @Singleton
    abstract fun bindRecentAppsTimeProvider(
        impl: SystemRecentAppsTimeProvider
    ): RecentAppsTimeProvider

    @Binds
    @Singleton
    abstract fun bindRecentAppsRepository(
        impl: RecentAppsRepositoryImpl
    ): RecentAppsRepository
}

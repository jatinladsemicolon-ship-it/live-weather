package com.jaydippatel.liveweather.newsModule.di

import com.jaydippatel.liveweather.newsModule.core.DefaultNewsDispatcherProvider
import com.jaydippatel.liveweather.newsModule.core.NewsDispatcherProvider
import com.jaydippatel.liveweather.newsModule.data.repository.NewsRepositoryImpl
import com.jaydippatel.liveweather.newsModule.domain.repository.NewsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class NewsModule {

    @Binds
    @Singleton
    abstract fun bindNewsDispatcherProvider(
        impl: DefaultNewsDispatcherProvider
    ): NewsDispatcherProvider

    @Binds
    @Singleton
    abstract fun bindNewsRepository(
        impl: NewsRepositoryImpl
    ): NewsRepository
}

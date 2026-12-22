package com.jaydippatel.liveweather.searchModule.di

import com.jaydippatel.liveweather.searchModule.core.DefaultSearchDispatcherProvider
import com.jaydippatel.liveweather.searchModule.core.SearchDispatcherProvider
import com.jaydippatel.liveweather.searchModule.data.datasource.RoomSearchLocalDataSource
import com.jaydippatel.liveweather.searchModule.data.datasource.SearchLocalDataSource
import com.jaydippatel.liveweather.searchModule.data.repository.SearchContactRepositoryImpl
import com.jaydippatel.liveweather.searchModule.data.repository.SearchConversationRepositoryImpl
import com.jaydippatel.liveweather.searchModule.data.repository.SearchMessageRepositoryImpl
import com.jaydippatel.liveweather.searchModule.data.repository.UnifiedSearchRepositoryImpl
import com.jaydippatel.liveweather.searchModule.domain.repository.SearchContactRepository
import com.jaydippatel.liveweather.searchModule.domain.repository.SearchConversationRepository
import com.jaydippatel.liveweather.searchModule.domain.repository.SearchMessageRepository
import com.jaydippatel.liveweather.searchModule.domain.repository.UnifiedSearchRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SearchModule {

    @Binds
    @Singleton
    abstract fun bindSearchDispatcherProvider(
        impl: DefaultSearchDispatcherProvider
    ): SearchDispatcherProvider

    @Binds
    @Singleton
    abstract fun bindSearchLocalDataSource(
        impl: RoomSearchLocalDataSource
    ): SearchLocalDataSource

    @Binds
    @Singleton
    abstract fun bindSearchContactRepository(
        impl: SearchContactRepositoryImpl
    ): SearchContactRepository

    @Binds
    @Singleton
    abstract fun bindSearchConversationRepository(
        impl: SearchConversationRepositoryImpl
    ): SearchConversationRepository

    @Binds
    @Singleton
    abstract fun bindSearchMessageRepository(
        impl: SearchMessageRepositoryImpl
    ): SearchMessageRepository

    @Binds
    @Singleton
    abstract fun bindUnifiedSearchRepository(
        impl: UnifiedSearchRepositoryImpl
    ): UnifiedSearchRepository
}

package com.jaydippatel.liveweather.contactModule.di

import com.jaydippatel.liveweather.contactModule.core.ContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.core.ContactIdGenerator
import com.jaydippatel.liveweather.contactModule.core.ContactTimeProvider
import com.jaydippatel.liveweather.contactModule.core.DefaultContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.core.SystemContactTimeProvider
import com.jaydippatel.liveweather.contactModule.core.UuidContactIdGenerator
import com.jaydippatel.liveweather.contactModule.data.datasource.ContactLocalDataSource
import com.jaydippatel.liveweather.contactModule.data.datasource.RoomContactLocalDataSource
import com.jaydippatel.liveweather.contactModule.data.preference.DialerSettingsRepositoryImpl
import com.jaydippatel.liveweather.contactModule.data.provider.AndroidCallLogDataSource
import com.jaydippatel.liveweather.contactModule.data.provider.AndroidContactsProviderDataSource
import com.jaydippatel.liveweather.contactModule.data.provider.CallLogProviderDataSource
import com.jaydippatel.liveweather.contactModule.data.provider.ContactsProviderDataSource
import com.jaydippatel.liveweather.contactModule.data.repository.AfterCallRepositoryImpl
import com.jaydippatel.liveweather.contactModule.data.repository.CallBlockRepositoryImpl
import com.jaydippatel.liveweather.contactModule.data.repository.CallLogRepositoryImpl
import com.jaydippatel.liveweather.contactModule.data.repository.ContactCallRepositoryImpl
import com.jaydippatel.liveweather.contactModule.data.repository.ContactRepositoryImpl
import com.jaydippatel.liveweather.contactModule.data.repository.ContactTransferRepositoryImpl
import com.jaydippatel.liveweather.contactModule.data.repository.QuickResponseRepositoryImpl
import com.jaydippatel.liveweather.contactModule.data.repository.RecycleBinRepositoryImpl
import com.jaydippatel.liveweather.contactModule.data.repository.SpeedDialRepositoryImpl
import com.jaydippatel.liveweather.contactModule.domain.repository.AfterCallRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.CallBlockRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.CallLogRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.ContactCallRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.ContactRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.ContactTransferRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.DialerSettingsRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.InCallStateRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.QuickResponseRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.RecycleBinRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.SpeedDialRepository
import com.jaydippatel.liveweather.contactModule.service.InCallStateRepositoryAdapter
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ContactDiModule {

    @Binds
    @Singleton
    abstract fun bindContactDispatcherProvider(
        impl: DefaultContactDispatcherProvider
    ): ContactDispatcherProvider

    @Binds
    @Singleton
    abstract fun bindContactTimeProvider(
        impl: SystemContactTimeProvider
    ): ContactTimeProvider

    @Binds
    @Singleton
    abstract fun bindContactIdGenerator(
        impl: UuidContactIdGenerator
    ): ContactIdGenerator

    @Binds
    @Singleton
    abstract fun bindContactLocalDataSource(
        impl: RoomContactLocalDataSource
    ): ContactLocalDataSource

    @Binds
    @Singleton
    abstract fun bindContactsProviderDataSource(
        impl: AndroidContactsProviderDataSource
    ): ContactsProviderDataSource

    @Binds
    @Singleton
    abstract fun bindCallLogProviderDataSource(
        impl: AndroidCallLogDataSource
    ): CallLogProviderDataSource

    @Binds
    @Singleton
    abstract fun bindContactRepository(impl: ContactRepositoryImpl): ContactRepository

    @Binds
    @Singleton
    abstract fun bindCallLogRepository(impl: CallLogRepositoryImpl): CallLogRepository

    @Binds
    @Singleton
    abstract fun bindSpeedDialRepository(impl: SpeedDialRepositoryImpl): SpeedDialRepository

    @Binds
    @Singleton
    abstract fun bindRecycleBinRepository(impl: RecycleBinRepositoryImpl): RecycleBinRepository

    @Binds
    @Singleton
    abstract fun bindCallBlockRepository(impl: CallBlockRepositoryImpl): CallBlockRepository

    @Binds
    @Singleton
    abstract fun bindQuickResponseRepository(impl: QuickResponseRepositoryImpl): QuickResponseRepository

    @Binds
    @Singleton
    abstract fun bindDialerSettingsRepository(impl: DialerSettingsRepositoryImpl): DialerSettingsRepository

    @Binds
    @Singleton
    abstract fun bindContactTransferRepository(
        impl: ContactTransferRepositoryImpl
    ): ContactTransferRepository

    @Binds
    @Singleton
    abstract fun bindContactCallRepository(
        impl: ContactCallRepositoryImpl
    ): ContactCallRepository

    @Binds
    @Singleton
    abstract fun bindInCallStateRepository(
        impl: InCallStateRepositoryAdapter
    ): InCallStateRepository

    @Binds
    @Singleton
    abstract fun bindAfterCallRepository(
        impl: AfterCallRepositoryImpl
    ): AfterCallRepository
}

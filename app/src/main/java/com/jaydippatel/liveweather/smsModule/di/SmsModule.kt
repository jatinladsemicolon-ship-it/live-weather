package com.jaydippatel.liveweather.smsModule.di

import com.jaydippatel.liveweather.smsModule.core.AndroidAttachmentFileStore
import com.jaydippatel.liveweather.smsModule.core.AndroidConnectivityObserver
import com.jaydippatel.liveweather.smsModule.core.AttachmentFileStore
import com.jaydippatel.liveweather.smsModule.core.ConnectivityObserver
import com.jaydippatel.liveweather.smsModule.core.DefaultDispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.IdGenerator
import com.jaydippatel.liveweather.smsModule.core.SystemTimeProvider
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.core.UuidIdGenerator
import com.jaydippatel.liveweather.smsModule.data.datasource.SmsLocalDataSource
import com.jaydippatel.liveweather.smsModule.data.datasource.RoomSmsLocalDataSource
import com.jaydippatel.liveweather.smsModule.data.preference.SmsSettingsRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.AfterCallReminderRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.BlockedNumberRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.ContactLookupRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.ConversationRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.GroupRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.MessageRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.MessageSenderImpl
import com.jaydippatel.liveweather.smsModule.data.repository.MessageSyncRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.PrivateVaultRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.QuickMessageRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.repository.ScheduledMessageRepositoryImpl
import com.jaydippatel.liveweather.smsModule.data.telephony.AndroidSmsTelephonyDataSource
import com.jaydippatel.liveweather.smsModule.data.telephony.SmsTelephonyDataSource
import com.jaydippatel.liveweather.smsModule.domain.repository.AfterCallReminderRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.BlockedNumberRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.ContactLookupRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.ConversationRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.GroupRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.MessageRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.MessageSender
import com.jaydippatel.liveweather.smsModule.domain.repository.MessageSyncRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.PrivateVaultRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.QuickMessageRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.ScheduledMessageRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.ScheduledSmsScheduler
import com.jaydippatel.liveweather.smsModule.domain.repository.SmsSettingsRepository
import com.jaydippatel.liveweather.smsModule.receiver.ScheduledSmsAlarmScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SmsModule {

    @Binds
    @Singleton
    abstract fun bindDispatcherProvider(impl: DefaultDispatcherProvider): DispatcherProvider

    @Binds
    @Singleton
    abstract fun bindConnectivityObserver(impl: AndroidConnectivityObserver): ConnectivityObserver

    @Binds
    @Singleton
    abstract fun bindTimeProvider(impl: SystemTimeProvider): TimeProvider

    @Binds
    @Singleton
    abstract fun bindIdGenerator(impl: UuidIdGenerator): IdGenerator

    @Binds
    @Singleton
    abstract fun bindAttachmentFileStore(impl: AndroidAttachmentFileStore): AttachmentFileStore

    @Binds
    @Singleton
    abstract fun bindLocalDataSource(impl: RoomSmsLocalDataSource): SmsLocalDataSource

    @Binds
    @Singleton
    abstract fun bindTelephonyDataSource(
        impl: AndroidSmsTelephonyDataSource
    ): SmsTelephonyDataSource

    @Binds
    @Singleton
    abstract fun bindConversationRepository(
        impl: ConversationRepositoryImpl
    ): ConversationRepository

    @Binds
    @Singleton
    abstract fun bindMessageRepository(impl: MessageRepositoryImpl): MessageRepository

    @Binds
    @Singleton
    abstract fun bindMessageSender(impl: MessageSenderImpl): MessageSender

    @Binds
    @Singleton
    abstract fun bindMessageSyncRepository(
        impl: MessageSyncRepositoryImpl
    ): MessageSyncRepository

    @Binds
    @Singleton
    abstract fun bindContactLookupRepository(
        impl: ContactLookupRepositoryImpl
    ): ContactLookupRepository

    @Binds
    @Singleton
    abstract fun bindBlockedNumberRepository(
        impl: BlockedNumberRepositoryImpl
    ): BlockedNumberRepository

    @Binds
    @Singleton
    abstract fun bindScheduledMessageRepository(
        impl: ScheduledMessageRepositoryImpl
    ): ScheduledMessageRepository

    @Binds
    @Singleton
    abstract fun bindScheduledSmsScheduler(
        impl: ScheduledSmsAlarmScheduler
    ): ScheduledSmsScheduler

    @Binds
    @Singleton
    abstract fun bindQuickMessageRepository(
        impl: QuickMessageRepositoryImpl
    ): QuickMessageRepository

    @Binds
    @Singleton
    abstract fun bindGroupRepository(
        impl: GroupRepositoryImpl
    ): GroupRepository

    @Binds
    @Singleton
    abstract fun bindPrivateVaultRepository(
        impl: PrivateVaultRepositoryImpl
    ): PrivateVaultRepository

    @Binds
    @Singleton
    abstract fun bindSmsSettingsRepository(
        impl: SmsSettingsRepositoryImpl
    ): SmsSettingsRepository

    @Binds
    @Singleton
    abstract fun bindAfterCallReminderRepository(
        impl: AfterCallReminderRepositoryImpl
    ): AfterCallReminderRepository
}

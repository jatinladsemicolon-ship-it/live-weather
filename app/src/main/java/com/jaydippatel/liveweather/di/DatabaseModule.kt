package com.jaydippatel.liveweather.di

import android.content.Context
import androidx.room.Room
import com.jaydippatel.liveweather.data.local.AppDatabase
import com.jaydippatel.liveweather.data.local.dao.RecentSearchDao
import com.jaydippatel.liveweather.data.local.dao.SavedCityDao
import com.jaydippatel.liveweather.data.local.dao.WeatherDao
import com.jaydippatel.liveweather.data.local.dao.WeatherForecastCacheDao
import com.jaydippatel.liveweather.calculatorModule.data.dao.CalculatorHistoryDao
import com.jaydippatel.liveweather.contactModule.data.local.dao.BlockedCallNumberDao
import com.jaydippatel.liveweather.contactModule.data.local.dao.ContactDao
import com.jaydippatel.liveweather.contactModule.data.local.dao.QuickCallResponseDao
import com.jaydippatel.liveweather.contactModule.data.local.dao.RecycleBinDao
import com.jaydippatel.liveweather.contactModule.data.local.dao.SpeedDialDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.AfterCallReminderDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.BlockedKeywordDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.BlockedNumberDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.ConversationDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.GroupDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.MessageDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.PrivateVaultDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.QuickMessageDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.ScheduledMessageDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.SyncCursorDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME
        )
            .addMigrations(AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }

    @Provides
    @Singleton
    fun provideWeatherDao(database: AppDatabase): WeatherDao {
        return database.weatherDao()
    }

    @Provides
    @Singleton
    fun provideRecentSearchDao(database: AppDatabase): RecentSearchDao {
        return database.recentSearchDao()
    }

    @Provides
    @Singleton
    fun provideSavedCityDao(database: AppDatabase): SavedCityDao {
        return database.savedCityDao()
    }

    @Provides
    @Singleton
    fun provideWeatherForecastCacheDao(database: AppDatabase): WeatherForecastCacheDao {
        return database.weatherForecastCacheDao()
    }

    @Provides
    @Singleton
    fun provideCalculatorHistoryDao(database: AppDatabase): CalculatorHistoryDao {
        return database.calculatorHistoryDao()
    }

    @Provides
    @Singleton
    fun provideConversationDao(database: AppDatabase): ConversationDao {
        return database.conversationDao()
    }

    @Provides
    @Singleton
    fun provideMessageDao(database: AppDatabase): MessageDao {
        return database.messageDao()
    }

    @Provides
    @Singleton
    fun provideSyncCursorDao(database: AppDatabase): SyncCursorDao {
        return database.syncCursorDao()
    }

    @Provides
    @Singleton
    fun provideBlockedNumberDao(database: AppDatabase): BlockedNumberDao {
        return database.blockedNumberDao()
    }

    @Provides
    @Singleton
    fun provideScheduledMessageDao(database: AppDatabase): ScheduledMessageDao {
        return database.scheduledMessageDao()
    }

    @Provides
    @Singleton
    fun provideQuickMessageDao(database: AppDatabase): QuickMessageDao {
        return database.quickMessageDao()
    }

    @Provides
    @Singleton
    fun provideBlockedKeywordDao(database: AppDatabase): BlockedKeywordDao {
        return database.blockedKeywordDao()
    }

    @Provides
    @Singleton
    fun provideGroupDao(database: AppDatabase): GroupDao {
        return database.groupDao()
    }

    @Provides
    @Singleton
    fun providePrivateVaultDao(database: AppDatabase): PrivateVaultDao {
        return database.privateVaultDao()
    }

    @Provides
    @Singleton
    fun provideContactDao(database: AppDatabase): ContactDao {
        return database.contactDao()
    }

    @Provides
    @Singleton
    fun provideSpeedDialDao(database: AppDatabase): SpeedDialDao {
        return database.speedDialDao()
    }

    @Provides
    @Singleton
    fun provideRecycleBinDao(database: AppDatabase): RecycleBinDao {
        return database.recycleBinDao()
    }

    @Provides
    @Singleton
    fun provideBlockedCallNumberDao(database: AppDatabase): BlockedCallNumberDao {
        return database.blockedCallNumberDao()
    }

    @Provides
    @Singleton
    fun provideQuickCallResponseDao(database: AppDatabase): QuickCallResponseDao {
        return database.quickCallResponseDao()
    }

    @Provides
    @Singleton
    fun provideAfterCallReminderDao(database: AppDatabase): AfterCallReminderDao {
        return database.afterCallReminderDao()
    }
}

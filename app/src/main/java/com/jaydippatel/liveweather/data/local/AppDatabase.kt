package com.jaydippatel.liveweather.data.local

import androidx.room.Database
import androidx.room.migration.Migration
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.jaydippatel.liveweather.data.local.dao.RecentSearchDao
import com.jaydippatel.liveweather.data.local.dao.SavedCityDao
import com.jaydippatel.liveweather.data.local.dao.WeatherDao
import com.jaydippatel.liveweather.data.local.dao.WeatherForecastCacheDao
import com.jaydippatel.liveweather.calculatorModule.data.model.CalculatorHistoryEntity
import com.jaydippatel.liveweather.calculatorModule.data.dao.CalculatorHistoryDao
import com.jaydippatel.liveweather.contactModule.data.local.dao.BlockedCallNumberDao
import com.jaydippatel.liveweather.contactModule.data.local.dao.ContactDao
import com.jaydippatel.liveweather.contactModule.data.local.dao.QuickCallResponseDao
import com.jaydippatel.liveweather.contactModule.data.local.dao.RecycleBinDao
import com.jaydippatel.liveweather.contactModule.data.local.dao.SpeedDialDao
import com.jaydippatel.liveweather.contactModule.data.local.entity.BlockedCallNumberEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.CachedContactEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.QuickCallResponseEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.RecycledContactEntity
import com.jaydippatel.liveweather.contactModule.data.local.entity.SpeedDialEntity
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
import com.jaydippatel.liveweather.smsModule.data.local.entity.AfterCallReminderEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.AttachmentEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.BlockedKeywordEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.BlockedNumberEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.ConversationEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.ConversationParticipantCrossRef
import com.jaydippatel.liveweather.smsModule.data.local.entity.GroupEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.GroupMemberEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.MessageEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.ParticipantEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.PrivateVaultConfigEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.QuickMessageEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.ScheduledMessageEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.SyncCursorEntity
import com.jaydippatel.liveweather.data.local.entity.RecentSearchEntity
import com.jaydippatel.liveweather.data.local.entity.SavedCityEntity
import com.jaydippatel.liveweather.data.local.entity.WeatherEntity
import com.jaydippatel.liveweather.data.local.entity.WeatherForecastCacheEntity

@Database(
    entities = [
        WeatherEntity::class,
        RecentSearchEntity::class,
        SavedCityEntity::class,
        WeatherForecastCacheEntity::class,
        CalculatorHistoryEntity::class,
        ConversationEntity::class,
        ParticipantEntity::class,
        ConversationParticipantCrossRef::class,
        MessageEntity::class,
        AttachmentEntity::class,
        SyncCursorEntity::class,
        BlockedNumberEntity::class,
        ScheduledMessageEntity::class,
        QuickMessageEntity::class,
        BlockedKeywordEntity::class,
        GroupEntity::class,
        GroupMemberEntity::class,
        PrivateVaultConfigEntity::class,
        CachedContactEntity::class,
        SpeedDialEntity::class,
        RecycledContactEntity::class,
        BlockedCallNumberEntity::class,
        QuickCallResponseEntity::class,
        AfterCallReminderEntity::class
    ],
    version = 10,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun weatherDao(): WeatherDao
    abstract fun recentSearchDao(): RecentSearchDao
    abstract fun savedCityDao(): SavedCityDao
    abstract fun weatherForecastCacheDao(): WeatherForecastCacheDao
    abstract fun calculatorHistoryDao(): CalculatorHistoryDao
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun syncCursorDao(): SyncCursorDao
    abstract fun blockedNumberDao(): BlockedNumberDao
    abstract fun scheduledMessageDao(): ScheduledMessageDao
    abstract fun quickMessageDao(): QuickMessageDao
    abstract fun blockedKeywordDao(): BlockedKeywordDao
    abstract fun groupDao(): GroupDao
    abstract fun privateVaultDao(): PrivateVaultDao
    abstract fun contactDao(): ContactDao
    abstract fun speedDialDao(): SpeedDialDao
    abstract fun recycleBinDao(): RecycleBinDao
    abstract fun blockedCallNumberDao(): BlockedCallNumberDao
    abstract fun quickCallResponseDao(): QuickCallResponseDao
    abstract fun afterCallReminderDao(): AfterCallReminderDao

    companion object {
        const val DATABASE_NAME = "live_weather_db"

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS saved_cities (
                        id TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        region TEXT NOT NULL,
                        country TEXT NOT NULL,
                        lat REAL NOT NULL,
                        lon REAL NOT NULL,
                        tzId TEXT NOT NULL,
                        orderIndex INTEGER NOT NULL,
                        isDefault INTEGER NOT NULL,
                        temperatureC INTEGER,
                        conditionText TEXT,
                        conditionIconUrl TEXT,
                        weatherFetchedAt INTEGER
                    )"""
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS weather_forecast_cache (
                        `query` TEXT NOT NULL PRIMARY KEY,
                        weatherJson TEXT NOT NULL,
                        cachedAt INTEGER NOT NULL
                    )"""
                )
            }
        }
    }
}

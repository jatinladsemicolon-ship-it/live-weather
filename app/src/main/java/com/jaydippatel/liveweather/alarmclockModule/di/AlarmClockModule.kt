package com.jaydippatel.liveweather.alarmclockModule.di

import com.jaydippatel.liveweather.alarmclockModule.data.repository.AlarmRepositoryImpl
import com.jaydippatel.liveweather.alarmclockModule.data.repository.AlarmSettingsRepositoryImpl
import com.jaydippatel.liveweather.alarmclockModule.data.repository.WorldClockRepositoryImpl
import com.jaydippatel.liveweather.alarmclockModule.data.scheduler.AndroidAlarmScheduler
import com.jaydippatel.liveweather.alarmclockModule.domain.repository.AlarmRepository
import com.jaydippatel.liveweather.alarmclockModule.domain.repository.AlarmSettingsRepository
import com.jaydippatel.liveweather.alarmclockModule.domain.repository.WorldClockRepository
import com.jaydippatel.liveweather.alarmclockModule.domain.scheduler.AlarmScheduler
import com.jaydippatel.liveweather.alarmclockModule.voice.data.parser.EntityAlarmParser
import com.jaydippatel.liveweather.alarmclockModule.voice.data.stt.AndroidStt
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.SpeechToText
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.VoiceAlarmParser
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AlarmClockModule {

    @Binds
    @Singleton
    abstract fun bindWorldClockRepository(
        impl: WorldClockRepositoryImpl
    ): WorldClockRepository

    @Binds
    @Singleton
    abstract fun bindAlarmRepository(
        impl: AlarmRepositoryImpl
    ): AlarmRepository

    @Binds
    @Singleton
    abstract fun bindAlarmSettingsRepository(
        impl: AlarmSettingsRepositoryImpl
    ): AlarmSettingsRepository

    @Binds
    @Singleton
    abstract fun bindAlarmScheduler(
        impl: AndroidAlarmScheduler
    ): AlarmScheduler

    @Binds
    @Singleton
    abstract fun bindVoiceAlarmParser(
        impl: EntityAlarmParser
    ): VoiceAlarmParser

    @Binds
    @Singleton
    abstract fun bindSpeechToText(
        impl: AndroidStt
    ): SpeechToText
}

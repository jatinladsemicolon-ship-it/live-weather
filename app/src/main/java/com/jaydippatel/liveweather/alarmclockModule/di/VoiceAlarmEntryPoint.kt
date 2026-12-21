package com.jaydippatel.liveweather.alarmclockModule.di

import com.jaydippatel.liveweather.alarmclockModule.voice.domain.SpeechToText
import com.jaydippatel.liveweather.alarmclockModule.voice.presentation.VoiceAlarmCoordinator
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface VoiceAlarmEntryPoint {
    fun speechToText(): SpeechToText
    fun voiceAlarmCoordinator(): VoiceAlarmCoordinator
}

package com.jaydippatel.liveweather.alarmclockModule.voice.domain

interface VoiceAlarmParser {
    fun parse(text: String): AlarmDraft
}

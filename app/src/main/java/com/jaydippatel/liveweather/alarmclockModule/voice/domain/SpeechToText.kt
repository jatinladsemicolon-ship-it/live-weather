package com.jaydippatel.liveweather.alarmclockModule.voice.domain

import android.content.Intent

interface SpeechToText {
    fun createListenIntent(locale: String): Intent?
}

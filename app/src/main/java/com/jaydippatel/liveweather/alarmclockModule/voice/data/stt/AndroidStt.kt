package com.jaydippatel.liveweather.alarmclockModule.voice.data.stt

import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.SpeechToText
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidStt @Inject constructor(
    @ApplicationContext private val context: Context
) : SpeechToText {

    override fun createListenIntent(locale: String): Intent? {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        val canResolve = intent.resolveActivity(context.packageManager) != null
        return intent.takeIf { canResolve }
    }
}

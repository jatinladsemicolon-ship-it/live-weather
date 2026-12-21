package com.jaydippatel.liveweather.alarmclockModule.presentation.ringing

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm

class AlarmRingPlayer {

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    fun start(context: Context, uriString: String, vibrate: Boolean) {
        val appContext = context.applicationContext ?: context
        stop()
        if (uriString != Alarm.SILENT_URI) {
            val parsed = uriString.takeIf { it.isNotBlank() }
                ?.let { runCatching { Uri.parse(it) }.getOrNull() }
            val fallback = Uri.parse("android.resource://${appContext.packageName}/${R.raw.alarm}")
            if (!playUri(appContext, parsed ?: fallback)) playRawFallback(appContext)
        }
        if (vibrate) startVibration(appContext)
    }

    fun stop() {
        mediaPlayer?.run {
            runCatching { if (isPlaying) stop() }
            release()
        }
        mediaPlayer = null
        vibrator?.cancel()
        vibrator = null
    }

    private fun playUri(appContext: Context, uri: Uri): Boolean {
        return try {
            mediaPlayer = MediaPlayer().apply {
                setDataSource(appContext, uri)
                setAudioAttributes(alarmAttributes())
                isLooping = true
                prepare()
                start()
            }
            true
        } catch (_: Exception) {
            mediaPlayer?.release()
            mediaPlayer = null
            false
        }
    }

    private fun playRawFallback(appContext: Context) {
        try {
            mediaPlayer = MediaPlayer().apply {
                val afd = appContext.resources.openRawResourceFd(R.raw.alarm)
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                setAudioAttributes(alarmAttributes())
                isLooping = true
                prepare()
                start()
            }
        } catch (_: Exception) {
            mediaPlayer?.release()
            mediaPlayer = null
        }
    }

    private fun startVibration(appContext: Context) {
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        val pattern = longArrayOf(0, 700, 350, 700, 700)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(pattern, 0)
        }
    }

    private fun alarmAttributes(): AudioAttributes {
        return AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }
}

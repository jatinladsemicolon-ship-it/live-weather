package com.jaydippatel.liveweather.alarmclockModule.data.datasource

import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.liveweather.alarmclockModule.domain.model.AlarmSound
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmCustomSoundDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appPreferences: AppPreferences,
    private val gson: Gson
) {
    private val listType = object : TypeToken<List<AlarmSound>>() {}.type

    suspend fun getCustomSounds(): List<AlarmSound> {
        val json = appPreferences.getString(KEY_CUSTOM_SOUNDS, "").first()
        if (json.isBlank()) return emptyList()
        return runCatching {
            gson.fromJson<List<AlarmSound>>(json, listType).orEmpty()
        }.getOrDefault(emptyList())
    }

    suspend fun import(source: Uri, displayName: String): AlarmSound {
        val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
        val ext = extensionFor(source, displayName)
        val file = File(dir, "custom_${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(source)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: error("unreadable")
        val sound = AlarmSound(
            name = displayName.ifBlank { file.nameWithoutExtension },
            uri = Uri.fromFile(file).toString()
        )
        save(getCustomSounds() + sound)
        return sound
    }

    private suspend fun save(sounds: List<AlarmSound>) {
        appPreferences.putString(KEY_CUSTOM_SOUNDS, gson.toJson(sounds))
    }

    private fun extensionFor(uri: Uri, displayName: String): String {
        val fromName = displayName.substringAfterLast('.', missingDelimiterValue = "")
            .lowercase()
            .takeIf { it.length in 2..4 }
        if (fromName != null) return fromName
        val mime = context.contentResolver.getType(uri).orEmpty()
        return when {
            "mpeg" in mime || "mp3" in mime -> "mp3"
            "wav" in mime -> "wav"
            "ogg" in mime -> "ogg"
            "aac" in mime || "mp4" in mime -> "m4a"
            else -> "mp3"
        }
    }

    private companion object {
        const val KEY_CUSTOM_SOUNDS = "alarm_custom_sounds"
        const val DIR_NAME = "alarm_sounds"
    }
}

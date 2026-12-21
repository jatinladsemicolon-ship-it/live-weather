package com.jaydippatel.liveweather.alarmclockModule.voice.presentation

import android.content.Context
import android.content.Intent
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.AlarmDraft
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.VoiceAlarmParser
import javax.inject.Inject

class VoiceAlarmCoordinator @Inject constructor(
    private val parser: VoiceAlarmParser,
    private val mapper: AlarmDraftMapper
) {
    fun parseToEditIntent(context: Context, transcript: String): VoiceEditResult {
        val draft = parser.parse(transcript)
        val unclear = draft.hour == null || draft.confidence < AlarmDraftMapper.CONFIDENCE_THRESHOLD
        val mappedDraft = if (unclear) AlarmDraft(confidence = draft.confidence) else draft
        return VoiceEditResult(
            intent = mapper.toEditIntent(context, mappedDraft),
            showDidntCatch = unclear
        )
    }

    data class VoiceEditResult(
        val intent: Intent,
        val showDidntCatch: Boolean
    )
}

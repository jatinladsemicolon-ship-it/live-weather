package com.jaydippatel.liveweather.alarmclockModule.voice

import com.jaydippatel.liveweather.alarmclockModule.voice.data.parser.EntityAlarmParser
import com.jaydippatel.liveweather.alarmclockModule.voice.data.parser.LanguageDetector
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.AmPm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import org.junit.Test

class EntityAlarmParserTest {

    private val parser = EntityAlarmParser(LanguageDetector())

    @Test
    fun digitsWithColonAndAm() {
        val draft = parser.parse("set alarm at 7:30 am")
        assertEquals(7, draft.hour)
        assertEquals(30, draft.minute)
        assertEquals(AmPm.AM, draft.amPm)
        assertTrue(draft.confidence >= 0.8f)
    }

    @Test
    fun reverseOrderTimeThenAlarm() {
        val draft = parser.parse("7 30 alarm")
        assertEquals(7, draft.hour)
        assertEquals(30, draft.minute)
    }

    @Test
    fun tomorrowRelative() {
        val draft = parser.parse("tomorrow 6 am")
        assertEquals(6, draft.hour)
        assertEquals(0, draft.minute)
        assertEquals(AmPm.AM, draft.amPm)
        assertTrue(draft.isTomorrow)
    }

    @Test
    fun spokenNumbers() {
        val draft = parser.parse("wake me at seven thirty pm")
        assertEquals(7, draft.hour)
        assertEquals(30, draft.minute)
        assertEquals(AmPm.PM, draft.amPm)
    }

    @Test
    fun missingTimeHasLowConfidence() {
        val draft = parser.parse("set an alarm please")
        assertNull(draft.hour)
        assertTrue(draft.confidence < 0.5f)
    }

    @Test
    fun hindiKalSubah() {
        val draft = parser.parse("कल सुबह 7 बजे")
        assertEquals(7, draft.hour)
        assertEquals(AmPm.AM, draft.amPm)
        assertTrue(draft.isTomorrow)
    }

    @Test
    fun hinglishRoz() {
        val draft = parser.parse("roz 6 baje")
        assertEquals(6, draft.hour)
        assertEquals(Alarm.EVERY_DAY, draft.repeatDays)
    }

    @Test
    fun compactDigits() {
        val draft = parser.parse("alarm 730 pm")
        assertEquals(7, draft.hour)
        assertEquals(30, draft.minute)
        assertEquals(AmPm.PM, draft.amPm)
    }

    @Test
    fun dottedPmFromSpeech() {
        val draft = parser.parse("set alarm at 7:30 p.m.")
        assertEquals(7, draft.hour)
        assertEquals(30, draft.minute)
        assertEquals(AmPm.PM, draft.amPm)
    }

    @Test
    fun attachedPm() {
        val draft = parser.parse("alarm 7pm")
        assertEquals(7, draft.hour)
        assertEquals(AmPm.PM, draft.amPm)
    }

    @Test
    fun inTheEvening() {
        val draft = parser.parse("set alarm for 6 in the evening")
        assertEquals(6, draft.hour)
        assertEquals(AmPm.PM, draft.amPm)
    }
}

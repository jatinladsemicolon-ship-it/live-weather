package com.jaydippatel.liveweather.alarmclockModule.presentation.shell

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.viewpager2.widget.ViewPager2
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.alarmclockModule.di.VoiceAlarmEntryPoint
import com.jaydippatel.liveweather.alarmclockModule.presentation.editalarm.EditAlarmActivity
import com.jaydippatel.liveweather.alarmclockModule.presentation.selectcity.SelectCityActivity
import com.jaydippatel.liveweather.alarmclockModule.presentation.settings.AlarmSettingsActivity
import com.jaydippatel.liveweather.databinding.ActivityAlarmClockBinding
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors
import java.util.Locale

@AndroidEntryPoint
class AlarmClockActivity : BaseActivity<ActivityAlarmClockBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityAlarmClockBinding
        get() = ActivityAlarmClockBinding::inflate

    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val transcript = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            .orEmpty()
        if (transcript.isBlank()) {
            showToast(getString(R.string.alarm_voice_didnt_catch))
            return@registerForActivityResult
        }
        openVoiceEdit(transcript)
    }

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceListen()
        } else {
            showToast(getString(R.string.alarm_voice_permission_denied))
            startActivity(Intent(this, EditAlarmActivity::class.java))
        }
    }

    override fun onCreated(savedInstanceState: Bundle?) = with(binding) {
        vpAlarmClock.adapter = AlarmClockPagerAdapter(this@AlarmClockActivity)
        vpAlarmClock.offscreenPageLimit = 1
        vpAlarmClock.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                renderTabs(position)
            }
        })

        tabAlarm.setOnClickListener {
            vpAlarmClock.currentItem = AlarmClockPagerAdapter.PAGE_ALARM
        }
        tabClock.setOnClickListener {
            vpAlarmClock.currentItem = AlarmClockPagerAdapter.PAGE_CLOCK
        }
        fabAdd.setOnClickListener {
            val intent = if (vpAlarmClock.currentItem == AlarmClockPagerAdapter.PAGE_CLOCK) {
                Intent(this@AlarmClockActivity, SelectCityActivity::class.java)
            } else {
                Intent(this@AlarmClockActivity, EditAlarmActivity::class.java)
            }
            startActivity(intent)
        }
        btnSettings.setOnClickListener {
            startActivity(Intent(this@AlarmClockActivity, AlarmSettingsActivity::class.java))
        }
        btnMic.setOnClickListener {
            if (vpAlarmClock.currentItem != AlarmClockPagerAdapter.PAGE_ALARM) return@setOnClickListener
            onMicClicked()
        }

        if (savedInstanceState == null) {
            val startPage = startPage()
            vpAlarmClock.setCurrentItem(startPage, false)
            // ViewPager2 can ignore the first set before layout, which left World Clock on Alarm.
            vpAlarmClock.post {
                if (!isFinishing && vpAlarmClock.currentItem != startPage) {
                    vpAlarmClock.setCurrentItem(startPage, false)
                }
            }
            renderTabs(startPage)
        } else {
            renderTabs(vpAlarmClock.currentItem)
        }
    }

    private fun startPage(): Int {
        val requested = intent.getIntExtra(EXTRA_START_PAGE, AlarmClockPagerAdapter.PAGE_ALARM)
        return if (requested == AlarmClockPagerAdapter.PAGE_CLOCK) {
            AlarmClockPagerAdapter.PAGE_CLOCK
        } else {
            AlarmClockPagerAdapter.PAGE_ALARM
        }
    }

    private fun onMicClicked() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startVoiceListen()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun startVoiceListen() {
        val locale = Locale.getDefault().toLanguageTag()
        val intent = voiceEntryPoint().speechToText().createListenIntent(locale)
        if (intent == null) {
            showToast(getString(R.string.alarm_voice_no_recognizer))
            startActivity(Intent(this, EditAlarmActivity::class.java))
            return
        }
        speechLauncher.launch(intent)
    }

    private fun openVoiceEdit(transcript: String) {
        val result = voiceEntryPoint().voiceAlarmCoordinator().parseToEditIntent(this, transcript)
        if (result.showDidntCatch) {
            showToast(getString(R.string.alarm_voice_didnt_catch))
            return
        }
        startActivity(result.intent)
    }

    private fun voiceEntryPoint(): VoiceAlarmEntryPoint {
        return EntryPointAccessors.fromApplication(applicationContext, VoiceAlarmEntryPoint::class.java)
    }

    private fun renderTabs(position: Int) = with(binding) {
        val isAlarm = position == AlarmClockPagerAdapter.PAGE_ALARM
        tvTitle.setText(
            if (isAlarm) R.string.alarm_clock_title_alarm else R.string.alarm_clock_title_clock
        )

        val selectedGreen = ContextCompat.getColor(this@AlarmClockActivity, R.color.alarm_primary)
        val unselected = ContextCompat.getColor(this@AlarmClockActivity, R.color.dark)

        fun tintTab(icon: ImageView, label: TextView, pill: View, selected: Boolean) {
            if (selected) {
                icon.setColorFilter(selectedGreen)
                label.setTextColor(selectedGreen)
            } else {
                icon.clearColorFilter()
                label.setTextColor(unselected)
            }
            pill.isSelected = selected
        }

        tintTab(ivTabAlarm, tvTabAlarm, layoutTabAlarm, isAlarm)
        tintTab(ivTabClock, tvTabClock, layoutTabClock, !isAlarm)
        btnMic.isVisible = isAlarm
    }

    companion object {
        const val EXTRA_START_PAGE = "extra_alarm_clock_start_page"
    }
}

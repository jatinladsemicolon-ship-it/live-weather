package com.jaydippatel.liveweather.alarmclockModule.presentation.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.widget.CompoundButton
import android.widget.Switch
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.SingleChoiceDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.alarmclockModule.domain.model.AlarmSettings
import com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel.AlarmSettingsViewModel
import com.jaydippatel.liveweather.databinding.ActivityAlarmSettingsBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.Calendar

@AndroidEntryPoint
class AlarmSettingsActivity : BaseActivity<ActivityAlarmSettingsBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityAlarmSettingsBinding
        get() = ActivityAlarmSettingsBinding::inflate

    private val viewModel: AlarmSettingsViewModel by viewModels()

    private val hourListener = CompoundButton.OnCheckedChangeListener { _, isChecked ->
        viewModel.on24HourChanged(isChecked)
    }
    private val volumeListener = CompoundButton.OnCheckedChangeListener { _, isChecked ->
        viewModel.onGradualVolumeChanged(isChecked)
    }
    private val vibrationListener = CompoundButton.OnCheckedChangeListener { _, isChecked ->
        viewModel.onVibrationChanged(isChecked)
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        with(binding) {
            appToolbar.setLeftIcon(R.drawable.ic_back)
            appToolbar.setTitle(getString(R.string.alarm_settings_title))
            rowPlayGame.setOnClickListener { viewModel.onPlayGameClicked() }
            rowStartWeek.setOnClickListener { viewModel.onStartWeekClicked() }
            switch24Hour.setOnCheckedChangeListener(hourListener)
            switchVolume.setOnCheckedChangeListener(volumeListener)
            switchVibration.setOnCheckedChangeListener(vibrationListener)

            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    launch { viewModel.uiState.collect(::render) }
                    launch { viewModel.events.collect(::handleEvent) }
                }
            }
        }
    }

    private fun render(state: AlarmSettings) = with(binding) {
        bindSwitch(switch24Hour, state.use24HourFormat, hourListener)
        bindSwitch(switchVolume, state.increaseVolumeGradually, volumeListener)
        bindSwitch(switchVibration, state.isVibrationEnabled, vibrationListener)
        tvStartWeek.text = weekDayLabel(state.startWeekDay)
    }

    private fun bindSwitch(
        switchView: Switch,
        checked: Boolean,
        listener: CompoundButton.OnCheckedChangeListener
    ) {
        if (switchView.isChecked == checked) return
        switchView.setOnCheckedChangeListener(null)
        switchView.isChecked = checked
        switchView.setOnCheckedChangeListener(listener)
    }

    private fun handleEvent(event: AlarmSettingsViewModel.Event) {
        when (event) {
            AlarmSettingsViewModel.Event.ShowPlayGameStub ->
                showToast(getString(R.string.alarm_settings_play_game_stub))
            is AlarmSettingsViewModel.Event.ShowStartWeekPicker -> showStartWeekDialog(event.currentDay)
        }
    }

    private fun showStartWeekDialog(currentDay: Int) {
        val days = WEEK_DAYS
        val labels = days.map(::weekDayLabel).toTypedArray()
        val checked = days.indexOf(currentDay).coerceAtLeast(0)
        SingleChoiceDialog.show(
            context = this,
            title = getString(R.string.alarm_settings_start_week_title),
            items = labels,
            checkedIndex = checked,
            positiveButton = getString(R.string.ok),
            negativeButton = getString(R.string.cancel)
        ) { index ->
            viewModel.onStartWeekSelected(days[index])
        }
    }

    private fun weekDayLabel(day: Int): String {
        val res = when (day) {
            Calendar.MONDAY -> R.string.alarm_week_monday
            Calendar.TUESDAY -> R.string.alarm_week_tuesday
            Calendar.WEDNESDAY -> R.string.alarm_week_wednesday
            Calendar.THURSDAY -> R.string.alarm_week_thursday
            Calendar.FRIDAY -> R.string.alarm_week_friday
            Calendar.SATURDAY -> R.string.alarm_week_saturday
            else -> R.string.alarm_week_sunday
        }
        return getString(res)
    }

    private companion object {
        val WEEK_DAYS = intArrayOf(
            Calendar.SUNDAY,
            Calendar.MONDAY,
            Calendar.TUESDAY,
            Calendar.WEDNESDAY,
            Calendar.THURSDAY,
            Calendar.FRIDAY,
            Calendar.SATURDAY
        )
    }
}

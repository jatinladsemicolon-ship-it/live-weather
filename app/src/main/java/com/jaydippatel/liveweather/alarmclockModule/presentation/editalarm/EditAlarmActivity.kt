package com.jaydippatel.liveweather.alarmclockModule.presentation.editalarm

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.presentation.alarm.AlarmDaysFormatter
import com.jaydippatel.liveweather.alarmclockModule.presentation.alarmsound.AlarmSoundActivity
import com.jaydippatel.liveweather.alarmclockModule.presentation.snooze.SnoozeTimeActivity
import com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel.AlarmSoundViewModel
import com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel.EditAlarmViewModel
import com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel.SnoozeTimeViewModel
import com.jaydippatel.liveweather.databinding.ActivityEditAlarmBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class EditAlarmActivity : BaseActivity<ActivityEditAlarmBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityEditAlarmBinding
        get() = ActivityEditAlarmBinding::inflate

    private val viewModel: EditAlarmViewModel by viewModels()
    private var pickersReady = false
    private var updatingUi = false

    private val soundLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val uri = result.data?.getStringExtra(AlarmSoundViewModel.EXTRA_SELECTED_URI) ?: return@registerForActivityResult
        val name = result.data?.getStringExtra(AlarmSoundViewModel.EXTRA_SELECTED_NAME).orEmpty()
        viewModel.onSoundSelected(uri, name)
    }

    private val snoozeLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val minutes = result.data?.getIntExtra(SnoozeTimeViewModel.EXTRA_SELECTED_MINUTES, -1)
            ?: return@registerForActivityResult
        if (minutes > 0) viewModel.onSnoozeSelected(minutes)
    }

    override fun onBackPress(): Boolean {
        if (!viewModel.hasUnsavedChanges()) return false
        showUnsavedChangesDialog()
        return true
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        with(binding) {
            setupPickers()
            appToolbar.setLeftIcon(R.drawable.ic_back)
            appToolbar.setConfirmAction { viewModel.onSaveClicked() }
            rowSound.setOnClickListener { viewModel.onSoundRowClicked() }
            rowSnooze.setOnClickListener { viewModel.onSnoozeRowClicked() }
            etLabel.doAfterTextChanged { text ->
                if (!updatingUi) viewModel.onTitleChanged(text?.toString().orEmpty())
            }
            switchVibrate.setOnCheckedChangeListener { _, isChecked ->
                if (!updatingUi) viewModel.onVibrationChanged(isChecked)
            }
            bindDayChips()

            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    launch { viewModel.uiState.collect(::render) }
                    launch { viewModel.events.collect(::handleEvent) }
                }
            }
        }
    }

    private fun setupPickers() = with(binding) {
        val hours = (1..12).map { String.format("%02d", it) }
        val minutes = (0..59).map { String.format("%02d", it) }
        val meridiem = listOf(getString(R.string.alarm_am), getString(R.string.alarm_pm))
        npHour.setup(hours, 0, wrapSelector = true)
        npMinute.setup(minutes, 0, wrapSelector = true)
        npAmPm.setup(
            meridiem,
            if (viewModel.uiState.value.isAm) 0 else 1,
            wrapSelector = false
        )
        npHour.onValueChanged = { index ->
            if (!updatingUi) viewModel.onHourChanged(index + 1)
        }
        npMinute.onValueChanged = { index ->
            if (!updatingUi) viewModel.onMinuteChanged(index)
        }
        npAmPm.onValueChanged = { index ->
            if (!updatingUi) viewModel.onAmPmChanged(index == 0)
        }
        pickersReady = true
    }

    private fun bindDayChips() = with(binding) {
        val chips = listOf(
            chipMon to Alarm.MONDAY,
            chipTue to Alarm.TUESDAY,
            chipWed to Alarm.WEDNESDAY,
            chipThu to Alarm.THURSDAY,
            chipFri to Alarm.FRIDAY,
            chipSat to Alarm.SATURDAY,
            chipSun to Alarm.SUNDAY
        )
        chips.forEach { (chip, day) ->
            chip.setOnClickListener { viewModel.onDayToggled(day) }
        }
    }

    private fun render(state: EditAlarmUiState) = with(binding) {
        updatingUi = true
        appToolbar.setTitle(
            getString(
                if (state.alarmId == Alarm.NEW_ALARM_ID) R.string.alarm_new_title else R.string.alarm_edit_title
            )
        )
        if (etLabel.text?.toString() != state.title) {
            etLabel.setText(state.title)
            etLabel.setSelection(state.title.length)
        }
        if (pickersReady) {
            npHour.setSelectedIndex(state.hour - 1)
            npMinute.setSelectedIndex(state.minute)
            npAmPm.setSelectedIndex(if (state.isAm) 0 else 1)
        }
        renderDays(state.days)
        tvSoundName.text = state.ringtoneName
        tvSnooze.text = AlarmDaysFormatter.formatSnooze(this@EditAlarmActivity, state.snoozeMinutes)
        switchVibrate.isChecked = state.isVibrationEnabled
        updatingUi = false
    }

    private fun renderDays(days: Set<Int>) = with(binding) {
        val selected = ContextCompat.getColor(this@EditAlarmActivity, R.color.white)
        val unselected = ContextCompat.getColor(this@EditAlarmActivity, R.color.dark)
        listOf(
            chipMon to Alarm.MONDAY,
            chipTue to Alarm.TUESDAY,
            chipWed to Alarm.WEDNESDAY,
            chipThu to Alarm.THURSDAY,
            chipFri to Alarm.FRIDAY,
            chipSat to Alarm.SATURDAY,
            chipSun to Alarm.SUNDAY
        ).forEach { (chip, day) ->
            val isOn = day in days
            chip.isSelected = isOn
            chip.setTextColor(if (isOn) selected else unselected)
        }
    }

    private fun showUnsavedChangesDialog() {
        if (supportFragmentManager.findFragmentByTag(GenericDialog.TAG) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.alarm_unsaved_title),
            message = getString(R.string.alarm_unsaved_message),
            positiveLabel = getString(R.string.alarm_unsaved_save),
            negativeLabel = getString(R.string.alarm_unsaved_discard),
            positiveTextColor = ContextCompat.getColor(this, R.color.alarm_primary)
        ).apply {
            setListeners(
                onCancel = { finish() },
                onConfirm = { viewModel.onSaveClicked() }
            )
        }.show(supportFragmentManager, GenericDialog.TAG)
    }

    private fun handleEvent(event: EditAlarmViewModel.Event) {
        when (event) {
            EditAlarmViewModel.Event.Saved -> finish()
            EditAlarmViewModel.Event.DaysRequired ->
                showToast(getString(R.string.alarm_days_required))
            EditAlarmViewModel.Event.ShowAddSoundStub ->
                showToast(getString(R.string.alarm_add_sound_stub))
            is EditAlarmViewModel.Event.OpenSoundPicker -> {
                soundLauncher.launch(
                    Intent(this, AlarmSoundActivity::class.java)
                        .putExtra(AlarmSoundViewModel.EXTRA_CURRENT_URI, event.currentUri)
                )
            }
            is EditAlarmViewModel.Event.ShowSnoozePicker -> {
                snoozeLauncher.launch(
                    Intent(this, SnoozeTimeActivity::class.java)
                        .putExtra(SnoozeTimeViewModel.EXTRA_CURRENT_MINUTES, event.currentMinutes)
                )
            }
        }
    }
}

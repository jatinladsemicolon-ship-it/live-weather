package com.jaydippatel.liveweather.alarmclockModule.presentation.snooze

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.alarmclockModule.presentation.adapter.SnoozeOptionAdapter
import com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel.SnoozeTimeViewModel
import com.jaydippatel.liveweather.databinding.ActivitySnoozeTimeBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SnoozeTimeActivity : BaseActivity<ActivitySnoozeTimeBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySnoozeTimeBinding
        get() = ActivitySnoozeTimeBinding::inflate

    private val viewModel: SnoozeTimeViewModel by viewModels()
    private lateinit var listAdapter: SnoozeOptionAdapter

    override fun onCreated(savedInstanceState: Bundle?) {
        supportFragmentManager.setFragmentResultListener(
            SnoozeCustomTimeDialogFragment.REQUEST_KEY,
            this
        ) { _, bundle ->
            if (bundle.getBoolean(SnoozeCustomTimeDialogFragment.RESULT_SAVED)) {
                viewModel.onCustomMinutesPicked(
                    bundle.getInt(SnoozeCustomTimeDialogFragment.RESULT_MINUTES)
                )
            } else {
                viewModel.onCustomPickerCancelled()
            }
        }

        with(binding) {
            listAdapter = SnoozeOptionAdapter(viewModel::onOptionSelected)
            rvSnoozeOptions.layoutManager = LinearLayoutManager(this@SnoozeTimeActivity)
            rvSnoozeOptions.adapter = listAdapter
            appToolbar.setLeftIcon(R.drawable.ic_back)
            appToolbar.setTitle(getString(R.string.alarm_snooze_time_title))
            appToolbar.setConfirmAction { viewModel.onConfirmClicked() }

            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    launch { viewModel.uiState.collect(::render) }
                    launch { viewModel.events.collect(::handleEvent) }
                }
            }
        }
    }

    private fun render(state: SnoozeTimeUiState) {
        listAdapter.submit(state.options, state.selectedMinutes, state.isCustomSelected)
    }

    private fun handleEvent(event: SnoozeTimeViewModel.Event) {
        when (event) {
            is SnoozeTimeViewModel.Event.ShowCustomPicker -> showCustomPicker(event.currentMinutes)
            is SnoozeTimeViewModel.Event.Confirmed -> {
                setResult(
                    RESULT_OK,
                    Intent().putExtra(SnoozeTimeViewModel.EXTRA_SELECTED_MINUTES, event.minutes)
                )
                finish()
            }
        }
    }

    private fun showCustomPicker(currentMinutes: Int) {
        if (supportFragmentManager.findFragmentByTag(SnoozeCustomTimeDialogFragment.TAG) != null) return
        SnoozeCustomTimeDialogFragment.newInstance(currentMinutes)
            .show(supportFragmentManager, SnoozeCustomTimeDialogFragment.TAG)
    }
}

package com.jaydippatel.liveweather.smsModule.presentation.scheduled

import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import android.view.LayoutInflater
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityScheduledMessagesBinding
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import com.jaydippatel.liveweather.smsModule.presentation.selectcontact.SelectContactActivity
import dagger.hilt.android.AndroidEntryPoint
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ScheduledMessagesActivity : BaseActivity<ActivityScheduledMessagesBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityScheduledMessagesBinding
        get() = ActivityScheduledMessagesBinding::inflate

    private val viewModel: ScheduledMessagesViewModel by viewModels()

    private lateinit var listAdapter: ScheduledMessagesAdapter

    private val selectContactLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val name = result.data?.getStringExtra(SelectContactActivity.EXTRA_RESULT_NAME).orEmpty()
        val number = result.data?.getStringExtra(SelectContactActivity.EXTRA_RESULT_NUMBER).orEmpty()
        if (number.isNotBlank()) {
            showScheduleDateTimePicker(name = name, number = number)
        }
    }

    override fun onBackPress(): Boolean {
        val current = viewModel.uiState.value as? ScheduledMessagesUiState.Content
        if (current?.isSelectionMode == true) {
            viewModel.clearSelection()
            return true
        }
        return false
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        setupRecyclerView()
        setupListeners()
        applyNormalToolbar()
        observeViewModel()
    }

    private fun setupRecyclerView() {
        listAdapter = ScheduledMessagesAdapter(
            onItemClick = { item ->
                val isSelection = (viewModel.uiState.value as? ScheduledMessagesUiState.Content)?.isSelectionMode == true
                if (isSelection) {
                    viewModel.toggleSelection(item.id)
                } else {
                    showCancelConfirmation(item.id)
                }
            },
            onItemLongClick = { _, item ->
                val isSelection = (viewModel.uiState.value as? ScheduledMessagesUiState.Content)?.isSelectionMode == true
                if (isSelection) {
                    viewModel.toggleSelection(item.id)
                } else {
                    viewModel.enterSelectionMode(item.id)
                }
            }
        )
        binding.rvScheduled.adapter = listAdapter
    }

    private fun setupListeners() {
        binding.fabAdd.setOnClickListener {
            val intent = Intent(this, SelectContactActivity::class.java).apply {
                putExtra(SelectContactActivity.EXTRA_TITLE, getString(R.string.sms_scheduled_title))
                putExtra(SelectContactActivity.EXTRA_RETURN_RESULT, true)
            }
            selectContactLauncher.launch(intent)
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        renderState(state)
                    }
                }
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            is ScheduledMessagesEvent.ShowMessage -> {
                                showSnackbar(getString(event.messageResId))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun renderState(state: ScheduledMessagesUiState) {
        with(binding) {
            progressLoading.isVisible = state is ScheduledMessagesUiState.Loading
            rvScheduled.isVisible = state is ScheduledMessagesUiState.Content
            tvEmptyState.isVisible = state is ScheduledMessagesUiState.Empty

            if (state is ScheduledMessagesUiState.Content) {
                listAdapter.submitList(state.items)
                listAdapter.updateSelection(state.isSelectionMode, state.selectedIds)
                if (state.isSelectionMode) {
                    applySelectionToolbar()
                } else {
                    applyNormalToolbar()
                }
            } else {
                applyNormalToolbar()
            }
        }
    }

    private fun applyNormalToolbar() {
        with(binding.toolbar) {
            setTitle(R.string.sms_scheduled_title)
            setDefaultButtonBackground(R.drawable.bg_sms_circle_button)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = getString(R.string.toolbar_back)
            )
            hideRightAction1()
            hideRightAction2()
        }
    }

    private fun applySelectionToolbar() {
        with(binding.toolbar) {
            setTitle(R.string.sms_scheduled_title)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                bgRes = R.drawable.bg_sms_circle_button,
                contentDescription = getString(R.string.sms_inbox_clear_selection_cd)
            ) {
                viewModel.clearSelection()
            }
            setRightAction1(
                iconRes = R.drawable.ic_sms_delete_outline,
                bgRes = android.R.color.transparent,
                contentDescription = getString(R.string.sms_inbox_action_delete)
            ) {
                showCancelConfirmation(singleId = null)
            }
            hideRightAction2()
        }
    }

    private fun showCancelConfirmation(singleId: String?) {
        GenericDialog.newInstance(
            title = getString(R.string.sms_scheduled_cancel_confirm_title),
            message = getString(R.string.sms_scheduled_cancel_confirm_message),
            positiveLabel = getString(R.string.sms_scheduled_cancel_confirm_positive),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = {
                if (singleId != null) {
                    viewModel.cancelScheduledMessage(singleId)
                } else {
                    viewModel.cancelSelected()
                }
            })
        }.show(supportFragmentManager, TAG_CANCEL_DIALOG)
    }

    private fun showScheduleDateTimePicker(name: String, number: String) {
        if (isFinishing || isDestroyed || supportFragmentManager.isStateSaved) return
        if (supportFragmentManager.findFragmentByTag(TAG_DATE_PICKER) != null) return

        val todayUtc = MaterialDatePicker.todayInUtcMilliseconds()
        val constraints = CalendarConstraints.Builder()
            .setValidator(DateValidatorPointForward.from(todayUtc))
            .build()

        val datePicker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(getString(R.string.sms_chat_schedule_select_date))
            .setSelection(todayUtc)
            .setCalendarConstraints(constraints)
            .build()

        datePicker.addOnPositiveButtonClickListener { selectedDateUtc ->
            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = selectedDateUtc
            }
            showScheduleTimePicker(
                name = name,
                number = number,
                year = utcCal.get(Calendar.YEAR),
                month = utcCal.get(Calendar.MONTH),
                dayOfMonth = utcCal.get(Calendar.DAY_OF_MONTH)
            )
        }
        datePicker.show(supportFragmentManager, TAG_DATE_PICKER)
    }

    private fun showScheduleTimePicker(
        name: String,
        number: String,
        year: Int,
        month: Int,
        dayOfMonth: Int
    ) {
        if (isFinishing || isDestroyed || supportFragmentManager.isStateSaved) return
        if (supportFragmentManager.findFragmentByTag(TAG_TIME_PICKER) != null) return

        val now = Calendar.getInstance()
        val timeFormat = if (DateFormat.is24HourFormat(this)) {
            TimeFormat.CLOCK_24H
        } else {
            TimeFormat.CLOCK_12H
        }

        val timePicker = MaterialTimePicker.Builder()
            .setTimeFormat(timeFormat)
            .setHour(now.get(Calendar.HOUR_OF_DAY))
            .setMinute(now.get(Calendar.MINUTE))
            .setTitleText(getString(R.string.sms_chat_schedule_select_time))
            .setInputMode(MaterialTimePicker.INPUT_MODE_CLOCK)
            .build()

        timePicker.addOnPositiveButtonClickListener {
            val targetCal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, dayOfMonth)
                set(Calendar.HOUR_OF_DAY, timePicker.hour)
                set(Calendar.MINUTE, timePicker.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val targetMillis = targetCal.timeInMillis
            if (targetMillis <= System.currentTimeMillis()) {
                showSnackbar(getString(R.string.sms_chat_schedule_must_be_future))
                return@addOnPositiveButtonClickListener
            }
            val conversationId = number.filter { it.isDigit() || it == '+' }.ifBlank { number }
            startActivity(
                ComposeActivity.createIntent(
                    context = this,
                    conversationId = conversationId,
                    title = name.ifBlank { number },
                    recipientAddress = number,
                    scheduledAtMillis = targetMillis
                )
            )
        }
        timePicker.show(supportFragmentManager, TAG_TIME_PICKER)
    }

    private companion object {
        const val TAG_CANCEL_DIALOG = "tag_scheduled_cancel_dialog"
        const val TAG_DATE_PICKER = "tag_scheduled_date_picker"
        const val TAG_TIME_PICKER = "tag_scheduled_time_picker"
    }
}

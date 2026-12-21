package com.jaydippatel.liveweather.smsModule.presentation.aftercall

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.ImageView
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import coil.transform.CircleCropTransformation
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivitySmsAfterCallBinding
import com.jaydippatel.liveweather.databinding.DialogSmsAfterCallReminderBinding
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import com.jaydippatel.liveweather.smsModule.presentation.chat.SmsChatAdapter
import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsInboxActivity
import com.jaydippatel.liveweather.smsModule.presentation.profile.ProfileActivity
import com.jaydippatel.liveweather.smsModule.presentation.quickreply.QuickMessageActivity
import com.jaydippatel.liveweather.smsModule.presentation.quickreply.QuickReplyOptionAdapter
import dagger.hilt.android.AndroidEntryPoint
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SmsAfterCallActivity : BaseActivity<ActivitySmsAfterCallBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySmsAfterCallBinding
        get() = ActivitySmsAfterCallBinding::inflate

    private val viewModel: SmsAfterCallViewModel by viewModels()

    private lateinit var listAdapter: SmsChatAdapter
    private lateinit var quickReplyAdapter: QuickReplyOptionAdapter
    private lateinit var reminderAdapter: SmsAfterCallReminderAdapter

    override fun onCreated(savedInstanceState: Bundle?) {
        setupImeInsets()
        setupLists()
        setupListeners()
        observeViewModel()
    }

    private fun setupImeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                maxOf(systemBars.bottom, ime.bottom)
            )
            insets
        }
    }

    private fun setupLists() {
        listAdapter = SmsChatAdapter(
            onRetryClick = {},
            onScheduledStatusClick = {},
            onMessageLongClick = { _, _ -> }
        )
        quickReplyAdapter = QuickReplyOptionAdapter { option ->
            viewModel.sendMessage(option.text)
            viewModel.selectTab(AfterCallTab.MESSAGES)
        }
        reminderAdapter = SmsAfterCallReminderAdapter { item ->
            showDeleteReminderConfirmation(item)
        }
        with(binding) {
            rvMessages.adapter = listAdapter
            rvQuickReplies.adapter = quickReplyAdapter
            rvReminders.adapter = reminderAdapter
        }
    }

    private fun setupListeners() {
        with(binding) {
            btnOpenInbox.setOnClickListener {
                launchActivity<SmsInboxActivity>(finishCurrent = true)
            }
            btnCall.setOnClickListener { dialCaller() }

            tabMessages.setOnClickListener { viewModel.selectTab(AfterCallTab.MESSAGES) }
            tabQuickReply.setOnClickListener { viewModel.selectTab(AfterCallTab.QUICK_REPLY) }
            tabReminder.setOnClickListener { viewModel.selectTab(AfterCallTab.REMINDER) }
            tabMore.setOnClickListener { viewModel.selectTab(AfterCallTab.MORE) }

            btnAddReminder.setOnClickListener { showAddReminderDialog() }

            btnSendQuick.setOnClickListener {
                viewModel.sendMessage(etQuickMessage.text?.toString().orEmpty())
            }
            etQuickMessage.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    viewModel.sendMessage(etQuickMessage.text?.toString().orEmpty())
                    true
                } else {
                    false
                }
            }
            btnManageQuickReplies.setOnClickListener {
                launchActivity<QuickMessageActivity>()
            }
            rowMoreOpenChat.setOnClickListener { openFullChat() }
            rowMoreProfile.setOnClickListener { openProfile() }
            rowMoreBlock.setOnClickListener { showBlockConfirmation() }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { renderState(it) } }
                launch { viewModel.events.collect { handleEvent(it) } }
            }
        }
    }

    private fun renderState(state: SmsAfterCallUiState) {
        with(binding) {
            tvContactName.text = state.displayName.ifBlank { state.phoneNumber }
            val showSubNumber = state.displayName.isNotBlank() && state.displayName != state.phoneNumber
            tvPhoneNumber.isVisible = showSubNumber
            tvPhoneNumber.text = state.phoneNumber

            bindAvatar(state)
            renderTabs(state.selectedTab)

            panelMessages.isVisible = state.selectedTab == AfterCallTab.MESSAGES
            panelQuickReply.isVisible = state.selectedTab == AfterCallTab.QUICK_REPLY
            panelReminder.isVisible = state.selectedTab == AfterCallTab.REMINDER
            panelMore.isVisible = state.selectedTab == AfterCallTab.MORE

            rvMessages.isVisible = state.messages.isNotEmpty()
            tvEmptyMessages.isVisible = state.messages.isEmpty()
            listAdapter.submitList(state.messages) {
                if (state.messages.isNotEmpty()) {
                    rvMessages.scrollToPosition(state.messages.lastIndex)
                }
            }

            rvQuickReplies.isVisible = state.quickReplies.isNotEmpty()
            tvEmptyQuickReplies.isVisible = state.quickReplies.isEmpty()
            quickReplyAdapter.submitList(state.quickReplies)

            rvReminders.isVisible = state.reminders.isNotEmpty()
            tvEmptyReminders.isVisible = state.reminders.isEmpty()
            reminderAdapter.submitList(state.reminders)

            btnSendQuick.isEnabled = !state.isSending
        }
    }

    private fun bindAvatar(state: SmsAfterCallUiState) {
        val label = state.displayName.ifBlank { state.phoneNumber }
        val initial = label.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
        with(binding) {
            tvAvatarLetter.text = initial
            val uri = state.avatarUri
            if (uri.isNullOrBlank()) {
                ivAvatarPhoto.isVisible = false
                tvAvatarLetter.isVisible = true
            } else {
                tvAvatarLetter.isVisible = true
                ivAvatarPhoto.isVisible = true
                ivAvatarPhoto.load(uri) {
                    transformations(CircleCropTransformation())
                    listener(
                        onSuccess = { _, _ -> tvAvatarLetter.isVisible = false },
                        onError = { _, _ ->
                            ivAvatarPhoto.isVisible = false
                            tvAvatarLetter.isVisible = true
                        }
                    )
                }
            }
        }
    }

    private fun renderTabs(selected: AfterCallTab) {
        with(binding) {
            styleTab(tabMessages, ivTabMessages, selected == AfterCallTab.MESSAGES)
            styleTab(tabQuickReply, ivTabQuickReply, selected == AfterCallTab.QUICK_REPLY)
            styleTab(tabReminder, ivTabReminder, selected == AfterCallTab.REMINDER)
            styleTab(tabMore, ivTabMore, selected == AfterCallTab.MORE)
        }
    }

    private fun styleTab(container: View, icon: ImageView, isSelected: Boolean) {
        val bgColor = ContextCompat.getColor(
            this,
            if (isSelected) R.color.sms_primary_light else R.color.sms_card_bg
        )
        val iconColor = ContextCompat.getColor(
            this,
            if (isSelected) R.color.sms_primary else R.color.dark
        )
        container.backgroundTintList = ColorStateList.valueOf(bgColor)
        icon.imageTintList = ColorStateList.valueOf(iconColor)
    }

    private fun handleEvent(event: SmsAfterCallEvent) {
        when (event) {
            SmsAfterCallEvent.ClearInput -> binding.etQuickMessage.setText("")
            SmsAfterCallEvent.CloseScreen -> finish()
            is SmsAfterCallEvent.ShowMessage -> showSnackbar(getString(event.messageResId))
        }
    }

    private fun dialCaller() {
        val number = viewModel.uiState.value.phoneNumber
        if (number.isBlank()) {
            showToast(getString(R.string.sms_chat_dial_unavailable))
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
        } catch (_: ActivityNotFoundException) {
            showToast(getString(R.string.sms_chat_dial_unavailable))
        }
    }

    private fun openFullChat() {
        val state = viewModel.uiState.value
        if (state.phoneNumber.isBlank()) return
        startActivity(
            ComposeActivity.createIntent(
                context = this,
                conversationId = state.conversationId.ifBlank { state.phoneNumber },
                title = state.displayName.ifBlank { state.phoneNumber },
                recipientAddress = state.phoneNumber
            )
        )
        finish()
    }

    private fun openProfile() {
        val state = viewModel.uiState.value
        if (state.phoneNumber.isBlank()) return
        startActivity(
            ProfileActivity.createIntent(
                context = this,
                conversationId = state.conversationId.ifBlank { state.phoneNumber },
                title = state.displayName.ifBlank { state.phoneNumber },
                recipientAddress = state.phoneNumber
            )
        )
    }

    private fun showBlockConfirmation() {
        GenericDialog.newInstance(
            title = getString(R.string.sms_profile_block_confirm_title),
            message = getString(R.string.sms_profile_block_confirm_message),
            positiveLabel = getString(R.string.sms_profile_block),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.blockContact() })
        }.show(supportFragmentManager, TAG_BLOCK_DIALOG)
    }

    private fun showDeleteReminderConfirmation(item: AfterCallReminderUiItem) {
        GenericDialog.newInstance(
            title = getString(R.string.sms_after_call_reminder_delete_title),
            message = getString(R.string.sms_after_call_reminder_delete_message),
            positiveLabel = getString(R.string.sms_inbox_action_delete),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.deleteReminder(item.id) })
        }.show(supportFragmentManager, TAG_DELETE_REMINDER_DIALOG)
    }

    private fun showAddReminderDialog() {
        val dialogBinding = DialogSmsAfterCallReminderBinding.inflate(layoutInflater)
        var selectedMillis = System.currentTimeMillis() + 3_600_000L
        val formatter = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
        dialogBinding.tvReminderDateTime.text = formatter.format(Date(selectedMillis))

        val dialog = AlertDialog.Builder(this)
            .setView(dialogBinding.root)
            .create()
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        dialogBinding.tvReminderDateTime.setOnClickListener {
            pickReminderDateTime { pickedMillis ->
                selectedMillis = pickedMillis
                dialogBinding.tvReminderDateTime.text = formatter.format(Date(pickedMillis))
            }
        }
        dialogBinding.btnReminderCancel.setOnClickListener { dialog.dismiss() }
        dialogBinding.btnReminderSave.setOnClickListener {
            val title = dialogBinding.etReminderTitle.text?.toString().orEmpty().trim()
            if (title.isEmpty()) {
                showSnackbar(getString(R.string.sms_after_call_reminder_title_hint))
                return@setOnClickListener
            }
            if (selectedMillis <= System.currentTimeMillis()) {
                showSnackbar(getString(R.string.sms_chat_schedule_must_be_future))
                return@setOnClickListener
            }
            viewModel.createReminder(title, selectedMillis)
            dialog.dismiss()
        }
        dialog.show()
    }

    private fun pickReminderDateTime(onPicked: (Long) -> Unit) {
        if (isFinishing || isDestroyed || supportFragmentManager.isStateSaved) return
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
                    set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                    set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                    set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                    set(Calendar.HOUR_OF_DAY, timePicker.hour)
                    set(Calendar.MINUTE, timePicker.minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                onPicked(targetCal.timeInMillis)
            }
            timePicker.show(supportFragmentManager, TAG_REMINDER_TIME_PICKER)
        }
        datePicker.show(supportFragmentManager, TAG_REMINDER_DATE_PICKER)
    }

    companion object {
        const val EXTRA_PHONE_NUMBER = "extra_after_call_phone_number"
        const val EXTRA_CALLER_NAME = "extra_after_call_caller_name"
        private const val TAG_BLOCK_DIALOG = "tag_sms_after_call_block"
        private const val TAG_DELETE_REMINDER_DIALOG = "tag_sms_after_call_delete_reminder"
        private const val TAG_REMINDER_DATE_PICKER = "tag_sms_after_call_reminder_date"
        private const val TAG_REMINDER_TIME_PICKER = "tag_sms_after_call_reminder_time"

        fun createIntent(
            context: Context,
            phoneNumber: String,
            callerName: String = ""
        ): Intent = Intent(context, SmsAfterCallActivity::class.java).apply {
            putExtra(EXTRA_PHONE_NUMBER, phoneNumber)
            putExtra(EXTRA_CALLER_NAME, callerName)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
    }
}

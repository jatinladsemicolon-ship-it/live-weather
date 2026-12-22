package com.jaydippatel.liveweather.smsModule.presentation.chat

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.text.format.DateFormat
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.common.presentation.dialog.SingleChoiceDialog
import com.jaydippatel.common.presentation.dialog.SingleChoiceOption
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityComposeBinding
import com.jaydippatel.liveweather.databinding.ItemSmsAttachedContactBinding
import com.jaydippatel.liveweather.presentation.common.GenericPopupMenu
import com.jaydippatel.liveweather.presentation.common.PopupMenuItem
import com.jaydippatel.liveweather.smsModule.presentation.privatevault.PinMode
import com.jaydippatel.liveweather.smsModule.presentation.privatevault.PinMsgActivity
import com.jaydippatel.liveweather.smsModule.presentation.privatevault.PrivateVaultSession
import com.jaydippatel.liveweather.smsModule.presentation.profile.ProfileActivity
import com.jaydippatel.liveweather.smsModule.presentation.quickreply.QuickReplyBottomSheet
import dagger.hilt.android.AndroidEntryPoint
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@AndroidEntryPoint
class ComposeActivity : BaseActivity<ActivityComposeBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityComposeBinding
        get() = ActivityComposeBinding::inflate

    private val viewModel: SmsChatViewModel by viewModels()

    private lateinit var listAdapter: SmsChatAdapter
    private var selectedSimIndex: Int = 0
    private val attachedContacts = mutableListOf<AttachedContact>()
    private var isSearchMode: Boolean = false
    private var searchMatchPositions: List<Int> = emptyList()
    private var currentSearchIndex: Int = -1
    private var isAwaitingUnlock: Boolean = false

    private val unlockLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isAwaitingUnlock = false
        if (result.resultCode == RESULT_OK) {
            binding.root.visibility = View.VISIBLE
            viewModel.onScreenResumed()
        } else {
            finish()
        }
    }

    private val contactsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchContactPicker()
        } else {
            showSnackbar(getString(R.string.sms_attach_contact_permission_denied))
        }
    }

    private val contactsPickLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val contactUri = result.data?.data
        if (result.resultCode != RESULT_OK || contactUri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val contact = withContext(Dispatchers.IO) { readPickedContact(contactUri) }
            if (contact == null) {
                showSnackbar(getString(R.string.sms_attach_contact_failed))
            } else {
                addAttachedContact(contact)
            }
        }
    }

    private val profileLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == ProfileActivity.RESULT_CLOSE_CHAT) {
            finish()
        }
    }

    override fun onBackPress(): Boolean {
        if (isSearchMode) {
            exitSearchMode()
            return true
        }
        if (binding.layoutAttachmentTray.isVisible) {
            binding.layoutAttachmentTray.isVisible = false
            return true
        }
        return false
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        if (viewModel.isPrivateChat) {
            PrivateVaultSession.ensureInitialized(this)
        }
        setupImeInsets()
        setupToolbar()
        setupSearchBar()
        setupRecyclerView()
        setupComposeBar()
        setupQuickReplyResultListener()
        applyReplyability()
        observeViewModel()
        val initialScheduleMillis = intent.getLongExtra(EXTRA_SCHEDULED_AT_MILLIS, 0L)
        if (initialScheduleMillis > System.currentTimeMillis()) {
            viewModel.setScheduledTime(initialScheduleMillis)
        }
    }

    override fun onResume() {
        super.onResume()
        if (viewModel.isPrivateChat && !enforcePrivateVaultLock()) {
            return
        }
        viewModel.onScreenResumed()
    }

    private fun enforcePrivateVaultLock(): Boolean {
        if (PrivateVaultSession.isUnlocked) {
            binding.root.visibility = View.VISIBLE
            return true
        }
        return when (viewModel.isVaultPinSet.value) {
            false -> {
                binding.root.visibility = View.VISIBLE
                true
            }
            true -> {
                binding.root.visibility = View.INVISIBLE
                if (!isAwaitingUnlock) {
                    isAwaitingUnlock = true
                    unlockLauncher.launch(
                        PinMsgActivity.createIntent(
                            context = this,
                            mode = PinMode.UNLOCK,
                            returnResultOnly = true
                        )
                    )
                }
                false
            }
            null -> {
                binding.root.visibility = View.INVISIBLE
                false
            }
        }
    }

    override fun onPause() {
        viewModel.onScreenPaused()
        super.onPause()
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

    private fun setupToolbar() {
        with(binding.toolbar) {
            setTitle(viewModel.title.ifBlank { viewModel.recipientAddress })
            setOnTitleClickListener {
                openProfileDetails()
            }
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = getString(R.string.toolbar_back)
            )
            setRightAction1(
                iconRes = R.drawable.ic_sms_call,
                contentDescription = getString(R.string.sms_chat_call_cd)
            ) {
                dialRecipient()
            }
            setRightAction2(
                iconRes = R.drawable.ic_sms_more,
                contentDescription = getString(R.string.sms_inbox_more_cd)
            ) {
                showOverflowMenu(rightAction2View)
            }
        }
    }

    private fun setupRecyclerView() {
        listAdapter = SmsChatAdapter(
            onRetryClick = { item ->
                viewModel.retryMessage(item.id)
            },
            onScheduledStatusClick = { item ->
                showSendScheduledNowConfirmation(item)
            },
            onMessageLongClick = { anchor, item ->
                showMessageMenu(anchor, item)
            }
        )
        with(binding) {
            rvMessages.adapter = listAdapter
            rvMessages.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    if (dy < 0) {
                        val lm = recyclerView.layoutManager as? LinearLayoutManager ?: return
                        if (lm.findFirstVisibleItemPosition() <= 2) {
                            viewModel.loadOlderMessages()
                        }
                    }
                }
            })
        }
    }

    private fun setupComposeBar() {
        with(binding) {
            updateSendButtonState(etMessage.text?.toString().orEmpty())

            etMessage.doAfterTextChanged { editable ->
                updateSendButtonState(editable?.toString().orEmpty())
            }
            etMessage.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    sendCurrentMessage()
                    true
                } else {
                    false
                }
            }
            btnSend.setOnClickListener {
                sendCurrentMessage()
            }
            btnAttach.setOnClickListener {
                layoutAttachmentTray.isVisible = !layoutAttachmentTray.isVisible
            }
            layoutAttachContacts.setOnClickListener {
                layoutAttachmentTray.isVisible = false
                openContactPicker()
            }
            layoutAttachQuickReply.setOnClickListener {
                layoutAttachmentTray.isVisible = false
                if (supportFragmentManager.findFragmentByTag(QuickReplyBottomSheet.TAG) == null) {
                    QuickReplyBottomSheet.newInstance()
                        .show(supportFragmentManager, QuickReplyBottomSheet.TAG)
                }
            }
            layoutAttachSchedule.setOnClickListener {
                hideKeyboard()
                layoutAttachmentTray.isVisible = false
                showScheduleDateTimePicker()
            }
            btnClearSchedule.setOnClickListener {
                viewModel.clearScheduledTime()
            }
            btnSim.setOnClickListener {
                showSimPickerDialog()
            }
        }
    }

    private fun setupQuickReplyResultListener() {
        supportFragmentManager.setFragmentResultListener(
            QuickReplyBottomSheet.REQUEST_KEY,
            this
        ) { _, bundle ->
            val text = bundle.getString(QuickReplyBottomSheet.RESULT_TEXT).orEmpty()
            if (text.isNotBlank()) {
                viewModel.sendMessage(text)
            }
        }
    }

    private fun applyReplyability() {
        if (viewModel.canReply) return
        with(binding) {
            layoutComposeBar.isVisible = false
            layoutAttachmentTray.isVisible = false
            layoutNoReply.isVisible = true
            toolbar.hideRightAction1()
        }
        hideKeyboard()
    }

    private fun updateSendButtonState(text: String) {
        val canSend = text.isNotBlank() || attachedContacts.isNotEmpty()
        with(binding.btnSend) {
            isEnabled = canSend
            alpha = if (canSend) 1f else 0.45f
        }
    }

    private fun sendCurrentMessage() {
        viewModel.sendMessage(buildOutgoingBody())
    }

    private fun buildOutgoingBody(): String {
        val typed = binding.etMessage.text?.toString()?.trim().orEmpty()
        val cards = attachedContacts.joinToString(separator = "\n") { contact ->
            if (contact.number.isBlank()) {
                "[Contact Card: ${contact.name}]"
            } else {
                "[Contact Card: ${contact.name} (${contact.number})]"
            }
        }
        return when {
            cards.isEmpty() -> typed
            typed.isEmpty() -> cards
            else -> "$cards\n$typed"
        }
    }

    private fun openContactPicker() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchContactPicker()
        } else {
            contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    private fun launchContactPicker() {
        val intent = Intent(
            Intent.ACTION_PICK,
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        )
        try {
            contactsPickLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            showSnackbar(getString(R.string.sms_attach_contact_failed))
        }
    }

    private fun readPickedContact(uri: Uri): AttachedContact? {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        return contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val name = if (nameIndex >= 0) cursor.getString(nameIndex).orEmpty().trim() else ""
            val number = if (numberIndex >= 0) cursor.getString(numberIndex).orEmpty().trim() else ""
            if (name.isEmpty() && number.isEmpty()) {
                null
            } else {
                AttachedContact(name = name.ifBlank { number }, number = number)
            }
        }
    }

    private fun addAttachedContact(contact: AttachedContact) {
        val alreadyAdded = attachedContacts.any { existing ->
            samePhone(existing.number, contact.number) ||
                (existing.number.isBlank() && contact.number.isBlank() &&
                    existing.name.equals(contact.name, ignoreCase = true))
        }
        if (alreadyAdded) {
            showSnackbar(getString(R.string.sms_select_contact_already_added))
            return
        }
        attachedContacts += contact
        renderAttachedContacts()
    }

    private fun renderAttachedContacts() {
        with(binding) {
            layoutAttachedContacts.removeAllViews()
            val hasContacts = attachedContacts.isNotEmpty()
            layoutAttachedContacts.isVisible = hasContacts
            dividerAttachedContacts.isVisible = hasContacts
            attachedContacts.forEachIndexed { index, contact ->
                val row = ItemSmsAttachedContactBinding.inflate(
                    layoutInflater,
                    layoutAttachedContacts,
                    false
                )
                row.tvContactName.text = contact.name
                row.tvContactNumber.isVisible = contact.number.isNotBlank()
                row.tvContactNumber.text = contact.number
                row.btnRemoveContact.setOnClickListener {
                    if (index in attachedContacts.indices) {
                        attachedContacts.removeAt(index)
                        renderAttachedContacts()
                    }
                }
                layoutAttachedContacts.addView(row.root)
            }
            updateSendButtonState(etMessage.text?.toString().orEmpty())
        }
    }

    private fun samePhone(left: String, right: String): Boolean {
        val leftDigits = left.filter { it.isDigit() }.let { if (it.length > 10) it.takeLast(10) else it }
        val rightDigits = right.filter { it.isDigit() }.let { if (it.length > 10) it.takeLast(10) else it }
        return leftDigits.isNotEmpty() && leftDigits == rightDigits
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
                    viewModel.scheduledDraft.collect { scheduled ->
                        renderScheduledDraft(scheduled)
                    }
                }
                launch {
                    viewModel.events.collect { event ->
                        handleEvent(event)
                    }
                }
                if (viewModel.isPrivateChat) {
                    launch {
                        viewModel.isVaultPinSet.collect {
                            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                                if (enforcePrivateVaultLock()) {
                                    viewModel.onScreenResumed()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun renderState(state: SmsChatUiState) {
        with(binding) {
            progressLoading.isVisible = state is SmsChatUiState.Loading
            tvEmptyState.isVisible = state is SmsChatUiState.Empty
            rvMessages.isVisible = state is SmsChatUiState.Content

            if (state is SmsChatUiState.Content) {
                val previousCount = listAdapter.itemCount
                listAdapter.submitList(state.items) {
                    if (state.items.size > previousCount && previousCount == 0) {
                        rvMessages.scrollToPosition(state.items.lastIndex)
                    } else if (state.items.size == previousCount + 1) {
                        rvMessages.smoothScrollToPosition(state.items.lastIndex)
                    }
                }
            }
        }
    }

    private fun renderScheduledDraft(scheduled: ScheduledDraftUiModel?) {
        with(binding) {
            val isVisible = scheduled != null
            layoutScheduledBanner.isVisible = isVisible
            dividerScheduledBanner.isVisible = isVisible
            if (scheduled != null) {
                tvScheduledTime.text = scheduled.formattedDateTime
            }
        }
    }

    private fun handleEvent(event: SmsChatEvent) {
        when (event) {
            SmsChatEvent.ClearInput -> {
                attachedContacts.clear()
                renderAttachedContacts()
                binding.etMessage.setText("")
            }
            SmsChatEvent.CloseScreen -> finish()
            is SmsChatEvent.ShowMessage -> showSnackbar(getString(event.messageResId))
            is SmsChatEvent.ShowFormattedMessage -> {
                showSnackbar(getString(event.messageResId, event.arg))
            }
        }
    }

    private fun showScheduleDateTimePicker() {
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
            val utcCalendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = selectedDateUtc
            }
            val selectedYear = utcCalendar.get(Calendar.YEAR)
            val selectedMonth = utcCalendar.get(Calendar.MONTH)
            val selectedDay = utcCalendar.get(Calendar.DAY_OF_MONTH)

            val todayStart = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val selectedStart = Calendar.getInstance().apply {
                set(Calendar.YEAR, selectedYear)
                set(Calendar.MONTH, selectedMonth)
                set(Calendar.DAY_OF_MONTH, selectedDay)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (selectedStart.before(todayStart)) {
                showSnackbar(getString(R.string.sms_chat_schedule_must_be_future))
                return@addOnPositiveButtonClickListener
            }

            showScheduleTimePicker(selectedYear, selectedMonth, selectedDay)
        }
        datePicker.show(supportFragmentManager, TAG_DATE_PICKER)
    }

    private fun showScheduleTimePicker(year: Int, month: Int, dayOfMonth: Int) {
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
            viewModel.setScheduledTime(targetCal.timeInMillis)
        }
        timePicker.show(supportFragmentManager, TAG_TIME_PICKER)
    }

    private fun dialRecipient() {
        val number = viewModel.recipientAddress.ifBlank { viewModel.title }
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

    private fun showSimPickerDialog() {
        val options = listOf(
            SingleChoiceOption(
                label = getString(R.string.sms_chat_sim_1),
                iconRes = R.drawable.ic_sms_sim_1
            ),
            SingleChoiceOption(
                label = getString(R.string.sms_chat_sim_2),
                iconRes = R.drawable.ic_sms_sim_2
            )
        )
        SingleChoiceDialog.showOptions(
            context = this,
            title = getString(R.string.sms_chat_select_sim),
            items = options,
            checkedIndex = selectedSimIndex,
            showButtons = false,
            radioOnEnd = true
        ) { index ->
            selectedSimIndex = index
        }
    }

    private fun openProfileDetails() {
        profileLauncher.launch(
            ProfileActivity.createIntent(
                context = this,
                conversationId = viewModel.conversationId,
                title = viewModel.title,
                recipientAddress = viewModel.recipientAddress
            )
        )
    }

    private fun showOverflowMenu(anchor: View) {
        val items = listOf(
            PopupMenuItem(
                iconRes = R.drawable.ic_search,
                title = getString(R.string.sms_chat_action_search),
                onClick = { enterSearchMode() }
            ),
            PopupMenuItem(
                iconRes = R.drawable.ic_sms_attach_contacts,
                title = getString(R.string.sms_chat_action_details),
                onClick = { openProfileDetails() }
            ),
            PopupMenuItem(
                iconRes = R.drawable.ic_sms_archive,
                title = getString(R.string.sms_inbox_action_archive),
                onClick = { viewModel.archiveConversation() }
            ),
            PopupMenuItem(
                iconRes = R.drawable.ic_sms_block,
                title = getString(R.string.sms_chat_action_block),
                onClick = { showBlockConfirmation() }
            ),
            PopupMenuItem(
                iconRes = R.drawable.ic_popup_delete,
                title = getString(R.string.sms_inbox_action_delete),
                iconTintRes = R.color.city_remove,
                titleColorRes = R.color.city_remove,
                onClick = { showDeleteConfirmation() }
            )
        )
        GenericPopupMenu.show(anchor = anchor, items = items, animateAnchor = false)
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

    private fun showDeleteConfirmation() {
        GenericDialog.newInstance(
            title = getString(R.string.sms_profile_delete_confirm_title),
            message = getString(R.string.sms_profile_delete_confirm_message),
            positiveLabel = getString(R.string.sms_inbox_action_delete),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.trashConversation() })
        }.show(supportFragmentManager, TAG_DELETE_DIALOG)
    }

    private fun showSendScheduledNowConfirmation(item: SmsChatItem.MessageItem) {
        GenericDialog.newInstance(
            title = getString(R.string.sms_scheduled_send_now_confirm_title),
            message = getString(R.string.sms_scheduled_send_now_confirm_message),
            positiveLabel = getString(R.string.sms_scheduled_send_now_confirm_positive),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_primary)
        ).apply {
            setListeners(onConfirm = { viewModel.sendScheduledMessageNow(item) })
        }.show(supportFragmentManager, TAG_SEND_SCHEDULED_NOW_DIALOG)
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(binding.etMessage.windowToken, 0)
        binding.etMessage.clearFocus()
    }

    private fun setupSearchBar() {
        with(binding) {
            btnSearchBack.setOnClickListener { exitSearchMode() }
            btnSearchClear.setOnClickListener {
                etSearchQuery.setText("")
                etSearchQuery.requestFocus()
            }
            btnSearchPrev.setOnClickListener { navigateToSearchMatch(-1) }
            btnSearchNext.setOnClickListener { navigateToSearchMatch(1) }
            etSearchQuery.doAfterTextChanged { editable ->
                val query = editable?.toString().orEmpty()
                btnSearchClear.isVisible = query.isNotEmpty()
                performSearch(query)
            }
            etSearchQuery.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    navigateToSearchMatch(1)
                    true
                } else {
                    false
                }
            }
        }
    }

    private fun enterSearchMode() {
        isSearchMode = true
        with(binding) {
            layoutAttachmentTray.isVisible = false
            toolbar.isVisible = false
            layoutSearchTop.isVisible = true
            etSearchQuery.setText("")
            btnSearchClear.isVisible = false
            tvSearchResultsCount.text = getString(R.string.sms_chat_search_zero_results)
            etSearchQuery.requestFocus()
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(etSearchQuery, InputMethodManager.SHOW_IMPLICIT)
        }
        searchMatchPositions = emptyList()
        currentSearchIndex = -1
        listAdapter.setSearchQuery("")
    }

    private fun exitSearchMode() {
        isSearchMode = false
        with(binding) {
            layoutSearchTop.isVisible = false
            toolbar.isVisible = true
            etSearchQuery.setText("")
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(etSearchQuery.windowToken, 0)
            etSearchQuery.clearFocus()
        }
        searchMatchPositions = emptyList()
        currentSearchIndex = -1
        listAdapter.setSearchQuery("")
    }

    private fun performSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            searchMatchPositions = emptyList()
            currentSearchIndex = -1
            binding.tvSearchResultsCount.text = getString(R.string.sms_chat_search_zero_results)
            listAdapter.setSearchQuery("")
            return
        }

        val matches = buildList {
            listAdapter.currentList.forEachIndexed { index, item ->
                if (item is SmsChatItem.MessageItem && item.body.contains(trimmed, ignoreCase = true)) {
                    add(index)
                }
            }
        }
        searchMatchPositions = matches
        if (matches.isNotEmpty()) {
            currentSearchIndex = 0
            binding.tvSearchResultsCount.text = getString(
                R.string.sms_chat_search_results_fmt,
                currentSearchIndex + 1,
                matches.size
            )
            listAdapter.setSearchQuery(trimmed)
            scrollToSearchMatch()
        } else {
            currentSearchIndex = -1
            binding.tvSearchResultsCount.text = getString(R.string.sms_chat_search_zero_results)
            listAdapter.setSearchQuery("")
        }
    }

    private fun navigateToSearchMatch(direction: Int) {
        if (searchMatchPositions.isEmpty()) return
        currentSearchIndex = (currentSearchIndex + direction + searchMatchPositions.size) % searchMatchPositions.size
        binding.tvSearchResultsCount.text = getString(
            R.string.sms_chat_search_results_fmt,
            currentSearchIndex + 1,
            searchMatchPositions.size
        )
        scrollToSearchMatch()
    }

    private fun scrollToSearchMatch() {
        val adapterPos = searchMatchPositions.getOrNull(currentSearchIndex) ?: return
        if (adapterPos in 0 until listAdapter.itemCount) {
            binding.rvMessages.scrollToPosition(adapterPos)
        }
    }

    private fun showMessageMenu(anchor: View, item: SmsChatItem.MessageItem) {
        val items = if (item.isScheduled) {
            listOf(
                PopupMenuItem(
                    iconRes = R.drawable.ic_popup_delete,
                    title = getString(R.string.sms_scheduled_cancel_confirm_positive),
                    iconTintRes = R.color.city_remove,
                    titleColorRes = R.color.city_remove,
                    onClick = { viewModel.cancelScheduledMessage(item.id) }
                )
            )
        } else {
            listOf(
                PopupMenuItem(
                    iconRes = R.drawable.ic_sms_star,
                    title = getString(
                        if (item.isStarred) R.string.sms_chat_action_unstar else R.string.sms_chat_action_star
                    ),
                    onClick = { viewModel.toggleStar(item) }
                )
            )
        }
        GenericPopupMenu.show(anchor = anchor, items = items, animateAnchor = false)
    }

    private data class AttachedContact(
        val name: String,
        val number: String
    )

    companion object {
        const val EXTRA_CONVERSATION_ID = "extra_conversation_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_RECIPIENT_ADDRESS = "extra_recipient_address"
        const val EXTRA_SCHEDULED_AT_MILLIS = "extra_scheduled_at_millis"
        const val EXTRA_IS_PRIVATE = "extra_is_private"
        private const val TAG_BLOCK_DIALOG = "tag_chat_block"
        private const val TAG_DELETE_DIALOG = "tag_chat_delete"
        private const val TAG_SEND_SCHEDULED_NOW_DIALOG = "tag_chat_send_scheduled_now"
        private const val TAG_DATE_PICKER = "tag_schedule_date_picker"
        private const val TAG_TIME_PICKER = "tag_schedule_time_picker"

        fun createIntent(
            context: Context,
            conversationId: String,
            title: String,
            recipientAddress: String,
            scheduledAtMillis: Long? = null,
            isPrivate: Boolean = false
        ): Intent = Intent(context, ComposeActivity::class.java).apply {
            putExtra(EXTRA_CONVERSATION_ID, conversationId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_RECIPIENT_ADDRESS, recipientAddress)
            putExtra(EXTRA_IS_PRIVATE, isPrivate)
            if (scheduledAtMillis != null && scheduledAtMillis > 0L) {
                putExtra(EXTRA_SCHEDULED_AT_MILLIS, scheduledAtMillis)
            }
        }
    }
}

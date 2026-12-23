package com.jaydippatel.liveweather.smsModule.presentation.chat

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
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
import com.jaydippatel.liveweather.smsModule.presentation.selectcontact.SelectContactActivity
import dagger.hilt.android.AndroidEntryPoint
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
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
    private var lastRenderedSelectionActive: Boolean = false
    private var pendingForwardText: String? = null
    private var hasRestoredDraft: Boolean = false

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

    private val forwardContactLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val textToForward = pendingForwardText
        pendingForwardText = null
        if (result.resultCode != RESULT_OK || textToForward.isNullOrBlank()) return@registerForActivityResult
        val targetNumber = result.data?.getStringExtra(SelectContactActivity.EXTRA_RESULT_NUMBER).orEmpty()
        if (targetNumber.isNotBlank()) {
            viewModel.forwardTextTo(targetNumber, textToForward)
            viewModel.clearSelection()
        }
    }

    override fun onBackPress(): Boolean {
        if (viewModel.selectionState.value.isActive) {
            viewModel.clearSelection()
            return true
        }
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
        setupSelectionBar()
        binding.btnUnblock.setOnClickListener {
            viewModel.unblockContact()
        }
        applyConversationInputState(viewModel.isBlocked.value)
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
        viewModel.saveDraft(binding.etMessage.text?.toString())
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
            setDefaultButtonBackground(R.drawable.bg_sms_circle_button)
            setTitle(viewModel.title.ifBlank { viewModel.recipientAddress })
            setOnTitleClickListener {
                if (!viewModel.selectionState.value.isActive) {
                    openProfileDetails()
                }
            }
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = getString(R.string.toolbar_back)
            )
            setRightAction2(
                iconRes = R.drawable.ic_sms_more,
                contentDescription = getString(R.string.sms_inbox_more_cd)
            ) {
                showOverflowMenu(rightAction2View)
            }
            hideRightAction3()
        }
        refreshCallAction(viewModel.isBlocked.value)
    }

    private fun applySelectionToolbar(selection: SmsChatSelectionState) {
        val selectedRegular = viewModel.getSelectedMessages().filter { !it.isScheduled }
        val allStarred = selectedRegular.isNotEmpty() && selectedRegular.all { it.isStarred }
        val allSelected = viewModel.areAllMessagesSelected()
        with(binding.toolbar) {
            setDefaultButtonBackground(android.R.color.transparent)
            setLeftAction(
                iconRes = R.drawable.ic_sms_close,
                contentDescription = getString(R.string.sms_inbox_clear_selection_cd)
            ) {
                viewModel.clearSelection()
            }
            setTitle(getString(R.string.sms_inbox_selected_count, selection.selectedCount))
            setRightAction1(
                iconRes = if (allStarred) R.drawable.ic_city_star_selected else R.drawable.ic_city_star_unselected,
                contentDescription = getString(
                    if (allStarred) R.string.sms_chat_action_unstar else R.string.sms_chat_action_star
                )
            ) {
                viewModel.starSelectedMessages()
            }
            setRightAction2(
                iconRes = if (allSelected) {
                    R.drawable.ic_sms_deselect_all
                } else {
                    R.drawable.ic_sms_select_conversations
                },
                contentDescription = getString(
                    if (allSelected) {
                        R.string.sms_inbox_action_deselect_all
                    } else {
                        R.string.sms_inbox_action_select_all
                    }
                )
            ) {
                viewModel.toggleSelectAll()
            }
            hideRightAction3()
        }
    }

    private fun refreshCallAction(isBlocked: Boolean) {
        val showCall = !viewModel.selectionState.value.isActive &&
            !isBlocked &&
            viewModel.canReply &&
            !isSearchMode &&
            viewModel.isDialable
        with(binding.toolbar) {
            if (showCall) {
                setRightAction1(
                    iconRes = R.drawable.ic_sms_call,
                    contentDescription = getString(R.string.sms_chat_call_cd)
                ) {
                    dialRecipient()
                }
            } else {
                hideRightAction1()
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
            onMessageClick = { item ->
                if (viewModel.selectionState.value.isActive) {
                    viewModel.toggleSelection(item.id)
                }
            },
            onMessageLongClick = { _, item ->
                if (isSearchMode) exitSearchMode()
                if (viewModel.selectionState.value.isActive) {
                    viewModel.toggleSelection(item.id)
                } else {
                    viewModel.enterSelectionMode(item.id)
                }
            },
            onCopyOtpClick = { otpCode ->
                copyOtpCode(otpCode)
            },
            onDeleteOtpClick = { item ->
                showDeleteOtpConfirmation(item)
            },
            onContactCall = { contact ->
                dialNumber(contact.number)
            },
            onContactMessage = { contact ->
                openSharedContactChat(contact)
            },
            onContactSave = { contact ->
                saveSharedContact(contact)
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

    private fun applyConversationInputState(isBlocked: Boolean) {
        if (viewModel.selectionState.value.isActive) return
        with(binding) {
            layoutSelectionBar.isVisible = false
            when {
                isBlocked -> {
                    layoutComposeBar.isVisible = false
                    layoutAttachmentTray.isVisible = false
                    layoutNoReply.isVisible = false
                    layoutBlockedBanner.isVisible = true
                    hideKeyboard()
                }
                !viewModel.canReply -> {
                    layoutComposeBar.isVisible = false
                    layoutAttachmentTray.isVisible = false
                    layoutBlockedBanner.isVisible = false
                    layoutNoReply.isVisible = true
                    hideKeyboard()
                }
                else -> {
                    layoutBlockedBanner.isVisible = false
                    layoutNoReply.isVisible = false
                    layoutComposeBar.isVisible = true
                }
            }
        }
        refreshCallAction(isBlocked)
    }

    private fun setupSelectionBar() {
        with(binding) {
            btnSelectionCopy.setOnClickListener {
                copySelectedMessages()
            }
            btnSelectionDelete.setOnClickListener {
                showDeleteSelectedConfirmation()
            }
            btnSelectionShare.setOnClickListener {
                shareSelectedMessages()
            }
            btnSelectionForward.setOnClickListener {
                forwardSelectedMessages()
            }
            btnSelectionDetails.setOnClickListener {
                showSelectedMessageDetails()
            }
        }
    }

    private fun renderSelectionState(selection: SmsChatSelectionState) {
        listAdapter.updateSelection(selection.isActive, selection.selectedIds)
        with(binding) {
            if (selection.isActive) {
                lastRenderedSelectionActive = true
                layoutComposeBar.isVisible = false
                layoutAttachmentTray.isVisible = false
                layoutNoReply.isVisible = false
                layoutBlockedBanner.isVisible = false
                layoutSelectionBar.isVisible = true
                btnSelectionDetails.isVisible = selection.selectedCount == 1
                hideKeyboard()
                applySelectionToolbar(selection)
            } else if (lastRenderedSelectionActive) {
                lastRenderedSelectionActive = false
                layoutSelectionBar.isVisible = false
                setupToolbar()
                applyConversationInputState(viewModel.isBlocked.value)
            }
        }
    }

    private fun copySelectedMessages() {
        val selected = viewModel.getSelectedMessages()
        if (selected.isEmpty()) return
        val text = selected.joinToString("\n") { it.body.trim() }
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("SMS", text))
        showToast(getString(R.string.sms_chat_copied_success))
        viewModel.clearSelection()
    }

    private fun shareSelectedMessages() {
        val selected = viewModel.getSelectedMessages()
        if (selected.isEmpty()) return
        val text = selected.joinToString("\n\n") { it.body.trim() }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        try {
            startActivity(Intent.createChooser(shareIntent, getString(R.string.sms_chat_action_share)))
        } catch (_: ActivityNotFoundException) {
            showToast(getString(R.string.sms_chat_send_failed))
        }
        viewModel.clearSelection()
    }

    private fun forwardSelectedMessages() {
        val selected = viewModel.getSelectedMessages()
        if (selected.isEmpty()) return
        pendingForwardText = selected.joinToString("\n\n") { it.body.trim() }
        val intent = Intent(this, SelectContactActivity::class.java).apply {
            putExtra(SelectContactActivity.EXTRA_RETURN_RESULT, true)
            putExtra(SelectContactActivity.EXTRA_TITLE, getString(R.string.sms_chat_action_forward))
        }
        forwardContactLauncher.launch(intent)
    }

    private fun showDeleteSelectedConfirmation() {
        val count = viewModel.selectionState.value.selectedCount
        if (count == 0) return
        GenericDialog.newInstance(
            title = getString(R.string.sms_chat_delete_selected_title),
            message = getString(R.string.sms_chat_delete_selected_message, count),
            positiveLabel = getString(R.string.sms_inbox_action_delete),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.deleteSelectedMessages() })
        }.show(supportFragmentManager, TAG_DELETE_SELECTED_DIALOG)
    }

    private fun copyOtpCode(otpCode: String) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("OTP Code", otpCode))
        showToast(getString(R.string.sms_otp_copied_fmt, otpCode))
    }

    private fun showDeleteOtpConfirmation(item: SmsChatItem.MessageItem) {
        GenericDialog.newInstance(
            title = getString(R.string.sms_chat_delete_selected_title),
            message = getString(R.string.sms_chat_delete_selected_message, 1),
            positiveLabel = getString(R.string.sms_inbox_action_delete),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.deleteMessage(item.id) })
        }.show(supportFragmentManager, TAG_DELETE_SELECTED_DIALOG)
    }

    private fun showSelectedMessageDetails() {
        val item = viewModel.getSelectedMessages().singleOrNull() ?: return
        val direction = getString(
            when {
                item.isScheduled -> R.string.sms_chat_details_direction_scheduled
                item.isIncoming -> R.string.sms_chat_details_direction_incoming
                else -> R.string.sms_chat_details_direction_outgoing
            }
        )
        val address = viewModel.recipientAddress.ifBlank { viewModel.title }
        val timeText = if (item.createdAtMillis > 0L) {
            SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault())
                .format(Date(item.createdAtMillis))
        } else {
            item.formattedTime
        }
        GenericDialog.newInstance(
            title = getString(R.string.sms_chat_action_details),
            message = getString(R.string.sms_chat_details_message_fmt, direction, address, timeText),
            positiveLabel = getString(android.R.string.ok),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_primary)
        ).show(supportFragmentManager, TAG_MESSAGE_DETAILS_DIALOG)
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
                    viewModel.initialDraftText.collect { draft ->
                        if (!hasRestoredDraft && !draft.isNullOrBlank()) {
                            hasRestoredDraft = true
                            if (binding.etMessage.text.isNullOrBlank()) {
                                binding.etMessage.setText(draft)
                                binding.etMessage.setSelection(draft.length)
                            }
                        }
                    }
                }
                launch {
                    viewModel.isBlocked.collect { isBlocked ->
                        applyConversationInputState(isBlocked)
                    }
                }
                launch {
                    viewModel.selectionState.collect { selection ->
                        renderSelectionState(selection)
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
                if (viewModel.selectionState.value.isActive) {
                    applySelectionToolbar(viewModel.selectionState.value)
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
        if (viewModel.isBlocked.value || !viewModel.canReply || isSearchMode) return
        dialNumber(viewModel.dialTargetNumber)
    }

    private fun dialNumber(rawNumber: String) {
        val number = rawNumber.trim()
        if (number.isBlank()) {
            showToast(getString(R.string.sms_chat_dial_unavailable))
            return
        }
        val uri = Uri.fromParts("tel", number, null)
        val hasCallPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        if (hasCallPermission) {
            try {
                startActivity(Intent(Intent.ACTION_CALL, uri))
                return
            } catch (_: SecurityException) {
                // Fall back to dialer if system denies direct call.
            } catch (_: ActivityNotFoundException) {
                // Fall back to dialer.
            } catch (_: Exception) {
                // Fall back to dialer.
            }
        }
        try {
            startActivity(Intent(Intent.ACTION_DIAL, uri))
        } catch (_: ActivityNotFoundException) {
            showToast(getString(R.string.sms_chat_dial_unavailable))
        } catch (_: Exception) {
            showToast(getString(R.string.sms_chat_dial_unavailable))
        }
    }

    private fun openSharedContactChat(contact: SmsSharedContact) {
        val number = contact.number.trim()
        if (number.isBlank()) return
        val conversationId = number.filter { it.isDigit() || it == '+' }.ifBlank { number }
        startActivity(
            createIntent(
                context = this,
                conversationId = conversationId,
                title = contact.name.ifBlank { number },
                recipientAddress = number
            )
        )
    }

    private fun saveSharedContact(contact: SmsSharedContact) {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            type = ContactsContract.Contacts.CONTENT_TYPE
            putExtra(ContactsContract.Intents.Insert.NAME, contact.name)
            if (contact.number.isNotBlank()) {
                putExtra(ContactsContract.Intents.Insert.PHONE, contact.number)
            }
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            showToast(getString(R.string.sms_contact_card_save_unavailable))
        } catch (_: Exception) {
            showToast(getString(R.string.sms_contact_card_save_unavailable))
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
                title = getString(
                    if (viewModel.isBlocked.value) R.string.sms_profile_unblock else R.string.sms_chat_action_block
                ),
                onClick = {
                    if (viewModel.isBlocked.value) {
                        viewModel.unblockContact()
                    } else {
                        showBlockConfirmation()
                    }
                }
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
        refreshCallAction(viewModel.isBlocked.value)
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
        refreshCallAction(viewModel.isBlocked.value)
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
        private const val TAG_DELETE_SELECTED_DIALOG = "tag_chat_delete_selected"
        private const val TAG_MESSAGE_DETAILS_DIALOG = "tag_chat_message_details"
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
